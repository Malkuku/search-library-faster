package com.kat.common.utils;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

public final class PasswordUtil {
    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private PasswordUtil() {
    }

    public static String encode(String rawPassword) {
        if (!StringUtils.hasText(rawPassword)) {
            throw new IllegalArgumentException("rawPassword must not be blank");
        }

        return PASSWORD_ENCODER.encode(rawPassword);
    }

    public static String getEncryptedPassword(String rawPassword) {
        return encode(rawPassword);
    }

    public static boolean matches(String rawPassword, String encryptedPassword) {
        if (!StringUtils.hasText(rawPassword) || !StringUtils.hasText(encryptedPassword)) {
            return false;
        }

        return PASSWORD_ENCODER.matches(rawPassword, encryptedPassword);
    }

    public static PasswordEncoder passwordEncoder() {
        return PASSWORD_ENCODER;
    }
}
