package com.marketplace.config;

import com.marketplace.models.Product;
import com.marketplace.models.User;
import com.marketplace.utils.ExcelUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * DataSeeder - Seeds initial data into Excel files on first run.
 * Skipped automatically if Excel files already contain data.
 *
 * Demo credentials:
 *   User:  user@demo.com  / password123
 *   Admin: admin@demo.com / admin123
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger logger = Logger.getLogger(DataSeeder.class.getName());

    @Autowired
    private ExcelUtil excelUtil;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public void run(String... args) {
        seedUsers();
        seedProducts();
    }

    // Fixed IDs for the first 3 PDF products so we can pre-assign them to the demo user
    private static final String PRODUCT_ID_1 = "demo-product-001-freelancing";
    private static final String PRODUCT_ID_2 = "demo-product-002-instagram";
    private static final String PRODUCT_ID_3 = "demo-product-003-stockmarket";

    private void seedUsers() {
        List<User> existingUsers = excelUtil.readAllUsers();
        if (!existingUsers.isEmpty()) {
            logger.info("Users already seeded, skipping...");
            return;
        }

        logger.info("Seeding demo users...");

        User user = new User();
        user.setId(UUID.randomUUID().toString());
        user.setName("Demo User");
        user.setEmail("user@demo.com");
        user.setPassword(passwordEncoder.encode("password123"));
        user.setRole("USER");
        // Pre-assign 3 PDF products so the demo user can download immediately without paying
        user.setPurchasedProductIds(PRODUCT_ID_1 + "," + PRODUCT_ID_2 + "," + PRODUCT_ID_3);
        excelUtil.writeUser(user);

        User admin = new User();
        admin.setId(UUID.randomUUID().toString());
        admin.setName("Admin Pratik");
        admin.setEmail("admin@demo.com");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setRole("ADMIN");
        admin.setPurchasedProductIds("");
        excelUtil.writeUser(admin);

        logger.info("Demo users seeded: user@demo.com / admin@demo.com");
    }

    private void seedProducts() {
        List<Product> existingProducts = excelUtil.readAllProducts();
        if (!existingProducts.isEmpty()) {
            logger.info("Products already seeded, skipping...");
            return;
        }

        logger.info("Seeding sample products...");

        // PDF 1 — pre-assigned to demo user
        Product p1 = new Product();
        p1.setId(PRODUCT_ID_1);
        p1.setName("Freelancing Blueprint: 0 to Rs.1L/Month");
        p1.setDescription("Step-by-step guide to landing your first freelance clients on Upwork, Fiverr & LinkedIn. Covers proposal templates, pricing strategy, and a 30-day action plan. 120 pages.");
        p1.setPrice(799.0);
        p1.setDiscount(25.0);
        p1.setFinalPrice(599.0);
        p1.setType("PDF");
        p1.setFilePath("freelancing_blueprint.pdf");
        excelUtil.writeProduct(p1);

        // PDF 2 — pre-assigned to demo user
        Product p2 = new Product();
        p2.setId(PRODUCT_ID_2);
        p2.setName("Instagram Growth Masterclass 2025");
        p2.setDescription("Proven strategies to grow from 0 to 10K followers in 90 days. Covers content calendar, Reels strategy, hashtag research, and brand deals. PDF + templates included.");
        p2.setPrice(999.0);
        p2.setDiscount(30.0);
        p2.setFinalPrice(699.0);
        p2.setType("PDF");
        p2.setFilePath("instagram_growth_masterclass.pdf");
        excelUtil.writeProduct(p2);

        // PDF 3 — pre-assigned to demo user
        Product p3 = new Product();
        p3.setId(PRODUCT_ID_3);
        p3.setName("Stock Market for Beginners - Complete Notes");
        p3.setDescription("Everything you need to start investing: how markets work, reading charts, mutual funds, SIP planning, and common mistakes to avoid. Simple language, 80 pages with examples.");
        p3.setPrice(599.0);
        p3.setDiscount(0.0);
        p3.setFinalPrice(599.0);
        p3.setType("PDF");
        p3.setFilePath("stock_market_beginners.pdf");
        excelUtil.writeProduct(p3);

        // PDF 4
        Product p4 = new Product();
        p4.setId(UUID.randomUUID().toString());
        p4.setName("Business Plan & Pitch Deck Templates (10-in-1 Pack)");
        p4.setDescription("10 professionally designed business plan and investor pitch deck templates. Trusted by 2000+ entrepreneurs. Works with Canva, PowerPoint & Figma.");
        p4.setPrice(1499.0);
        p4.setDiscount(33.0);
        p4.setFinalPrice(999.0);
        p4.setType("PDF");
        p4.setFilePath("business_plan_templates.pdf");
        excelUtil.writeProduct(p4);

        // PDF 5
        Product p5 = new Product();
        p5.setId(UUID.randomUUID().toString());
        p5.setName("Python for Data Science - Complete Notes");
        p5.setDescription("Detailed notes and exercises for Python, Pandas, NumPy, Matplotlib, and Machine Learning basics. Used by 5000+ students. Perfect for beginners to intermediate level.");
        p5.setPrice(799.0);
        p5.setDiscount(50.0);
        p5.setFinalPrice(399.0);
        p5.setType("PDF");
        p5.setFilePath("python_datascience.pdf");
        excelUtil.writeProduct(p5);

        // CHATBOT 1
        Product c1 = new Product();
        c1.setId(UUID.randomUUID().toString());
        c1.setName("AI Business Advisor - 6 Months Access");
        c1.setDescription("Unlimited access to our AI-powered business advisor chatbot for 6 months. Ask anything about marketing, pricing, finance, and business strategy.");
        c1.setPrice(2999.0);
        c1.setDiscount(0.0);
        c1.setFinalPrice(2999.0);
        c1.setType("CHATBOT");
        c1.setFilePath("https://chatbot.yourdomain.com/access");
        excelUtil.writeProduct(c1);

        // CHATBOT 2
        Product c2 = new Product();
        c2.setId(UUID.randomUUID().toString());
        c2.setName("AI Resume Builder - 6 Months Access");
        c2.setDescription("Get 6 months of unlimited access to our AI-powered resume builder. Tailors your CV for any job role, optimises for ATS, and suggests strong action verbs.");
        c2.setPrice(1999.0);
        c2.setDiscount(0.0);
        c2.setFinalPrice(1999.0);
        c2.setType("CHATBOT");
        c2.setFilePath("https://resume.yourdomain.com/access");
        excelUtil.writeProduct(c2);

        logger.info("7 sample products seeded (5 PDFs + 2 Chatbots)");
    }
}
