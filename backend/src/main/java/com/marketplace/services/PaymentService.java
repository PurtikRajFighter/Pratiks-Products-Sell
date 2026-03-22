package com.marketplace.services;

import com.marketplace.models.Product;
import com.marketplace.models.Purchase;
import com.marketplace.models.User;
import com.marketplace.utils.ExcelUtil;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.logging.Logger;

/**
 * PaymentService - Handles Razorpay order creation and payment verification.
 *
 * Flow:
 * 1. createOrder()  → creates a Razorpay order and saves PENDING purchase in Excel
 * 2. verifyPayment() → verifies HMAC-SHA256 signature, marks COMPLETED, updates user
 */
@Service
public class PaymentService {

    private static final Logger logger = Logger.getLogger(PaymentService.class.getName());

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    @Autowired
    private ExcelUtil excelUtil;

    @Autowired
    private ProductService productService;

    @Autowired
    private AuthService authService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private CouponService couponService;

    /**
     * Creates a Razorpay order for the given product and user.
     * Optionally applies a coupon code discount.
     *
     * @param productId  Product UUID to purchase
     * @param userId     Logged-in user's UUID
     * @param couponCode Optional coupon code (null or empty = no coupon)
     * @return Map with Razorpay order details or error
     */
    public Map<String, Object> createOrder(String productId, String userId, String couponCode) {
        Map<String, Object> response = new HashMap<>();

        // Validate product exists
        Product product = productService.getProductById(productId);
        if (product == null) {
            response.put("success", false);
            response.put("message", "Product not found");
            return response;
        }

        // Validate user exists
        User user = authService.findUserById(userId);
        if (user == null) {
            response.put("success", false);
            response.put("message", "User not found");
            return response;
        }

        // Check if user already purchased this product
        String existingIds = user.getPurchasedProductIds();
        if (existingIds != null && Arrays.asList(existingIds.split(",")).contains(productId)) {
            response.put("success", false);
            response.put("message", "You have already purchased this product");
            return response;
        }

        // Apply coupon if provided
        double finalAmount = product.getFinalPrice();
        String appliedCoupon = null;
        double couponDiscount = 0;
        if (couponCode != null && !couponCode.trim().isEmpty()) {
            Map<String, Object> couponResult = couponService.validateCoupon(couponCode);
            if ((Boolean) couponResult.get("valid")) {
                finalAmount   = couponService.applyDiscount(couponCode, finalAmount);
                appliedCoupon = couponCode.trim().toUpperCase();
                couponDiscount = product.getFinalPrice() - finalAmount;
            }
        }

        try {
            // Initialize Razorpay client
            RazorpayClient razorpay = new RazorpayClient(razorpayKeyId, razorpayKeySecret);

            // Amount in paise (INR * 100) — minimum 1 rupee
            int amountInPaise = (int) Math.round(Math.max(finalAmount, 1.0) * 100);

            // Build order request
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "receipt_" + UUID.randomUUID().toString().substring(0, 8));
            orderRequest.put("payment_capture", 1);

            // Add metadata notes
            JSONObject notes = new JSONObject();
            notes.put("productId", productId);
            notes.put("userId", userId);
            notes.put("productName", product.getName());
            if (appliedCoupon != null) notes.put("couponCode", appliedCoupon);
            orderRequest.put("notes", notes);

            // Create order via Razorpay API
            Order order = razorpay.orders.create(orderRequest);
            String razorpayOrderId = order.get("id");

            logger.info("Razorpay order created: " + razorpayOrderId + " for product: " + productId);

            // Save PENDING purchase record in Excel
            Purchase purchase = new Purchase();
            purchase.setId(UUID.randomUUID().toString());
            purchase.setUserId(userId);
            purchase.setProductId(productId);
            purchase.setOrderId(razorpayOrderId);
            purchase.setPaymentId("");
            purchase.setStatus("PENDING");
            purchase.setTimestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));

            excelUtil.writePurchase(purchase);

            // Return order info to frontend
            response.put("success", true);
            response.put("orderId", razorpayOrderId);
            response.put("amount", amountInPaise);
            response.put("currency", "INR");
            response.put("keyId", razorpayKeyId);
            response.put("productName", product.getName());
            response.put("userEmail", user.getEmail());
            response.put("userName", user.getName());
            response.put("originalAmount", product.getFinalPrice());
            response.put("finalAmount", finalAmount);
            if (appliedCoupon != null) {
                response.put("couponApplied", appliedCoupon);
                response.put("couponSavings", Math.round(couponDiscount * 100.0) / 100.0);
                // Consume coupon usage now that order is created
                couponService.consumeCoupon(appliedCoupon);
            }

        } catch (Exception e) {
            logger.severe("Error creating Razorpay order: " + e.getMessage());
            response.put("success", false);
            response.put("message", "Payment initialization failed: " + e.getMessage());
        }

        return response;
    }

    /**
     * Verifies the Razorpay payment signature using HMAC-SHA256.
     * On success: updates purchase to COMPLETED and grants product access to user.
     *
     * @param razorpayOrderId   Order ID from Razorpay
     * @param razorpayPaymentId Payment ID from Razorpay
     * @param razorpaySignature Signature from Razorpay
     * @param userId            Logged-in user's UUID
     * @return Map with success/error and access details
     */
    public Map<String, Object> verifyPayment(String razorpayOrderId, String razorpayPaymentId,
                                              String razorpaySignature, String userId) {
        Map<String, Object> response = new HashMap<>();

        try {
            // Step 1: Verify HMAC-SHA256 signature
            String payload = razorpayOrderId + "|" + razorpayPaymentId;
            String generatedSignature = generateHmacSHA256(payload, razorpayKeySecret);

            if (!generatedSignature.equals(razorpaySignature)) {
                logger.warning("Payment signature mismatch for order: " + razorpayOrderId);
                response.put("success", false);
                response.put("message", "Payment verification failed - invalid signature");
                return response;
            }

            // Step 2: Find the pending purchase by orderId
            List<Purchase> purchases = excelUtil.readAllPurchases();
            Purchase purchase = purchases.stream()
                    .filter(p -> razorpayOrderId.equals(p.getOrderId()))
                    .findFirst()
                    .orElse(null);

            if (purchase == null) {
                response.put("success", false);
                response.put("message", "Purchase record not found for this order");
                return response;
            }

            // Step 3: Update purchase status to COMPLETED
            excelUtil.updatePurchaseStatus(razorpayOrderId, razorpayPaymentId, "COMPLETED");
            logger.info("Purchase COMPLETED: orderId=" + razorpayOrderId + ", paymentId=" + razorpayPaymentId);

            // Step 4: Update user's purchasedProductIds in Excel
            User user = authService.findUserById(userId);
            if (user != null) {
                String existingIds = user.getPurchasedProductIds();
                String newIds;
                if (existingIds == null || existingIds.trim().isEmpty()) {
                    newIds = purchase.getProductId();
                } else {
                    newIds = existingIds + "," + purchase.getProductId();
                }
                excelUtil.updateUserPurchasedProducts(userId, newIds);
                logger.info("Updated purchasedProductIds for user: " + userId);
            }

            // Step 5: Determine access type and build response
            Product product = productService.getProductById(purchase.getProductId());
            if (product != null) {
                response.put("success", true);
                response.put("message", "Payment verified successfully! Product unlocked.");
                response.put("productId", product.getId());
                response.put("productName", product.getName());
                response.put("productType", product.getType());

                String accessInfo = null;
                if ("PDF".equalsIgnoreCase(product.getType())) {
                    accessInfo = "/api/products/download/" + product.getId() + "?userId=" + userId;
                    response.put("downloadUrl", accessInfo);
                } else if ("CHATBOT".equalsIgnoreCase(product.getType())) {
                    accessInfo = product.getFilePath();
                    response.put("chatbotUrl", accessInfo);
                    response.put("accessGranted", true);
                }

                // Step 6: Send purchase confirmation email
                if (user != null) {
                    emailService.sendPurchaseConfirmation(
                        user.getEmail(), user.getName(),
                        product.getName(), product.getType(),
                        product.getFinalPrice(), razorpayPaymentId, accessInfo
                    );
                }
            } else {
                response.put("success", true);
                response.put("message", "Payment verified. Product access granted.");
            }

        } catch (Exception e) {
            logger.severe("Error verifying payment: " + e.getMessage());
            response.put("success", false);
            response.put("message", "Payment verification error: " + e.getMessage());
        }

        return response;
    }

    /**
     * Grants product access for a completed order — called by the Razorpay webhook
     * as a server-side backup in case the browser closed before /verify was called.
     *
     * Safe to call multiple times: skips if purchase is already COMPLETED.
     *
     * @param razorpayOrderId   The Razorpay order_id from the webhook payload
     * @param razorpayPaymentId The Razorpay payment_id from the webhook payload
     */
    public void completePaymentForOrder(String razorpayOrderId, String razorpayPaymentId) {
        try {
            List<Purchase> purchases = excelUtil.readAllPurchases();
            Purchase purchase = purchases.stream()
                    .filter(p -> razorpayOrderId.equals(p.getOrderId()))
                    .findFirst()
                    .orElse(null);

            if (purchase == null) {
                logger.warning("Webhook: no purchase record found for orderId=" + razorpayOrderId);
                return;
            }

            if ("COMPLETED".equals(purchase.getStatus())) {
                logger.info("Webhook: purchase already COMPLETED for orderId=" + razorpayOrderId + " — skipping");
                return;
            }

            // Mark the purchase as completed
            excelUtil.updatePurchaseStatus(razorpayOrderId, razorpayPaymentId, "COMPLETED");
            logger.info("Webhook: COMPLETED orderId=" + razorpayOrderId + ", paymentId=" + razorpayPaymentId);

            // Grant product access to the user
            User user = authService.findUserById(purchase.getUserId());
            if (user != null) {
                String existingIds = user.getPurchasedProductIds();
                String productId   = purchase.getProductId();
                boolean alreadyOwned = existingIds != null &&
                        java.util.Arrays.asList(existingIds.split(",")).contains(productId);
                if (!alreadyOwned) {
                    String newIds = (existingIds == null || existingIds.trim().isEmpty())
                            ? productId : existingIds + "," + productId;
                    excelUtil.updateUserPurchasedProducts(purchase.getUserId(), newIds);
                    logger.info("Webhook: product access granted — userId=" + purchase.getUserId()
                            + ", productId=" + productId);
                }
            }
        } catch (Exception e) {
            logger.severe("Webhook: error completing payment for orderId=" + razorpayOrderId + " — " + e.getMessage());
        }
    }

    /**
     * Returns all purchased products for a user, enriched with product details.
     *
     * Sources (both are checked and merged, no duplicates):
     *   1. purchases.xlsx — rows with status=COMPLETED for this userId (real payments)
     *   2. user.purchasedProductIds — comma-separated IDs that have no purchase row
     *      (covers pre-seeded demo products and any manually granted access)
     *
     * @param userId User's UUID
     * @return List of purchase maps with product info, ready for the dashboard
     */
    public List<Map<String, Object>> getUserPurchases(String userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        Set<String> addedProductIds = new HashSet<>();

        // ── Source 1: real purchases from purchases.xlsx ─────────────────────
        List<Purchase> allPurchases = excelUtil.readAllPurchases();
        for (Purchase purchase : allPurchases) {
            if (userId.equals(purchase.getUserId()) && "COMPLETED".equals(purchase.getStatus())) {
                Product product = productService.getProductById(purchase.getProductId());
                if (product != null) {
                    result.add(buildPurchaseMap(product, userId, purchase.getPaymentId(), purchase.getTimestamp()));
                    addedProductIds.add(product.getId());
                }
            }
        }

        // ── Source 2: purchasedProductIds on the user record ─────────────────
        // Covers pre-seeded demo products and manually granted access
        User user = authService.findUserById(userId);
        if (user != null && user.getPurchasedProductIds() != null
                && !user.getPurchasedProductIds().trim().isEmpty()) {
            for (String productId : user.getPurchasedProductIds().split(",")) {
                productId = productId.trim();
                if (productId.isEmpty() || addedProductIds.contains(productId)) continue;
                Product product = productService.getProductById(productId);
                if (product != null) {
                    result.add(buildPurchaseMap(product, userId, "pre-granted", null));
                    addedProductIds.add(productId);
                }
            }
        }

        return result;
    }

    /** Builds the purchase map returned to the dashboard for one product. */
    private Map<String, Object> buildPurchaseMap(Product product, String userId,
                                                   String paymentId, String timestamp) {
        Map<String, Object> item = new HashMap<>();
        item.put("productId",          product.getId());
        item.put("productName",        product.getName());
        item.put("productType",        product.getType());
        item.put("productDescription", product.getDescription());
        item.put("paymentId",          paymentId != null ? paymentId : "");
        item.put("timestamp",          timestamp != null ? timestamp : "");

        if ("PDF".equalsIgnoreCase(product.getType())) {
            item.put("downloadUrl", "/api/products/download/" + product.getId()
                    + "?userId=" + userId);
        } else if ("CHATBOT".equalsIgnoreCase(product.getType())) {
            item.put("chatbotUrl", product.getFilePath());
        }
        return item;
    }

    /**
     * Generates HMAC-SHA256 signature for Razorpay payment verification.
     */
    private String generateHmacSHA256(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(secretKeySpec);
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));

        // Convert bytes to hex string
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) hexString.append('0');
            hexString.append(hex);
        }
        return hexString.toString();
    }
}

