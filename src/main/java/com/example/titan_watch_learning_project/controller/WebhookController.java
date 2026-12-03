package com.example.titan_watch_learning_project.controller;

import com.example.titan_watch_learning_project.serviceImpl.WebhookServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@RestController
@RequestMapping("/webhook")
@RequiredArgsConstructor
public class WebhookController {

    private final WebhookServiceImpl webhookService;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${webhook.forward.enabled:false}")
    private boolean forwardEnabled;

    @Value("${webhook.forward.url:}")
    private String forwardUrl;

    // ── Dev forward ───────────────────────────────────────────
    @Value("${dev.forward.enabled:false}")
    private boolean devForwardEnabled;

    @Value("${dev.forward.url:}")
    private String devForwardUrl;

    private final Map<String, Long> recentPayloads = new ConcurrentHashMap<>();

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Titan Webhook Service is running ✅");
    }

    @PostMapping({"", "/"})
    public ResponseEntity<String> receiveWebhook(@RequestBody String payload,jakarta.servlet.http.HttpServletRequest request) {

        String xff    = request.getHeader("X-Forwarded-For");
        String realIp = request.getHeader("X-Real-IP");
        log.info("Webhook SOURCE — X-Forwarded-For={} | X-Real-IP={}", xff, realIp);   // ★ NAYA

        log.info("Webhook hit — payload length: {}", payload == null ? 0 : payload.length());
        log.info("Webhook hit — payload length: {}", payload == null ? 0 : payload.length());

        if (payload == null || payload.isBlank()) {
            log.warn("Empty webhook payload received");
            return ResponseEntity.badRequest().body("Empty payload");
        }

        /*
         * Duplicate guard:
         * Agar Karix same webhook 2-4 baar retry kare,
         * toh same payload 10 seconds ke andar dobara process nahi hoga.
         */
        String payloadHash = sha256(payload);
        if (isDuplicatePayload(payloadHash)) {
            log.warn("Duplicate webhook ignored. hash={}", payloadHash);
            return ResponseEntity.ok("Duplicate ignored");
        }


        // Process — HAMESHA chalega
        CompletableFuture.runAsync(() -> {
            try {
                webhookService.handleWebhookEvent(payload);
            } catch (Exception e) {
                log.error("Async webhook processing failed", e);
            }
        });

// Dev forward — ALAG SE, process ko block nahi karta
        if (devForwardEnabled && devForwardUrl != null && !devForwardUrl.isBlank()) {
            CompletableFuture.runAsync(() -> forwardToDev(payload));
        }

// Legacy forward flag (agar use ho raha ho)
        if (forwardEnabled && forwardUrl != null && !forwardUrl.isBlank()) {
            CompletableFuture.runAsync(() -> forwardToLocal(payload));
        }

        return ResponseEntity.ok("OK");
    }
    // forwardToLocal() ke paas ek naya method add karo:
    private void forwardToDev(String payload) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<String> request = new HttpEntity<>(payload, headers);

            ResponseEntity<String> response =
                    restTemplate.postForEntity(devForwardUrl, request, String.class);

            log.info("Forwarded to dev ✅ url={} status={}",
                    devForwardUrl, response.getStatusCode());

        } catch (Exception e) {
            log.warn("Dev forward failed: {}", e.getMessage());
        }
    }
    private boolean isDuplicatePayload(String payloadHash) {
        long now = System.currentTimeMillis();
        Long lastSeen = recentPayloads.get(payloadHash);

        // 10 seconds ke andar same payload aaye toh duplicate ignore
        if (lastSeen != null && now - lastSeen < 10_000) {
            return true;
        }

        recentPayloads.put(payloadHash, now);
        cleanOldPayloads(now);

        return false;
    }

    private void cleanOldPayloads(long now) {
        recentPayloads.entrySet().removeIf(entry -> now - entry.getValue() > 60_000);
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(input.getBytes(StandardCharsets.UTF_8));

            StringBuilder hexString = new StringBuilder();
            for (byte b : encodedHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return hexString.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }

    private void forwardToLocal(String payload) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<String> request = new HttpEntity<>(payload, headers);

            ResponseEntity<String> response =
                    restTemplate.postForEntity(forwardUrl, request, String.class);

            log.info("Forwarded webhook to local/ngrok. url={} status={} body={}",
                    forwardUrl, response.getStatusCode(), response.getBody());

        } catch (Exception e) {
            log.error("Failed to forward webhook to local/ngrok. url={}", forwardUrl, e);
        }
    }


}