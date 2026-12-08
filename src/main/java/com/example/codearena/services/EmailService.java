package com.example.codearena.services;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Sends transactional emails (e.g. account verification links) via SMTP,
 * or logs the verification link to the console when SMTP is not configured.
 */
@Service
@RequiredArgsConstructor
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from:noreply@codearena.local}")
    private String fromAddress;

    public void sendVerificationEmail(String toEmail, String name, String verificationUrl) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();

        if (mailSender == null || mailHost == null || mailHost.isBlank()) {
            System.out.println("====================================================");
            System.out.println("[DEV EMAIL] SMTP not configured (MAIL_HOST is blank).");
            System.out.println("To: " + toEmail);
            System.out.println("Verification Link: " + verificationUrl);
            System.out.println("====================================================");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject("Verify your CodeArena email address");
            helper.setText(buildVerificationEmailHtml(name, verificationUrl), true);
            mailSender.send(message);
        } catch (MessagingException ex) {
            throw new RuntimeException("Failed to compose verification email", ex);
        }
    }

    private String buildVerificationEmailHtml(String name, String verificationUrl) {
        String safeName = HtmlUtils.htmlEscape(name != null ? name : "there");
        String safeUrl = HtmlUtils.htmlEscape(verificationUrl);
        return """
                <div style="font-family: Arial, sans-serif; max-width: 560px; margin: 0 auto; padding: 24px; background: #0f172a; color: #f1f5f9; border-radius: 12px;">
                  <h2 style="margin-top: 0; color: #818cf8;">Welcome to CodeArena</h2>
                  <p>Hi %s,</p>
                  <p>Thanks for registering! Please verify your email address before signing in and using CodeArena.</p>
                  <p style="margin: 28px 0;">
                    <a href="%s" style="background: #6366f1; color: #ffffff; padding: 12px 24px; text-decoration: none; border-radius: 8px; font-weight: bold; display: inline-block;">
                      Verify Email Address
                    </a>
                  </p>
                  <p style="font-size: 13px; color: #94a3b8;">Or copy and paste this link into your browser:</p>
                  <p style="font-size: 13px; word-break: break-all; color: #a5b4fc;">%s</p>
                  <p style="font-size: 12px; color: #64748b; margin-top: 24px;">This link expires in 24 hours. If you did not create an account, you can safely ignore this email.</p>
                </div>
                """.formatted(safeName, safeUrl, safeUrl);
    }
}
