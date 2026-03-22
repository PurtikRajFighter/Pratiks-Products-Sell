package com.marketplace.services;

import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Properties;
import java.util.logging.Logger;

/**
 * EmailService - Sends purchase confirmation emails after every successful payment.
 *
 * Sender: pratikrajpr3530@gmail.com
 * Recipient: whatever email the buyer registered with
 *
 * Mail auto-configuration is excluded from Spring Boot startup (see MarketplaceApplication).
 * This service creates its own JavaMailSender only when mail is enabled + password is set,
 * so startup is always fast regardless of mail config.
 *
 * TO ENABLE EMAILS:
 *   1. Get Gmail App Password: https://myaccount.google.com/apppasswords
 *      (It is NOT your regular Gmail password — it's a 16-char code Gmail
 *       generates for apps to send on your behalf)
 *   2. In application.properties set:
 *        mail.enabled=true
 *        spring.mail.password=abcdefghijklmnop   (no spaces)
 *   3. Restart backend — every buyer now gets a receipt email
 */
@Service
public class EmailService {

    private static final Logger logger = Logger.getLogger(EmailService.class.getName());

    @Value("${mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${spring.mail.username:pratikrajpr3530@gmail.com}")
    private String fromEmail;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${mail.from.name:Pratik's Digital Marketplace}")
    private String fromName;

    /** Lazily created — only built on first send attempt if mail is enabled. */
    private JavaMailSender mailSender;

    private JavaMailSender getMailSender() {
        if (mailSender != null) return mailSender;
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("smtp.gmail.com");
        sender.setPort(587);
        sender.setUsername(fromEmail);
        sender.setPassword(mailPassword);
        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth",                "true");
        props.put("mail.smtp.starttls.enable",     "true");
        props.put("mail.smtp.starttls.required",   "true");
        props.put("mail.smtp.connectiontimeout",   "5000");
        props.put("mail.smtp.timeout",             "5000");
        props.put("mail.smtp.writetimeout",        "5000");
        mailSender = sender;
        return mailSender;
    }

    public void sendPurchaseConfirmation(String toEmail, String toName,
                                         String productName, String productType,
                                         double amount, String paymentId,
                                         String accessInfo) {
        if (!mailEnabled || mailPassword == null || mailPassword.trim().isEmpty()) {
            logger.info("Email skipped (disabled or no password set) for: " + toEmail);
            return;
        }
        try {
            JavaMailSender sender = getMailSender();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail, fromName);
            helper.setTo(toEmail);
            helper.setSubject("Purchase Confirmed: " + productName);
            helper.setText(buildEmailHtml(toName, productName, productType, amount, paymentId, accessInfo), true);
            sender.send(message);
            logger.info("Purchase confirmation sent to: " + toEmail);
        } catch (Exception e) {
            // Never let email failure break the payment flow
            logger.warning("Failed to send email to " + toEmail + ": " + e.getMessage());
        }
    }

    /**
     * Builds the HTML body of the purchase confirmation email.
     */
    private String buildEmailHtml(String name, String productName, String productType,
                                   double amount, String paymentId, String accessInfo) {
        String accessSection;
        if ("PDF".equalsIgnoreCase(productType)) {
            accessSection = """
                <p style="margin:0 0 16px">Your PDF is ready. Log in to your dashboard to download it anytime:</p>
                <a href="https://yourdomain.com/dashboard.html"
                   style="display:inline-block;background:#6c47ff;color:#fff;padding:12px 28px;
                          border-radius:8px;text-decoration:none;font-weight:600;font-size:15px">
                   Go to My Dashboard
                </a>
                """;
        } else {
            accessSection = """
                <p style="margin:0 0 16px">Your chatbot access is ready:</p>
                <a href="%s"
                   style="display:inline-block;background:#6c47ff;color:#fff;padding:12px 28px;
                          border-radius:8px;text-decoration:none;font-weight:600;font-size:15px">
                   Access Chatbot
                </a>
                """.formatted(accessInfo != null ? accessInfo : "#");
        }

        return """
            <!DOCTYPE html>
            <html>
            <head><meta charset="UTF-8"></head>
            <body style="margin:0;padding:0;background:#f4f4f8;font-family:'Segoe UI',Arial,sans-serif">
              <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f4f8;padding:40px 0">
                <tr><td align="center">
                  <table width="560" cellpadding="0" cellspacing="0"
                         style="background:#1a1a2e;border-radius:12px;overflow:hidden;max-width:560px">
                    <!-- Header -->
                    <tr>
                      <td style="background:#6c47ff;padding:28px 32px;text-align:center">
                        <h1 style="color:#fff;margin:0;font-size:22px">🛍️ Pratik's Market</h1>
                        <p style="color:rgba(255,255,255,0.8);margin:6px 0 0;font-size:14px">Purchase Confirmation</p>
                      </td>
                    </tr>
                    <!-- Body -->
                    <tr>
                      <td style="padding:32px;color:#e8e8f0">
                        <p style="font-size:18px;font-weight:600;margin:0 0 8px">Hi %s 👋</p>
                        <p style="color:#a0a0b0;margin:0 0 24px">Your payment was successful. Here are your order details:</p>

                        <!-- Order Box -->
                        <table width="100%%" cellpadding="0" cellspacing="0"
                               style="background:#16213e;border:1px solid rgba(108,71,255,0.2);
                                      border-radius:8px;margin-bottom:24px">
                          <tr>
                            <td style="padding:20px">
                              <table width="100%%">
                                <tr>
                                  <td style="color:#a0a0b0;font-size:13px;padding-bottom:8px">PRODUCT</td>
                                  <td style="color:#fff;font-weight:600;text-align:right;font-size:13px;padding-bottom:8px">%s</td>
                                </tr>
                                <tr>
                                  <td style="color:#a0a0b0;font-size:13px;padding-bottom:8px">TYPE</td>
                                  <td style="color:#fff;text-align:right;font-size:13px;padding-bottom:8px">%s</td>
                                </tr>
                                <tr>
                                  <td style="color:#a0a0b0;font-size:13px;padding-bottom:8px">AMOUNT PAID</td>
                                  <td style="color:#4dda78;font-weight:700;text-align:right;font-size:15px;padding-bottom:8px">
                                    ₹%.0f
                                  </td>
                                </tr>
                                <tr>
                                  <td style="color:#a0a0b0;font-size:13px">PAYMENT ID</td>
                                  <td style="color:#a0a0b0;font-size:11px;text-align:right;font-family:monospace">%s</td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                        </table>

                        <!-- Access Button -->
                        %s

                        <p style="color:#a0a0b0;font-size:13px;margin:24px 0 0;line-height:1.6">
                          Keep this email as your purchase receipt.<br>
                          Questions? Reply to this email or contact us at admin@demo.com
                        </p>
                      </td>
                    </tr>
                    <!-- Footer -->
                    <tr>
                      <td style="background:#0f3460;padding:16px 32px;text-align:center">
                        <p style="color:#a0a0b0;font-size:12px;margin:0">
                          © 2026 Pratik's Digital Marketplace • Payments secured by Razorpay
                        </p>
                      </td>
                    </tr>
                  </table>
                </td></tr>
              </table>
            </body>
            </html>
            """.formatted(name, productName, productType, amount, paymentId, accessSection);
    }
}
