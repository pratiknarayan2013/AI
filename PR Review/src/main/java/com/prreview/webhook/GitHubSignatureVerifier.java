package com.prreview.webhook;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Verifies the X-Hub-Signature-256 header GitHub sends with every webhook
 * delivery, computed as HMAC-SHA256 of the raw request body using the
 * configured webhook secret. Prevents forged/spoofed webhook calls.
 */
@Component
public class GitHubSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";

    public boolean isValid(String payloadBody, String signatureHeader, String secret) {
        if (secret == null || secret.isBlank()) {
            // No secret configured - skip verification (not recommended for production).
            return true;
        }
        if (signatureHeader == null || !signatureHeader.startsWith("sha256=")) {
            return false;
        }
        String expectedHex = signatureHeader.substring("sha256=".length());
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            byte[] computed = mac.doFinal(payloadBody.getBytes(StandardCharsets.UTF_8));
            String computedHex = HexFormat.of().formatHex(computed);
            return constantTimeEquals(computedHex, expectedHex);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            return false;
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < a.length(); i++) {
            result |= a.charAt(i) ^ b.charAt(i);
        }
        return result == 0;
    }
}

