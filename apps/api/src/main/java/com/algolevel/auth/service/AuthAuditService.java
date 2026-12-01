package com.algolevel.auth.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class AuthAuditService {

    private static final Logger log = LoggerFactory.getLogger("AUTH_AUDIT");

    public void record(String event, UUID userId, String email, String ipAddress, String outcome) {
        log.info(
                "event={} userId={} email={} ip={} outcome={} requestId={}",
                event,
                userId != null ? userId : "none",
                maskEmail(email),
                ipAddress != null ? ipAddress : "unknown",
                outcome,
                MDC.get("X-Request-Id"));
    }

    private static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "none";
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? email.substring(at) : "");
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
