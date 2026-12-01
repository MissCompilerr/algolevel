package com.algolevel.user.service;

import com.algolevel.common.exception.DomainException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class UsernamePolicyService {

    private static final Pattern VALID_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,32}$");

    private static final Set<String> RESERVED_OR_BLOCKED =
            Set.of(
                    "admin",
                    "administrator",
                    "root",
                    "system",
                    "support",
                    "algolevel",
                    "moderator",
                    "staff",
                    "fuck",
                    "shit",
                    "bitch",
                    "asshole",
                    "bastard");

    public void validate(String username) {
        if (username == null || !VALID_USERNAME.matcher(username).matches()) {
            throw new DomainException(
                    "Username must be 3-32 characters and contain only letters, numbers, and"
                            + " underscores",
                    HttpStatus.BAD_REQUEST,
                    "INVALID_USERNAME");
        }
        String lower = username.toLowerCase(Locale.ROOT);
        for (String blocked : RESERVED_OR_BLOCKED) {
            if (lower.equals(blocked) || (blocked.length() >= 4 && lower.contains(blocked))) {
                throw new DomainException(
                        "Username is not allowed", HttpStatus.BAD_REQUEST, "USERNAME_NOT_ALLOWED");
            }
        }
    }
}
