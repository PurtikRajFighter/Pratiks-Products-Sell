package com.marketplace.controllers;

import com.marketplace.services.AuthService;
import com.marketplace.services.CouponService;
import com.marketplace.services.PaymentService;
import com.marketplace.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.logging.Logger;

/**
 * PaymentController - REST endpoints for Razorpay payment flow.
 *
 * POST /api/payment/create-order → Create a Razorpay order
 * POST /api/payment/verify       → Verify payment signature and unlock product
 * GET  /api/payment/purchases    → Get user's completed purchases
 * POST /api/payment/webhook      → Razorpay server-to-server webhook (backup delivery)
 */
@RestController
@RequestMapping("/api/payment")
@CrossOrigin(origins = "*")
public class PaymentController {

    private static final Logger logger = Logger.getLogger(PaymentController.class.getName());

    @Autowired private PaymentService paymentService;
    @Autowired private AuthService authService;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CouponService couponService;

    @Value("${razorpay.key.secret}")
    private String razorpayWebhookSecret;

    // ─────────────────────────────────────────
    // COUPON VALIDATION
    // ─────────────────────────────────────────

    /**
     * POST /api/payment/validate-coupon
     * Body: { "code": "LAUNCH50" }
     * Returns: { valid, discountPct, message }
     * Auth not required — validation is safe to call before login.
     */
    @PostMapping("/validate-coupon")
    public ResponseEntity<Map<String, Object>> validateCoupon(@RequestBody Map<String, String> body) {
        String code = body.getOrDefault("code", "");
        Map<String, Object> result = couponService.validateCoupon(code);
        return ResponseEntity.ok(result);
    }

    // ─────────────────────────────────────────
    // PUBLIC PAYMENT FLOW
    // ─────────────────────────────────────────

    /**
     * POST /api/payment/create-order
     * Header: Authorization: Bearer <token>
     * Body: { "productId": "..." }
     *
     * Creates a Razorpay order and returns order details for the frontend checkout.
     */
    @PostMapping("/create-order")
    public ResponseEntity<Map<String, Object>> createOrder(
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String userId = extractUserId(authHeader);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Authentication required. Please login."
            ));
        }

        String productId  = body.get("productId");
        String couponCode = body.getOrDefault("couponCode", null);
        if (productId == null || productId.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Product ID is required"
            ));
        }

        Map<String, Object> result = paymentService.createOrder(productId.trim(), userId, couponCode);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * POST /api/payment/verify
     * Header: Authorization: Bearer <token>
     * Body: {
     *   "razorpay_order_id": "...",
     *   "razorpay_payment_id": "...",
     *   "razorpay_signature": "..."
     * }
     *
     * Verifies the HMAC-SHA256 signature from Razorpay.
     * On success: marks purchase as COMPLETED and grants product access.
     */
    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyPayment(
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String userId = extractUserId(authHeader);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Authentication required. Please login."
            ));
        }

        String orderId   = body.get("razorpay_order_id");
        String paymentId = body.get("razorpay_payment_id");
        String signature = body.get("razorpay_signature");

        if (orderId == null || paymentId == null || signature == null) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Missing payment verification fields"
            ));
        }

        Map<String, Object> result = paymentService.verifyPayment(orderId, paymentId, signature, userId);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.status(400).body(result);
        }
    }

    /**
     * GET /api/payment/purchases
     * Header: Authorization: Bearer <token>
     * Returns all completed purchases for the logged-in user.
     */
    @GetMapping("/purchases")
    public ResponseEntity<Object> getUserPurchases(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String userId = extractUserId(authHeader);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of(
                "success", false,
                "message", "Authentication required. Please login."
            ));
        }

        var purchases = paymentService.getUserPurchases(userId);
        return ResponseEntity.ok(Map.of(
            "success", true,
            "purchases", purchases,
            "count", purchases.size()
        ));
    }

    // ─────────────────────────────────────────
    // RAZORPAY WEBHOOK (server-to-server backup)
    // ─────────────────────────────────────────

    /**
     * POST /api/payment/webhook
     *
     * Razorpay calls this endpoint server-to-server after a payment is captured.
     * This is a BACKUP delivery mechanism — it completes the purchase even if the
     * user's browser closed before the frontend called /verify.
     *
     * Setup in Razorpay Dashboard → Settings → Webhooks:
     *   URL:    https://yourdomain.com/api/payment/webhook
     *   Events: payment.captured
     *   Secret: use the same value as RAZORPAY_KEY_SECRET (or set a separate one)
     *
     * Security: every webhook call is verified using HMAC-SHA256 on the raw body.
     */
    @PostMapping("/webhook")
    public ResponseEntity<Map<String, Object>> handleWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String webhookSignature) {

        if (webhookSignature == null || webhookSignature.isBlank()) {
            logger.warning("Webhook received without X-Razorpay-Signature header — rejected");
            return ResponseEntity.status(400).body(Map.of("success", false, "message", "Missing signature"));
        }

        // Verify the webhook signature to ensure the request is genuinely from Razorpay
        if (!verifyWebhookSignature(rawBody, webhookSignature)) {
            logger.warning("Webhook signature verification failed — possible spoofed request");
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Invalid signature"));
        }

        try {
            String event     = extractJsonString(rawBody, "\"event\"");
            String orderId   = extractJsonString(rawBody, "\"order_id\"");
            String paymentId = extractJsonString(rawBody, "\"id\"");

            logger.info("Webhook event=" + event + ", orderId=" + orderId + ", paymentId=" + paymentId);

            // Only act on payment.captured — the definitive "money received" event
            if ("payment.captured".equals(event) && orderId != null && paymentId != null) {
                paymentService.completePaymentForOrder(orderId, paymentId);
            }

            // Always return 200 to Razorpay so it does not keep retrying
            return ResponseEntity.ok(Map.of("success", true));

        } catch (Exception e) {
            logger.severe("Webhook processing error: " + e.getMessage());
            // Still return 200 so Razorpay does not flood us with retries for parse errors
            return ResponseEntity.ok(Map.of("success", true, "note", "processed with warnings"));
        }
    }

    // ─────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────

    /**
     * Verifies that the webhook payload was signed by Razorpay using HMAC-SHA256.
     */
    private boolean verifyWebhookSignature(String payload, String receivedSignature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec key = new SecretKeySpec(
                    razorpayWebhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(key);
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString().equals(receivedSignature);
        } catch (Exception e) {
            logger.severe("Webhook signature check failed: " + e.getMessage());
            return false;
        }
    }

    /**
     * Minimal JSON value extractor — no extra dependencies needed.
     * Finds the string value of the first occurrence of the given key.
     */
    private String extractJsonString(String json, String key) {
        int keyIdx = json.indexOf(key);
        if (keyIdx == -1) return null;
        int colonIdx = json.indexOf(':', keyIdx + key.length());
        if (colonIdx == -1) return null;
        int quoteStart = json.indexOf('"', colonIdx + 1);
        if (quoteStart == -1) return null;
        int quoteEnd = json.indexOf('"', quoteStart + 1);
        if (quoteEnd == -1) return null;
        return json.substring(quoteStart + 1, quoteEnd);
    }

    /**
     * Extracts the authenticated user's ID from the JWT Bearer token.
     */
    private String extractUserId(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) return null;
        String token = authHeader.substring(7);
        if (!jwtUtil.validateToken(token)) return null;
        String email = jwtUtil.getEmailFromToken(token);
        var user = authService.findUserByEmail(email);
        return user != null ? user.getId() : null;
    }
}

