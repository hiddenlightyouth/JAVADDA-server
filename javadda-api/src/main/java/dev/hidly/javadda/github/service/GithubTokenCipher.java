package dev.hidly.javadda.github.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * GitHub 토큰을 AES-GCM으로 암호화해서 DB에 둬요. DB만 새어 나가도 토큰을 쓸 수 없게 해요.
 * 키는 GITHUB_TOKEN_SECRET(Base64, 32바이트)이고, 비어 있으면 JWT 서명 키에서 만들어요. 키를 바꾸면 이미 연결한 계정은 다시 연결해야 해요.
 */
@Component
public class GithubTokenCipher {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public GithubTokenCipher(@Value("${github.connect.token-secret:}") String secret, @Value("${jwt.secret}") String jwtSecret) {
        this.key = new SecretKeySpec(keyBytes(secret, jwtSecret), "AES");
    }

    private static byte[] keyBytes(String secret, String jwtSecret) {
        if (secret != null && !secret.isBlank()) {
            byte[] decoded = Base64.getDecoder().decode(secret.strip());
            if (decoded.length == 32) {
                return decoded;
            }
        }
        try {
            return MessageDigest.getInstance("SHA-256").digest(("github-token:" + jwtSecret).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String encrypt(String token) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] sealed = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 풀지 못하면(키가 바뀌었으면) null이에요. 그때는 다시 연결해야 해요. */
    public String decrypt(String stored) {
        try {
            byte[] bytes = Base64.getDecoder().decode(stored);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES));
            return new String(cipher.doFinal(bytes, IV_BYTES, bytes.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }
}
