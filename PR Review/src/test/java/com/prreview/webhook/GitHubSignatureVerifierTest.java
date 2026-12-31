package com.prreview.webhook;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHubSignatureVerifierTest {

    private final GitHubSignatureVerifier verifier = new GitHubSignatureVerifier();

    @Test
    void validSignatureIsAccepted() throws Exception {
        String secret = "s3cr3t";
        String body = "{\"hello\":\"world\"}";
        String signature = "sha256=" + hmacHex(secret, body);

        assertTrue(verifier.isValid(body, signature, secret));
    }

    @Test
    void tamperedBodyIsRejected() throws Exception {
        String secret = "s3cr3t";
        String signature = "sha256=" + hmacHex(secret, "{\"hello\":\"world\"}");

        assertFalse(verifier.isValid("{\"hello\":\"tampered\"}", signature, secret));
    }

    @Test
    void missingSignatureIsRejectedWhenSecretConfigured() {
        assertFalse(verifier.isValid("{}", null, "s3cr3t"));
    }

    @Test
    void noSecretConfiguredSkipsVerification() {
        assertTrue(verifier.isValid("{}", null, null));
    }

    private String hmacHex(String secret, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}

