package com.marketplace.models;

/**
 * Product model representing a digital product (PDF or Chatbot access).
 * Data is persisted in products.xlsx
 */
public class Product {

    private String id;          // Unique UUID
    private String name;        // Product name
    private String description; // Product description
    private double price;       // Original price (INR)
    private double discount;    // Discount percentage (0-100)
    private double finalPrice;  // Calculated final price after discount
    private String type;        // "PDF" or "CHATBOT"
    private String filePath;    // File path for PDF (relative) or chatbot URL

    // Default constructor
    public Product() {}

    // Full constructor
    public Product(String id, String name, String description, double price,
                   double discount, double finalPrice, String type, String filePath) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.discount = discount;
        this.finalPrice = finalPrice;
        this.type = type;
        this.filePath = filePath;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public double getDiscount() { return discount; }
    public void setDiscount(double discount) { this.discount = discount; }

    public double getFinalPrice() { return finalPrice; }
    public void setFinalPrice(double finalPrice) { this.finalPrice = finalPrice; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    /**
     * Recalculates the final price based on price and discount percentage.
     */
    public void recalculateFinalPrice() {
        this.finalPrice = this.price - (this.price * this.discount / 100.0);
    }

    @Override
    public String toString() {
        return "Product{id='" + id + "', name='" + name + "', type='" + type +
               "', price=" + price + ", discount=" + discount + ", finalPrice=" + finalPrice + "}";
    }
}

