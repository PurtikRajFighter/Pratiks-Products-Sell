package com.marketplace.models;

/**
 * Purchase model representing a completed or pending product purchase.
 * Data is persisted in purchases.xlsx
 */
public class Purchase {

    private String id;          // Unique UUID
    private String userId;      // Reference to User.id
    private String productId;   // Reference to Product.id
    private String orderId;     // Razorpay order ID
    private String paymentId;   // Razorpay payment ID (set after verification)
    private String status;      // "PENDING", "COMPLETED", "FAILED"
    private String timestamp;   // ISO timestamp of purchase

    // Default constructor
    public Purchase() {}

    // Full constructor
    public Purchase(String id, String userId, String productId, String orderId,
                    String paymentId, String status, String timestamp) {
        this.id = id;
        this.userId = userId;
        this.productId = productId;
        this.orderId = orderId;
        this.paymentId = paymentId;
        this.status = status;
        this.timestamp = timestamp;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    @Override
    public String toString() {
        return "Purchase{id='" + id + "', userId='" + userId + "', productId='" + productId +
               "', status='" + status + "', paymentId='" + paymentId + "'}";
    }
}

