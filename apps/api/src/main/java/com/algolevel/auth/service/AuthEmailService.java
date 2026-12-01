package com.algolevel.auth.service;

import com.algolevel.auth.config.AuthProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class AuthEmailService {

    private static final Logger log = LoggerFactory.getLogger(AuthEmailService.class);

    private final JavaMailSender mailSender;
    private final AuthProperties authProperties;

    public AuthEmailService(JavaMailSender mailSender, AuthProperties authProperties) {
        this.mailSender = mailSender;
        this.authProperties = authProperties;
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

    private String extractDomain(String email) {
        int at = email.indexOf('@');
        return at >= 0 ? email.substring(at + 1) : "unknown";
    }
}
