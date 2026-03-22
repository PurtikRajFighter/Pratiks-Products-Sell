package com.marketplace.controllers;

import com.marketplace.models.Product;
import com.marketplace.services.AuthService;
import com.marketplace.services.PaymentService;
import com.marketplace.services.ProductService;
import com.marketplace.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * ProductController - REST endpoints for product listing and digital delivery.
 *
 * GET  /api/products              → List all products
 * GET  /api/products/{id}         → Get a single product
 * GET  /api/products/download/{id}→ Download a PDF product (must be purchased)
 * GET  /api/products/my           → Get user's purchased products list
 */
@RestController
@RequestMapping("/api/products")
@CrossOrigin(origins = "*")
public class ProductController {

    @Autowired
    private ProductService productService;

    @Autowired
    private AuthService authService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private JwtUtil jwtUtil;

    @Value("${products.base-path}")
    private String productsBasePath;

    /**
     * GET /api/products
     * Returns all products (public endpoint).
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllProducts() {
        List<Product> products = productService.getAllProducts();
        return ResponseEntity.ok(Map.of(
            "success", true,
            "products", products,
            "count", products.size()
        ));
    }

    /**
     * GET /api/products/{id}
     * Returns a single product by ID (public endpoint).
     */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getProduct(@PathVariable String id) {
        Product product = productService.getProductById(id);
        if (product == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "Product not found"));
        }
        return ResponseEntity.ok(Map.of("success", true, "product", product));
    }

    /**
     * GET /api/products/my
     * Returns all products purchased by the logged-in user.
     * Header: Authorization: Bearer <token>
     */
    @GetMapping("/my")
    public ResponseEntity<Object> getMyProducts(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        String userId = extractUserId(authHeader);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Unauthorized"));
        }

        List<Map<String, Object>> purchases = paymentService.getUserPurchases(userId);
        return ResponseEntity.ok(Map.of(
            "success", true,
            "purchases", purchases,
            "count", purchases.size()
        ));
    }

    /**
     * GET /api/products/download/{id}?userId={userId}&token={paymentId}
     * Serves the PDF file for download — only if the user has purchased it.
     */
    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> downloadProduct(
            @PathVariable String id,
            @RequestParam String userId,
            @RequestParam(required = false) String token,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        // Verify user is authenticated
        String authenticatedUserId = extractUserId(authHeader);
        if (authenticatedUserId == null) {
            return ResponseEntity.status(401).build();
        }

        // Security: ensure the user ID in the request matches the token
        if (!authenticatedUserId.equals(userId)) {
            return ResponseEntity.status(403).build();
        }

        // Check if user has purchased this product
        var user = authService.findUserById(userId);
        if (user == null) return ResponseEntity.status(404).build();

        String purchasedIds = user.getPurchasedProductIds();
        boolean hasPurchased = purchasedIds != null &&
                Arrays.asList(purchasedIds.split(",")).stream()
                      .anyMatch(pid -> pid.trim().equals(id));

        if (!hasPurchased) {
            return ResponseEntity.status(403).build(); // Forbidden
        }

        // Get product and serve the file
        Product product = productService.getProductById(id);
        if (product == null || !"PDF".equalsIgnoreCase(product.getType())) {
            return ResponseEntity.status(404).build();
        }

        // Resolve file path (relative to products base path)
        String filePath = productsBasePath + "/" + product.getFilePath();
        File file = new File(filePath);

        if (!file.exists()) {
            // Return a clear error instead of a silent 404 — file missing from server
            return ResponseEntity.status(404)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .build();
        }

        // Use InputStreamResource for chunked, memory-efficient streaming (handles large PDFs)
        String fileName = product.getName().replaceAll("[^a-zA-Z0-9.-]", "_") + ".pdf";
        try {
            InputStreamResource resource = new InputStreamResource(new FileInputStream(file));
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(file.length())
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                    .body(resource);
        } catch (java.io.FileNotFoundException e) {
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * Extracts the authenticated user's ID from the JWT token.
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

