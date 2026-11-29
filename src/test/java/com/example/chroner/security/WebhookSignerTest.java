package com.example.chroner.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookSignerTest {
    private final WebhookSigner signer = new WebhookSigner(new byte[32]);

    @Test
    void verifiesTheRawBody() {
        String secret = signer.secret("task-1");
        byte[] body = "{\"event\":\"push\"}".getBytes(StandardCharsets.UTF_8);
        assertTrue(signer.verify(secret, body, "sha256=" + signer.sign(secret, body)));
        assertFalse(signer.verify(secret, body, "sha256=deadbeef"));
    }

    @Test
    void secretIsStableAndTaskScoped() {
        assertEquals(signer.secret("task-1"), signer.secret("task-1"));
        assertFalse(signer.secret("task-1").equals(signer.secret("task-2")));
    }
}
