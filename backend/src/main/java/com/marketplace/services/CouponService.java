package com.marketplace.services;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * CouponService - In-memory coupon / promo code system.
 *
 * Coupons are stored in memory (reset on restart). For production,
 * store them in a coupons.xlsx file using ExcelUtil — same pattern
 * as products.
 *
 * A coupon has:
 *   - code        (e.g. LAUNCH50)
 *   - discountPct (e.g. 50 = 50% off)
 *   - maxUses     (how many times it can be used total, -1 = unlimited)
 *   - usedCount   (how many times it has been used)
 *   - active      (can be deactivated without deleting)
 *
 * Admin API:
 *   POST /api/admin/coupons          → create coupon
 *   GET  /api/admin/coupons          → list all coupons
 *   DELETE /api/admin/coupons/{code} → delete coupon
 *
 * User API:
 *   POST /api/payment/validate-coupon → validate and get discount
 */
@Service
public class CouponService {

    private static final Logger logger = Logger.getLogger(CouponService.class.getName());

    // code → coupon data
    private final ConcurrentHashMap<String, Coupon> coupons = new ConcurrentHashMap<>();

    public CouponService() {
        // Seed a few default coupons on startup
        addCoupon("WELCOME20", 20, -1);   // 20% off, unlimited
        addCoupon("LAUNCH50",  50, 100);  // 50% off, max 100 uses
        addCoupon("SAVE10",    10, -1);   // 10% off, unlimited
    }

    /**
     * Validates a coupon code and returns the discount percentage.
     * Does NOT consume a use — call consumeCoupon() after payment succeeds.
     *
     * @return Map with { valid, discountPct, message }
     */
    public Map<String, Object> validateCoupon(String code) {
        if (code == null || code.trim().isEmpty()) {
            return Map.of("valid", false, "message", "Please enter a coupon code");
        }
        Coupon coupon = coupons.get(code.trim().toUpperCase());
        if (coupon == null) {
            return Map.of("valid", false, "message", "Invalid coupon code");
        }
        if (!coupon.active) {
            return Map.of("valid", false, "message", "This coupon has expired");
        }
        if (coupon.maxUses != -1 && coupon.usedCount >= coupon.maxUses) {
            return Map.of("valid", false, "message", "This coupon has reached its usage limit");
        }
        return Map.of(
            "valid",       true,
            "discountPct", coupon.discountPct,
            "message",     coupon.discountPct + "% discount applied!"
        );
    }

    /**
     * Applies a coupon discount to a price.
     * Returns the original price if the coupon is invalid.
     */
    public double applyDiscount(String code, double originalPrice) {
        Map<String, Object> result = validateCoupon(code);
        if (!(Boolean) result.get("valid")) return originalPrice;
        double pct = ((Number) result.get("discountPct")).doubleValue();
        return Math.round(originalPrice * (1 - pct / 100.0) * 100.0) / 100.0;
    }

    /**
     * Increments the usage count after a successful payment.
     */
    public void consumeCoupon(String code) {
        if (code == null) return;
        Coupon coupon = coupons.get(code.trim().toUpperCase());
        if (coupon != null) {
            coupon.usedCount++;
            logger.info("Coupon " + code + " used. Total uses: " + coupon.usedCount);
        }
    }

    /** Creates or overwrites a coupon. */
    public void addCoupon(String code, int discountPct, int maxUses) {
        coupons.put(code.toUpperCase(), new Coupon(code.toUpperCase(), discountPct, maxUses));
        logger.info("Coupon added: " + code + " (" + discountPct + "% off)");
    }

    /** Deactivates a coupon without deleting it. */
    public boolean deactivateCoupon(String code) {
        Coupon c = coupons.get(code.toUpperCase());
        if (c == null) return false;
        c.active = false;
        return true;
    }

    /** Returns all coupons (for admin panel). */
    public java.util.List<Map<String, Object>> getAllCoupons() {
        return coupons.values().stream().map(c -> {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("code",        c.code);
            m.put("discountPct", c.discountPct);
            m.put("maxUses",     c.maxUses == -1 ? "Unlimited" : c.maxUses);
            m.put("usedCount",   c.usedCount);
            m.put("active",      c.active);
            return m;
        }).toList();
    }

    // ── Inner record ──────────────────────────────────
    private static class Coupon {
        String code;
        int    discountPct;
        int    maxUses;   // -1 = unlimited
        int    usedCount = 0;
        boolean active   = true;

        Coupon(String code, int discountPct, int maxUses) {
            this.code        = code;
            this.discountPct = discountPct;
            this.maxUses     = maxUses;
        }
    }
}

