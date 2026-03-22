package com.marketplace.services;

import com.marketplace.models.Product;
import com.marketplace.utils.ExcelUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * ProductService - Handles all product-related business logic.
 * Products are stored in products.xlsx via ExcelUtil.
 */
@Service
public class ProductService {

    private static final Logger logger = Logger.getLogger(ProductService.class.getName());

    @Autowired
    private ExcelUtil excelUtil;

    /**
     * Returns all available products.
     */
    public List<Product> getAllProducts() {
        return excelUtil.readAllProducts();
    }

    /**
     * Finds a product by its ID.
     *
     * @param productId Product UUID
     * @return Product or null if not found
     */
    public Product getProductById(String productId) {
        return excelUtil.readAllProducts().stream()
                .filter(p -> p.getId().equals(productId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Adds a new product to products.xlsx.
     * Validates input and calculates finalPrice.
     *
     * @param name        Product name
     * @param description Product description
     * @param price       Original price (INR)
     * @param discount    Discount percentage (0-100)
     * @param type        "PDF" or "CHATBOT"
     * @param filePath    File path for PDF or chatbot URL
     * @return Map with success/error and new product
     */
    public Map<String, Object> addProduct(String name, String description, double price,
                                           double discount, String type, String filePath) {
        Map<String, Object> response = new HashMap<>();

        // Validation
        if (name == null || name.trim().isEmpty()) {
            response.put("success", false);
            response.put("message", "Product name is required");
            return response;
        }
        if (price <= 0) {
            response.put("success", false);
            response.put("message", "Price must be greater than 0");
            return response;
        }
        if (discount < 0 || discount > 100) {
            response.put("success", false);
            response.put("message", "Discount must be between 0 and 100");
            return response;
        }
        if (type == null || (!type.equalsIgnoreCase("PDF") && !type.equalsIgnoreCase("CHATBOT"))) {
            response.put("success", false);
            response.put("message", "Product type must be PDF or CHATBOT");
            return response;
        }

        // Calculate final price after discount
        double finalPrice = price - (price * discount / 100.0);

        Product product = new Product();
        product.setId(UUID.randomUUID().toString());
        product.setName(name.trim());
        product.setDescription(description != null ? description.trim() : "");
        product.setPrice(price);
        product.setDiscount(discount);
        product.setFinalPrice(Math.round(finalPrice * 100.0) / 100.0); // Round to 2 decimal places
        product.setType(type.toUpperCase());
        product.setFilePath(filePath != null ? filePath.trim() : "");

        excelUtil.writeProduct(product);
        logger.info("New product added: " + product.getName() + " (ID: " + product.getId() + ")");

        response.put("success", true);
        response.put("message", "Product added successfully");
        response.put("product", product);
        return response;
    }

    /**
     * Updates an existing product.
     *
     * @param productId   ID of the product to update
     * @param name        Updated name
     * @param description Updated description
     * @param price       Updated price
     * @param discount    Updated discount
     * @param type        Updated type
     * @param filePath    Updated file path
     * @return Map with success/error
     */
    public Map<String, Object> updateProduct(String productId, String name, String description,
                                              double price, double discount, String type, String filePath) {
        Map<String, Object> response = new HashMap<>();

        Product existing = getProductById(productId);
        if (existing == null) {
            response.put("success", false);
            response.put("message", "Product not found");
            return response;
        }

        // Update fields
        if (name != null && !name.trim().isEmpty()) existing.setName(name.trim());
        if (description != null) existing.setDescription(description.trim());
        if (price > 0) existing.setPrice(price);
        if (discount >= 0 && discount <= 100) existing.setDiscount(discount);
        if (type != null && !type.isEmpty()) existing.setType(type.toUpperCase());
        if (filePath != null) existing.setFilePath(filePath.trim());

        // Recalculate final price
        existing.recalculateFinalPrice();
        existing.setFinalPrice(Math.round(existing.getFinalPrice() * 100.0) / 100.0);

        boolean updated = excelUtil.updateProduct(existing);
        if (updated) {
            logger.info("Product updated: " + existing.getId());
            response.put("success", true);
            response.put("message", "Product updated successfully");
            response.put("product", existing);
        } else {
            response.put("success", false);
            response.put("message", "Failed to update product");
        }
        return response;
    }

    /**
     * Deletes a product by ID.
     *
     * @param productId Product UUID to delete
     * @return Map with success/error
     */
    public Map<String, Object> deleteProduct(String productId) {
        Map<String, Object> response = new HashMap<>();

        boolean deleted = excelUtil.deleteProduct(productId);
        if (deleted) {
            logger.info("Product deleted: " + productId);
            response.put("success", true);
            response.put("message", "Product deleted successfully");
        } else {
            response.put("success", false);
            response.put("message", "Product not found or could not be deleted");
        }
        return response;
    }
}

