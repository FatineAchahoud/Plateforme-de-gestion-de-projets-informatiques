package com.team.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.SecureRandom;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class TokenEncryptorTest {

    private static String randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    private final TokenEncryptor encryptor = new TokenEncryptor(randomKey());

    @Test
    void decryptGivesBackTheOriginalToken() {
        String encrypted = encryptor.encrypt("ghu_secret");

        assertThat(encrypted).doesNotContain("ghu_");                  /* illisible en base */
        assertThat(encryptor.decrypt(encrypted)).isEqualTo("ghu_secret");
    }

    @Test
    void sameTokenIsEncryptedDifferentlyEachTime() {
        /* grâce à l'IV aléatoire */
        assertThat(encryptor.encrypt("ghu_secret")).isNotEqualTo(encryptor.encrypt("ghu_secret"));
    }

    @Test
    void modifiedDataIsRejected() {
        byte[] data = Base64.getDecoder().decode(encryptor.encrypt("ghu_secret"));
        data[data.length - 1] ^= 1;                                     /* on change un seul bit */
        String tampered = Base64.getEncoder().encodeToString(data);

        assertThatThrownBy(() -> encryptor.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anotherKeyCannotDecrypt() {
        String encrypted = encryptor.encrypt("ghu_secret");
        TokenEncryptor otherKey = new TokenEncryptor(randomKey());

        assertThatThrownBy(() -> otherKey.decrypt(encrypted)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void keyOfWrongSizeIsRefused() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new TokenEncryptor(shortKey)).isInstanceOf(IllegalStateException.class);
    }
}