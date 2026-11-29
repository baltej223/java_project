package com.example.chroner.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/** Per-task webhook secret derived from SECRETS_KEY. Nothing secret is stored. */
public class WebhookSigner {
    private final byte[] key;

    public WebhookSigner(byte[] key) {
        this.key = key;
    }

    public String secret(String taskId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] derived = mac.doFinal(
                    ("webhook:" + taskId).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(derived);
        } catch (Exception ex) {
            throw new IllegalStateException("cannot derive webhook secret", ex);
        }
    }

    public String sign(String secret, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return toHex(mac.doFinal(body));
        } catch (Exception ex) {
            throw new IllegalStateException("cannot sign webhook", ex);
        }
    }

    public boolean verify(String secret, byte[] body, String header) {
        if (header == null || header.isBlank()) {
            return false;
        }
        String value = header.startsWith("sha256=")
                ? header.substring("sha256=".length())
                : header;
        byte[] expected = sign(secret, body).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = value.trim().toLowerCase().getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            out.append(String.format("%02x", value));
        }
        return out.toString();
    }
}
