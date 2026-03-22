package com.marketplace;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.autoconfigure.mail.MailSenderValidatorAutoConfiguration;

/**
 * MarketplaceApplication - Entry point for the Digital Product Marketplace.
 *
 * Mail auto-configuration is excluded here so Spring never attempts an SMTP
 * connection on startup. EmailService wires JavaMailSender manually only when
 * mail.enabled=true and a password is configured.
 *
 * Run: mvn spring-boot:run
 * API Base: http://localhost:9090/api
 */
@SpringBootApplication(exclude = {
    MailSenderAutoConfiguration.class,
    MailSenderValidatorAutoConfiguration.class
})
public class MarketplaceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketplaceApplication.class, args);
        System.out.println("\n========================================");
        System.out.println("  Digital Product Marketplace Started!");
        System.out.println("  API: http://localhost:8080/api");
        System.out.println("  Open frontend/index.html to get started");
        System.out.println("========================================\n");
    }
}

