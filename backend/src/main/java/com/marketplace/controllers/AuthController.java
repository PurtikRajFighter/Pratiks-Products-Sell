package com.marketplace.controllers;

import com.marketplace.services.AuthService;
import com.marketplace.utils.JwtUtil;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AuthController - REST endpoints for user registration and login.
 *
 * POST /api/auth/register  → Register a new user
 * POST /api/auth/login     → Login and receive JWT token (rate-limited: 5 attempts/min per IP)
 * GET  /api/auth/me        → Get current logged-in user info
 */
@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * Per-IP rate-limit buckets for the login endpoint.
     * Each IP gets 5 attempts per minute. Refills at 5 tokens/minute.
     */
    private final ConcurrentHashMap<String, Bucket> loginBuckets = new ConcurrentHashMap<>();

    private Bucket resolveBucket(String ip) {
        return loginBuckets.computeIfAbsent(ip, key -> {
            Bandwidth limit = Bandwidth.classic(5, Refill.greedy(5, Duration.ofMinutes(1)));
            return Bucket.builder().addLimit(limit).build();
        });
    }

    /**
     * POST /api/auth/register
     * Body: { "name": "...", "email": "...", "password": "..." }
     */
    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> body) {
        String name     = body.get("name");
        String email    = body.get("email");
        String password = body.get("password");

        Map<String, Object> result = authService.register(name, email, password);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * POST /api/auth/login
     * Body: { "email": "...", "password": "..." }
     * Rate limited: 5 attempts per minute per IP address.
     */
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, String> body,
            HttpServletRequest request) {

        // Rate limiting — block brute-force attacks
        String clientIp = getClientIp(request);
        Bucket bucket = resolveBucket(clientIp);
        if (!bucket.tryConsume(1)) {
            return ResponseEntity.status(429).body(Map.of(
                "success", false,
                "message", "Too many login attempts. Please wait 1 minute and try again."
            ));
        }

        String email    = body.get("email");
        String password = body.get("password");

        Map<String, Object> result = authService.login(email, password);

        if ((Boolean) result.get("success")) {
            return ResponseEntity.ok(result);
        } else {
            return ResponseEntity.status(401).body(result);
        }
    }

    /**
     * GET /api/auth/me
     * Header: Authorization: Bearer <token>
     * Returns current user info (no password).
     */
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getCurrentUser(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "No token provided"));
        }

        String token = authHeader.substring(7);
        if (!jwtUtil.validateToken(token)) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Invalid or expired token"));
        }

        String email = jwtUtil.getEmailFromToken(token);
        var user = authService.findUserByEmail(email);

        if (user == null) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "User not found"));
        }

        return ResponseEntity.ok(Map.of(
            "success", true,
            "userId", user.getId(),
            "name", user.getName(),
            "email", user.getEmail(),
            "role", user.getRole(),
            "purchasedProductIds", user.getPurchasedProductIds() != null ? user.getPurchasedProductIds() : ""
        ));
    }

    /**
     * Extracts the real client IP, respecting X-Forwarded-For from reverse proxies.
     */
    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
