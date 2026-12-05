package com.team.integration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "github_account")
@Getter
@Setter
@NoArgsConstructor
public class GithubAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)  /* Géré par auth-service*/
    private Long userId;

    @Column(name = "github_user_id", nullable = false)  /* Real github id */
    private Long githubUserId;

    @Column(name = "github_login", nullable = false)
    private String githubLogin;

    @Column(name = "access_token_encrypted", length = 1000)  /* Jeton chiffré, jamais en clair */
    private String accessTokenEncrypted;

    @Column(name = "refresh_token_encrypted", length = 1000)
    private String refreshTokenEncrypted;

    @Column(name = "access_token_expires_at")   /* Date de fin (maintenant + 8 h) */
    private Instant accessTokenExpiresAt;

    @Column(name = "refresh_token_expires_at")  /* Date de fin (maintenant + 6 mois) */
    private Instant refreshTokenExpiresAt;
}