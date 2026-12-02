package com.algolevel.auth.service;

import com.algolevel.common.exception.DomainException;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PasswordPolicyService {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;

    private static final Set<String> COMMON_PASSWORDS =
            Set.of(
                    "password123",
                    "password1234",
                    "1234567890",
                    "qwerty1234",
                    "qwertyuiop",
                    "letmein123",
                    "welcome123",
                    "admin12345",
                    "iloveyou12",
                    "algolevel123",
                    "changeme123",
                    "monkey1234",
                    "dragon1234",
                    "baseball12",
                    "football12",
                    "superman12");

    public void validate(String password, String email) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new DomainException(
                    "Password must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters",
                    HttpStatus.BAD_REQUEST,
                    "WEAK_PASSWORD");
        }

        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasUpper || !hasLower || !hasDigit) {
            throw new DomainException(
                    "Password must include uppercase, lowercase, and at least one digit",
                    HttpStatus.BAD_REQUEST,
                    "WEAK_PASSWORD");
        }

        String lower = password.toLowerCase(Locale.ROOT);
        if (COMMON_PASSWORDS.contains(lower)) {
            throw new DomainException(
                    "Password is too common; please choose a stronger password",
                    HttpStatus.BAD_REQUEST,
                    "COMMON_PASSWORD");
        }

        if (email != null && !email.isBlank()) {
            String localPart = email.split("@", 2)[0].toLowerCase(Locale.ROOT);
            if (localPart.length() >= 4 && lower.contains(localPart)) {
                throw new DomainException(
                        "Password must not contain your email address",
                        HttpStatus.BAD_REQUEST,
                        "WEAK_PASSWORD");
            }
        }
    }
}
