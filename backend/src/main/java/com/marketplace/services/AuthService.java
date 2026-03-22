package com.marketplace.services;

import com.marketplace.models.User;
import com.marketplace.utils.ExcelUtil;
import com.marketplace.utils.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * AuthService - Handles user registration and login logic.
 * Passwords are hashed with BCrypt before storage.
 */
@Service
public class AuthService {

    private static final Logger logger = Logger.getLogger(AuthService.class.getName());

    @Autowired
    private ExcelUtil excelUtil;

    @Autowired
    private JwtUtil jwtUtil;

    // BCrypt encoder for password hashing
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * Registers a new user.
     * Checks for duplicate email, hashes password, and writes to users.xlsx.
     *
     * @param name     User's full name
     * @param email    User's email
     * @param password Plain-text password
     * @return Map with success/error message
     */
    public Map<String, Object> register(String name, String email, String password) {
        Map<String, Object> response = new HashMap<>();

        // Validate input
        if (name == null || name.trim().isEmpty()) {
            response.put("success", false);
            response.put("message", "Name is required");
            return response;
        }
        if (email == null || !email.contains("@")) {
            response.put("success", false);
            response.put("message", "Valid email is required");
            return response;
        }
        if (password == null || password.length() < 6) {
            response.put("success", false);
            response.put("message", "Password must be at least 6 characters");
            return response;
        }

        // Check if email already exists
        List<User> users = excelUtil.readAllUsers();
        boolean emailExists = users.stream()
                .anyMatch(u -> u.getEmail().equalsIgnoreCase(email.trim()));
        if (emailExists) {
            response.put("success", false);
            response.put("message", "Email already registered. Please login.");
            return response;
        }

        // Create new user
        User user = new User();
        user.setId(UUID.randomUUID().toString());
        user.setName(name.trim());
        user.setEmail(email.trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(password)); // BCrypt hash
        user.setRole("USER");
        user.setPurchasedProductIds("");

        // Save to Excel
        excelUtil.writeUser(user);

        logger.info("New user registered: " + user.getEmail());

        response.put("success", true);
        response.put("message", "Registration successful! Please login.");
        return response;
    }

    /**
     * Logs in a user by verifying email and password.
     * Returns a JWT token on success.
     *
     * @param email    User's email
     * @param password Plain-text password
     * @return Map with token, user info, or error message
     */
    public Map<String, Object> login(String email, String password) {
        Map<String, Object> response = new HashMap<>();

        if (email == null || password == null) {
            response.put("success", false);
            response.put("message", "Email and password are required");
            return response;
        }

        // Find user by email
        List<User> users = excelUtil.readAllUsers();
        User foundUser = users.stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email.trim()))
                .findFirst()
                .orElse(null);

        if (foundUser == null) {
            response.put("success", false);
            response.put("message", "No account found with this email");
            return response;
        }

        // Verify password
        if (!passwordEncoder.matches(password, foundUser.getPassword())) {
            response.put("success", false);
            response.put("message", "Incorrect password");
            return response;
        }

        // Generate JWT token
        String token = jwtUtil.generateToken(foundUser.getEmail(), foundUser.getRole());

        logger.info("User logged in: " + foundUser.getEmail());

        // Return token and basic user info (never return password)
        response.put("success", true);
        response.put("message", "Login successful");
        response.put("token", token);
        response.put("userId", foundUser.getId());
        response.put("name", foundUser.getName());
        response.put("email", foundUser.getEmail());
        response.put("role", foundUser.getRole());
        return response;
    }

    /**
     * Finds a user by their email address.
     */
    public User findUserByEmail(String email) {
        return excelUtil.readAllUsers().stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(email))
                .findFirst()
                .orElse(null);
    }

    /**
     * Finds a user by their ID.
     */
    public User findUserById(String userId) {
        return excelUtil.readAllUsers().stream()
                .filter(u -> u.getId().equals(userId))
                .findFirst()
                .orElse(null);
    }
}

