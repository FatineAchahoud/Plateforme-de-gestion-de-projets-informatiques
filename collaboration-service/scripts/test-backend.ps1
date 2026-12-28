param(
    [switch]$Desktop,
    [string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin'
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
$runDir = Join-Path $tempRoot ('chat-backend-' + [guid]::NewGuid().ToString('N'))
$cluster = Join-Path $runDir 'data'
$children = [Collections.Generic.List[Diagnostics.Process]]::new()
$saved = @{}
function Set-TestEnv($name, $value) {
    if (!$saved.ContainsKey($name)) { $saved[$name] = [Environment]::GetEnvironmentVariable($name) }
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
function Select-Port {
    $probe = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
    $probe.Start()
    try { $probe.LocalEndpoint.Port } finally { $probe.Stop() }
}
function Start-TestService($name, $database) {
    $stdout = Join-Path $runDir ($name + '.log')
    $stderr = Join-Path $runDir ($name + '.err')
    $jar = @(Get-ChildItem -LiteralPath (Join-Path $root "$name\target") -Filter "$name-*.jar")
    if ($jar.Count -ne 1) { throw "Expected one packaged JAR for $name" }
    Set-TestEnv SPRING_DATASOURCE_URL "jdbc:postgresql://127.0.0.1:$port/$database"
    $params = @('-Xmx192m', '-XX:ActiveProcessorCount=2', '-jar', ('"' + $jar[0].FullName + '"'),
        '--server.address=127.0.0.1', '--server.port=0', '--spring.datasource.hikari.maximum-pool-size=3',
        '--spring.jpa.show-sql=false')
    $child = Start-Process -FilePath (Join-Path $env:JAVA_HOME 'bin\java.exe') -ArgumentList $params -WindowStyle Hidden -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
    $children.Add($child)
    $deadline = [datetime]::UtcNow.AddSeconds(90)
    while ([datetime]::UtcNow -lt $deadline) {
        if ($child.HasExited) { throw "$name exited before startup. See $stdout" }
        $match = Select-String -Path $stdout -Pattern '(?:Tomcat|Netty) started on port (\d+)' | Select-Object -Last 1
        if ($match) { return ('http://127.0.0.1:' + $match.Matches[0].Groups[1].Value) }
        Start-Sleep -Milliseconds 300
    }
    throw "$name startup timed out"
}
Push-Location $root
try {
    $modules = 'auth-service,project-service,collaboration-service'
    if ($Desktop) { $modules += ',gateway' }
    mvn -B -ntp -pl $modules -am package '-DskipTests'
    if ($LASTEXITCODE -ne 0) { throw 'Packaging failed' }
    [IO.Directory]::CreateDirectory($runDir) | Out-Null
    $passFile = Join-Path $runDir 'bootstrap-password'
    $password = [guid]::NewGuid().ToString('N')
    [IO.File]::WriteAllText($passFile, $password)
    & "$PgBin\initdb.exe" -D $cluster -U postgres -A scram-sha-256 "--pwfile=$passFile" --encoding=UTF8 --locale=C --no-instructions
    if ($LASTEXITCODE -ne 0) { throw 'initdb failed' }
    Remove-Item -LiteralPath $passFile
    $port = Select-Port
    & "$PgBin\pg_ctl.exe" -D $cluster -l (Join-Path $runDir 'postgres.log') -o "-h 127.0.0.1 -p $port -c shared_buffers=16MB" -w start
    if ($LASTEXITCODE -ne 0) { throw 'Temporary PostgreSQL startup failed' }
    Set-TestEnv PGPASSWORD $password
    $pgArgs = @('-X','-w','-h','127.0.0.1','-p',"$port",'-v','ON_ERROR_STOP=1')
    $appPassword = [guid]::NewGuid().ToString('N')
    Set-TestEnv SPRING_DATASOURCE_PASSWORD $appPassword
    $sql = @('\getenv app_pw SPRING_DATASOURCE_PASSWORD', "CREATE ROLE collaboration_app LOGIN PASSWORD :'app_pw';",
        'CREATE DATABASE auth_db OWNER collaboration_app;', 'CREATE DATABASE project_db OWNER collaboration_app;',
        'CREATE DATABASE collaboration_db OWNER collaboration_app;')
    $sql | & "$PgBin\psql.exe" @pgArgs -U postgres -d postgres
    if ($LASTEXITCODE -ne 0) { throw 'Test database bootstrap failed' }
    Set-TestEnv PGPASSWORD $appPassword
    foreach ($version in 'v1','v2','v3') {
        & "$PgBin\psql.exe" @pgArgs -U collaboration_app -d collaboration_db -f "collaboration-service/src/main/resources/db/schema-$version.sql"
        if ($LASTEXITCODE -ne 0) { throw "Migration $version failed" }
        # A real v1 group, participant and message must survive the additive v2 migration.
        if ($version -eq 'v1') {
            $fixture = @(
                'BEGIN;',
                "INSERT INTO conversations (id,type,title,created_by_user_id,created_at) VALUES ('00000000-0000-4000-8000-000000000001','GROUP','Migration','9001',now());",
                "INSERT INTO conversation_participants (id,conversation_id,user_id,joined_at) SELECT gen_random_uuid(),id,'9001',now() FROM conversations WHERE title='Migration';",
                "INSERT INTO messages (id,conversation_id,sender_user_id,content,sent_at) SELECT gen_random_uuid(),id,'9001','Message v1',now() FROM conversations WHERE title='Migration';",
                'COMMIT;')
            $fixture | & "$PgBin\psql.exe" @pgArgs -U collaboration_app -d collaboration_db
            if ($LASTEXITCODE -ne 0) { throw 'V1 migration fixture failed' }
        } else {
            $check = "SELECT count(*) FROM conversations c JOIN messages m ON m.conversation_id=c.id JOIN conversation_participants p ON p.conversation_id=c.id AND p.user_id=m.sender_user_id WHERE c.id='00000000-0000-4000-8000-000000000001' AND c.group_manager_user_id='9001' AND m.content='Message v1'"
            $preserved = & "$PgBin\psql.exe" @pgArgs -U collaboration_app -d collaboration_db -At -c $check
            if ($LASTEXITCODE -ne 0 -or $preserved -ne '1') { throw 'Migration did not preserve the v1 group history' }
            Write-Host "Verified v1 group, participant and message after schema-$version."
        }
    }
    if ($Desktop) {
        # Force a failure at COMMIT, after save() published the Spring event.
        $constraint = @(
            'CREATE FUNCTION fail_test_commit() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION ''isolated rollback''; END; $$;',
            "CREATE CONSTRAINT TRIGGER fail_test_commit AFTER INSERT ON messages DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.content='isolated-rollback-probe') EXECUTE FUNCTION fail_test_commit();")
        $constraint | & "$PgBin\psql.exe" @pgArgs -U collaboration_app -d collaboration_db
        if ($LASTEXITCODE -ne 0) { throw 'Rollback fixture failed' }
    }
    Set-TestEnv SPRING_DATASOURCE_USERNAME 'collaboration_app'
    Set-TestEnv DB_USERNAME 'collaboration_app'
    Set-TestEnv DB_PASSWORD $appPassword
    Set-TestEnv JWT_SECRET ([Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes([guid]::NewGuid().ToString('N'))))
    Set-TestEnv TRUST_GATEWAY_HEADERS 'false'
    Set-TestEnv AUTH_SERVICE_URL (Start-TestService 'auth-service' 'auth_db')
    Set-TestEnv PROJECT_SERVICE_URL (Start-TestService 'project-service' 'project_db')
    Set-TestEnv CHAT_TEST_URL (Start-TestService 'collaboration-service' 'collaboration_db')
    Set-TestEnv CHAT_TEST_AUTH $env:AUTH_SERVICE_URL
    Set-TestEnv CHAT_TEST_PROJECT $env:PROJECT_SERVICE_URL
    Set-TestEnv CHAT_ISOLATED_TEST 'true'
    mvn -B -ntp -f collaboration-service/pom.xml test
    if ($LASTEXITCODE -ne 0) { throw 'Backend tests failed' }
    if ($Desktop) {
        Set-TestEnv COLLABORATION_SERVICE_URL $env:CHAT_TEST_URL
        Set-TestEnv COLLABORATION_WS_URL ($env:CHAT_TEST_URL -replace '^http','ws')
        Set-TestEnv GATEWAY_URL (Start-TestService 'gateway' 'auth_db')
        mvn -B -ntp -f desktop-client/pom.xml verify
        if ($LASTEXITCODE -ne 0) { throw 'Desktop tests failed' }

        # Verify committed state via HTTP before and after restarting only the disposable Collaboration JVM.
        function New-InboxTestLogin {
            $credentials = @{ email=([guid]::NewGuid().ToString('N')+'@example.org');password=[guid]::NewGuid().ToString('N');firstName='Test';lastName='Inbox' }
            Invoke-RestMethod -Method Post -Uri ($env:CHAT_TEST_AUTH+'/api/auth/register') -ContentType application/json -Body ($credentials | ConvertTo-Json)
        }
        $author=New-InboxTestLogin
        $reader=New-InboxTestLogin
        $senderHeaders=@{Authorization=('Bearer '+$author.token)}
        $readerHeaders=@{Authorization=('Bearer '+$reader.token)}
        $base=$env:CHAT_TEST_URL+'/api/collaboration'
        $direct=Invoke-RestMethod -Method Put -Uri ($base+'/direct') -Headers $senderHeaders -ContentType application/json -Body (@{otherUserId=[string]$reader.user.id}|ConvertTo-Json)
        $room=$base+'/conversations/'+$direct.id
        $first=Invoke-RestMethod -Method Post -Uri ($room+'/messages') -Headers $senderHeaders -ContentType application/json -Body '{"content":"First"}'
        Invoke-RestMethod -Method Put -Uri ($room+'/read/'+$first.id) -Headers $readerHeaders | Out-Null
        Invoke-RestMethod -Method Put -Uri ($base+'/notifications/read') -Headers $readerHeaders | Out-Null
        Invoke-RestMethod -Method Post -Uri ($room+'/messages') -Headers $senderHeaders -ContentType application/json -Body '{"content":"Second"}' | Out-Null
        $children[2].Kill(); $children[2].WaitForExit()
        $restartUrl=Start-TestService 'collaboration-service' 'collaboration_db'
        $state=Invoke-RestMethod -Uri ($restartUrl+'/api/collaboration/inbox') -Headers $readerHeaders
        if ($state.unreadNotifications -ne 1 -or $state.unreadMessages.($direct.id) -ne 1) { throw 'Inbox state after restart failed' }
        Write-Host 'Read cursor and notification state verified after service restart.'
    }
    $success = $true
} finally {
    foreach ($child in $children) {
        if (!$child.HasExited) { $child.Kill(); $child.WaitForExit() }
        $child.Dispose()
    }
    if (Test-Path -LiteralPath (Join-Path $cluster 'postmaster.pid')) {
        & "$PgBin\pg_ctl.exe" -D $cluster -m fast -w stop
        if ($LASTEXITCODE -ne 0) { Write-Error "Unable to stop test cluster $cluster" }
    }
    foreach ($name in $saved.Keys) { [Environment]::SetEnvironmentVariable($name, $saved[$name], 'Process') }
    Pop-Location
    if (Test-Path -LiteralPath $runDir) {
        $resolved = (Resolve-Path -LiteralPath $runDir).Path
        if ($success -and [IO.Path]::GetFullPath($resolved) -eq $runDir -and
            [IO.Path]::GetDirectoryName($resolved) -eq $tempRoot.TrimEnd('\') -and
            [IO.Path]::GetFileName($resolved) -match '^chat-backend-[0-9a-f]{32}$') {
            Remove-Item -LiteralPath $resolved -Recurse -Force
        } else { Write-Host "Test diagnostics: $resolved" }
    }
}
