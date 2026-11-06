package dev.hidly.javadda.apikey.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** API 키 원문을 만들고 DB에 남길 값(SHA-256)으로 바꿔요. 키는 jvd_로 시작해요. */
public final class ApiKeys {
    public static final String PREFIX = "jvd_";
    private static final SecureRandom RANDOM = new SecureRandom();

    private ApiKeys() {}

    public static String generate() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** 화면에 보여줄 앞부분이에요(jvd_와 여덟 글자). */
    public static String prefixOf(String key) {
        return key.substring(0, Math.min(key.length(), PREFIX.length() + 8));
    }

    public static String hash(String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
