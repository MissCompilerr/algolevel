package com.algolevel.auth.service;

import com.algolevel.auth.config.AuthProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class AuthEmailService {

    private static final Logger log = LoggerFactory.getLogger(AuthEmailService.class);

    private final JavaMailSender mailSender;
    private final AuthProperties authProperties;
    private final String mailPassword;

    public AuthEmailService(
            JavaMailSender mailSender,
            AuthProperties authProperties,
            @Value("${spring.mail.password:}") String mailPassword) {
        this.mailSender = mailSender;
        this.authProperties = authProperties;
        this.mailPassword = mailPassword;
    }

    public boolean isMailConfigured() {
        return mailPassword != null && !mailPassword.isBlank();
    }

    public void sendVerificationEmail(String toEmail, String username, String rawToken) {
        String verifyUrl = authProperties.getFrontendBaseUrl() + "/verify-email?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(authProperties.getMail().getFrom());
        message.setTo(toEmail);
        message.setSubject("Verify your AlgoLevel email");
        message.setText(
                "Hi "
                        + username
                        + ",\n\nPlease verify your email address by opening the link below:\n"
                        + verifyUrl
                        + "\n\nThis link expires in "
                        + authProperties.getEmailVerification().getTtlHours()
                        + " hours.\n\n— AlgoLevel");

        mailSender.send(message);
        log.info("Dispatched verification email to recipient domain={}", extractDomain(toEmail));
    }

    public void sendPasswordResetEmail(String toEmail, String username, String rawToken) {
        String resetUrl = authProperties.getFrontendBaseUrl() + "/reset-password?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(authProperties.getMail().getFrom());
        message.setTo(toEmail);
        message.setSubject("Reset your AlgoLevel password");
        message.setText(
                "Hi "
                        + username
                        + ",\n\nUse the link below to reset your password:\n"
                        + resetUrl
                        + "\n\nThis link expires in "
                        + authProperties.getPasswordReset().getTtlMinutes()
                        + " minutes.\n\n"
                        + "If you did not request this, you can safely ignore it.\n\n"
                        + "— AlgoLevel");

        mailSender.send(message);
        log.info("Dispatched password reset email to recipient domain={}", extractDomain(toEmail));
    }

    private String extractDomain(String email) {
        int at = email.indexOf('@');
        return at >= 0 ? email.substring(at + 1) : "unknown";
    }
}
