# Run Tesserae with Docker

One command starts PostgreSQL and all 9 services, already connected to each other.
No need to install PostgreSQL or create the databases.

## 1. Install Docker

Install Docker Desktop, open it, and pull `main`.

## 2. Create your `.env` file

It goes at the root of the project. Pick **one** option.

### Option A: you have nothing yet ( no .env file )

Open PowerShell at the root of the project and paste this. It creates everything for you:

```powershell
if (Test-Path .env) { "You already have a .env" } else { $k = { $b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b) }; "DB_PASSWORD=$([guid]::NewGuid().ToString('N'))", "JWT_SECRET=$(& $k)", "TOKEN_ENCRYPTION_KEY=$(& $k)", "GITHUB_CLIENT_ID=Iv23liQOtFAWN8detWcF" | Set-Content .env -Encoding ascii; "Done" }
```

### Option B: you already have your own values 

Copy `.env.example`, rename the copy to `.env`, and fill it in. For GitHub, use:

```text
GITHUB_CLIENT_ID=Iv23liQOtFAWN8detWcF
```

## 3. Start everything

Stop the services running in your IDE (they use the same ports), then run:

```powershell
docker compose up -d --build
```

The first time takes a few minutes. Then wait about 30 seconds and run `Launcher` (module `desktop-client`).

## Good to know

- **Never commit or share your `.env`.** The GitHub Client ID is public, so that one is fine.
- Don't change `DB_PASSWORD` after the first start.
- Everyone has their own empty database, so create a new account in the app.
- Docker is optional: you can still run your service from your IDE like before.
- Stop everything with `docker compose down`. Adding `-v` also deletes all your data.
