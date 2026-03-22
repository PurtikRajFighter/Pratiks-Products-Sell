package com.marketplace.controllers;

import com.marketplace.models.Product;
import com.marketplace.models.Purchase;
import com.marketplace.services.AuthService;
import com.marketplace.services.CouponService;
import com.marketplace.services.ProductService;
import com.marketplace.utils.ExcelUtil;
import com.marketplace.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AdminController - REST endpoints for admin product management and sales stats.
 * All endpoints require a valid JWT token with ADMIN role.
 *
 * POST   /api/admin/products          → Add a new product
 * PUT    /api/admin/products/{id}     → Update an existing product
 * DELETE /api/admin/products/{id}     → Delete a product
 * GET    /api/admin/products          → List all products (admin view)
 * GET    /api/admin/stats             → Sales stats (revenue, units, recent purchases)
 */
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminController {

    @Autowired private ProductService productService;
    @Autowired private AuthService authService;
    @Autowired private ExcelUtil excelUtil;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CouponService couponService;

    // ...existing code...

    /**
     * GET /api/admin/stats
     * Returns total revenue, total sales, per-product breakdown, and recent purchases.
     */
    @GetMapping("/stats")
    public ResponseEntity<Object> getSalesStats(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (!isAdmin(authHeader)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        }

        List<Purchase> allPurchases = excelUtil.readAllPurchases();
        List<Purchase> completed    = allPurchases.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()))
                .toList();

        // Total revenue
        double totalRevenue = 0;
        for (Purchase p : completed) {
            Product product = productService.getProductById(p.getProductId());
            if (product != null) totalRevenue += product.getFinalPrice();
        }

        // Per-product sales count
        Map<String, Long> salesByProduct = completed.stream()
                .collect(Collectors.groupingBy(Purchase::getProductId, Collectors.counting()));

        List<Map<String, Object>> productBreakdown = new ArrayList<>();
        for (Map.Entry<String, Long> entry : salesByProduct.entrySet()) {
            Product product = productService.getProductById(entry.getKey());
            if (product == null) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productId",   product.getId());
            row.put("productName", product.getName());
            row.put("productType", product.getType());
            row.put("unitsSold",   entry.getValue());
            row.put("revenue",     product.getFinalPrice() * entry.getValue());
            productBreakdown.add(row);
        }
        productBreakdown.sort((a, b) -> Long.compare((Long) b.get("unitsSold"), (Long) a.get("unitsSold")));

        // Recent 10 purchases enriched
        List<Map<String, Object>> recent = new ArrayList<>();
        List<Purchase> sorted = new ArrayList<>(completed);
        sorted.sort((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()));
        for (Purchase p : sorted.stream().limit(10).toList()) {
            Product product = productService.getProductById(p.getProductId());
            var user = authService.findUserById(p.getUserId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("paymentId",   p.getPaymentId());
            row.put("timestamp",   p.getTimestamp());
            row.put("productName", product != null ? product.getName() : "Unknown");
            row.put("amount",      product != null ? product.getFinalPrice() : 0);
            row.put("buyerEmail",  user != null ? user.getEmail() : "Unknown");
            row.put("buyerName",   user != null ? user.getName() : "Unknown");
            recent.add(row);
        }

        // Total registered users
        long totalUsers = excelUtil.readAllUsers().stream()
                .filter(u -> "USER".equals(u.getRole())).count();

        return ResponseEntity.ok(Map.of(
            "success",          true,
            "totalRevenue",     Math.round(totalRevenue * 100.0) / 100.0,
            "totalSales",       completed.size(),
            "totalUsers",       totalUsers,
            "totalProducts",    productService.getAllProducts().size(),
            "productBreakdown", productBreakdown,
            "recentPurchases",  recent
        ));
    }


    /**
     * GET /api/admin/products
     * Returns all products (same as public, but admin-only route for management UI).
     */
    @GetMapping("/products")
    public ResponseEntity<Object> getAllProducts(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (!isAdmin(authHeader)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        }
        var products = productService.getAllProducts();
        return ResponseEntity.ok(Map.of("success", true, "products", products));
    }

    /**
     * POST /api/admin/products
     * Header: Authorization: Bearer <admin-token>
     * Body: {
     *   "name": "...",
     *   "description": "...",
     *   "price": 999.0,
     *   "discount": 10,
     *   "type": "PDF",
     *   "filePath": "ebook.pdf"
     * }
     */
    @PostMapping("/products")
    public ResponseEntity<Map<String, Object>> addProduct(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (!isAdmin(authHeader)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        }

        String name        = (String) body.get("name");
        String description = (String) body.getOrDefault("description", "");
        double price       = toDouble(body.get("price"));
        double discount    = toDouble(body.getOrDefault("discount", 0));
        String type        = (String) body.get("type");
        String filePath    = (String) body.getOrDefault("filePath", "");

        Map<String, Object> result = productService.addProduct(name, description, price, discount, type, filePath);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * PUT /api/admin/products/{id}
     * Header: Authorization: Bearer <admin-token>
     * Body: same fields as POST, all optional (only provided fields will be updated)
     */
    @PutMapping("/products/{id}")
    public ResponseEntity<Map<String, Object>> updateProduct(
            @PathVariable String id,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (!isAdmin(authHeader)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        }

        String name        = (String) body.getOrDefault("name", null);
        String description = (String) body.getOrDefault("description", null);
        double price       = toDouble(body.getOrDefault("price", -1));
        double discount    = toDouble(body.getOrDefault("discount", -1));
        String type        = (String) body.getOrDefault("type", null);
        String filePath    = (String) body.getOrDefault("filePath", null);

        Map<String, Object> result = productService.updateProduct(id, name, description, price, discount, type, filePath);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * DELETE /api/admin/products/{id}
     * Header: Authorization: Bearer <admin-token>
     */
    @DeleteMapping("/products/{id}")
    public ResponseEntity<Map<String, Object>> deleteProduct(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (!isAdmin(authHeader)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        }

        Map<String, Object> result = productService.deleteProduct(id);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.status(404).body(result);
        }
    }

    // ─────────────────────────────────────────
    // COUPON MANAGEMENT
    // ─────────────────────────────────────────

    /**
     * GET /api/admin/coupons — list all coupons
     */
    @GetMapping("/coupons")
    public ResponseEntity<Object> getCoupons(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (!isAdmin(authHeader)) return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        return ResponseEntity.ok(Map.of("success", true, "coupons", couponService.getAllCoupons()));
    }

    /**
     * POST /api/admin/coupons
     * Body: { "code": "SAVE30", "discountPct": 30, "maxUses": 50 }
     */
    @PostMapping("/coupons")
    public ResponseEntity<Object> addCoupon(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (!isAdmin(authHeader)) return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        String code = (String) body.get("code");
        int discountPct = ((Number) body.getOrDefault("discountPct", 10)).intValue();
        int maxUses     = ((Number) body.getOrDefault("maxUses", -1)).intValue();
        if (code == null || code.trim().isEmpty()) return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Code is required"));
        couponService.addCoupon(code.trim().toUpperCase(), discountPct, maxUses);
        return ResponseEntity.ok(Map.of("success", true, "message", "Coupon " + code.toUpperCase() + " created"));
    }

    /**
     * DELETE /api/admin/coupons/{code} — deactivates a coupon
     */
    @DeleteMapping("/coupons/{code}")
    public ResponseEntity<Object> deleteCoupon(
            @PathVariable String code,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (!isAdmin(authHeader)) return ResponseEntity.status(403).body(Map.of("success", false, "message", "Admin access required"));
        boolean ok = couponService.deactivateCoupon(code);
        if (ok) return ResponseEntity.ok(Map.of("success", true, "message", "Coupon deactivated"));
        return ResponseEntity.status(404).body(Map.of("success", false, "message", "Coupon not found"));
    }

    /**
     * Validates that the request has a valid JWT token with ADMIN role.
     */
    private boolean isAdmin(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) return false;
        String token = authHeader.substring(7);
        if (!jwtUtil.validateToken(token)) return false;
        String role = jwtUtil.getRoleFromToken(token);
        return "ADMIN".equals(role);
    }

    /**
     * Safely converts an object to double.
     */
    private double toDouble(Object value) {
        if (value == null) return 0.0;
        if (value instanceof Number) return ((Number) value).doubleValue();
        try { return Double.parseDouble(value.toString()); }
        catch (NumberFormatException e) { return 0.0; }
    }
}

