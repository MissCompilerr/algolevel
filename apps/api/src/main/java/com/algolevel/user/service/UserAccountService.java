package com.algolevel.user.service;

import com.algolevel.common.exception.DomainException;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.user.dto.UpdateProfileRequest;
import com.algolevel.user.dto.UserAuthSnapshot;
import com.algolevel.user.dto.UserSummary;
import com.algolevel.user.entity.RoleEntity;
import com.algolevel.user.entity.UserEntity;
import com.algolevel.user.entity.UserProfileEntity;
import com.algolevel.user.mapper.UserMapper;
import com.algolevel.user.repository.RoleRepository;
import com.algolevel.user.repository.UserProfileRepository;
import com.algolevel.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccountService {

    private static final String DEFAULT_ROLE = "STUDENT";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;
    private final UsernamePolicyService usernamePolicyService;

    public UserAccountService(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            RoleRepository roleRepository,
            UserMapper userMapper,
            UsernamePolicyService usernamePolicyService) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.roleRepository = roleRepository;
        this.userMapper = userMapper;
        this.usernamePolicyService = usernamePolicyService;
    }

    @Transactional(readOnly = true)
    public Optional<UserAuthSnapshot> findAuthSnapshotByEmail(String email) {
        return userRepository
                .findByEmailIgnoreCaseAndDeletedAtIsNull(email.trim())
                .map(userMapper::toAuthSnapshot);
    }

    @Transactional(readOnly = true)
    public Optional<UserAuthSnapshot> findAuthSnapshotById(UUID userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId).map(userMapper::toAuthSnapshot);
    }

    @Transactional(readOnly = true)
    public Optional<UserSummary> findSummaryById(UUID userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId).map(userMapper::toSummary);
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmailIgnoreCase(email.trim());
    }

    @Transactional
    public UserAuthSnapshot createStudentUser(
            String email, String requestedUsername, String passwordHash, boolean emailVerified) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String username =
                (requestedUsername != null && !requestedUsername.isBlank())
                        ? requestedUsername.trim()
                        : generateUniqueDefaultUsername(normalizedEmail);
        if (requestedUsername != null && !requestedUsername.isBlank()) {
            usernamePolicyService.validate(username);
        }

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DomainException(
                    "Username is already taken", HttpStatus.CONFLICT, "USERNAME_TAKEN");
        }

        Instant now = Instant.now();
        UUID userId = UuidV7Generator.next();
        UserEntity user =
                new UserEntity(
                        userId,
                        normalizedEmail,
                        username,
                        passwordHash,
                        emailVerified,
                        true,
                        now,
                        now);

        RoleEntity studentRole =
                roleRepository
                        .findByName(DEFAULT_ROLE)
                        .orElseGet(
                                () ->
                                        roleRepository.save(
                                                new RoleEntity(
                                                        UuidV7Generator.next(),
                                                        DEFAULT_ROLE,
                                                        "Standard learner account",
                                                        now)));
        user.getRoles().add(studentRole);

        UserEntity saved = userRepository.save(user);
        userProfileRepository.save(new UserProfileEntity(userId, username, "python", now));
        return userMapper.toAuthSnapshot(saved);
    }

    @Transactional
    public void updatePasswordHash(UUID userId, String passwordHash) {
        UserEntity user =
                userRepository
                        .findByIdAndDeletedAtIsNull(userId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "User not found",
                                                HttpStatus.NOT_FOUND,
                                                "USER_NOT_FOUND"));
        user.setPasswordHash(passwordHash);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    @Transactional
    public UserSummary updateProfile(UUID userId, UpdateProfileRequest request) {
        UserEntity user =
                userRepository
                        .findByIdAndDeletedAtIsNull(userId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "User not found",
                                                HttpStatus.NOT_FOUND,
                                                "USER_NOT_FOUND"));
        Instant now = Instant.now();
        if (request.username() != null && !request.username().isBlank()) {
            String nextUsername = request.username().trim();
            if (!nextUsername.equalsIgnoreCase(user.getUsername())) {
                usernamePolicyService.validate(nextUsername);
                if (userRepository.existsByUsernameIgnoreCase(nextUsername)) {
                    throw new DomainException(
                            "Username is already taken", HttpStatus.CONFLICT, "USERNAME_TAKEN");
                }
            }
            user.setUsername(nextUsername);
            user.setUpdatedAt(now);
            userRepository.save(user);
        }

        UserProfileEntity profile =
                userProfileRepository
                        .findById(userId)
                        .orElseGet(
                                () ->
                                        new UserProfileEntity(
                                                userId, user.getUsername(), "python", now));
        if (request.displayName() != null) {
            profile.setDisplayName(request.displayName().trim());
        }
        if (request.preferredLanguage() != null && !request.preferredLanguage().isBlank()) {
            profile.setPreferredLanguage(request.preferredLanguage().trim());
        }
        profile.setUpdatedAt(now);
        userProfileRepository.save(profile);

        return userMapper.toSummary(user);
    }

    @Transactional
    public void markEmailVerified(UUID userId) {
        UserEntity user =
                userRepository
                        .findByIdAndDeletedAtIsNull(userId)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "User not found",
                                                HttpStatus.NOT_FOUND,
                                                "USER_NOT_FOUND"));
        if (!user.isEmailVerified()) {
            user.setEmailVerified(true);
            user.setUpdatedAt(Instant.now());
            userRepository.save(user);
        }
    }

    @Transactional
    public void recordFailedLogin(UUID userId, int maxAttempts, Duration lockoutDuration) {
        userRepository
                .findByIdAndDeletedAtIsNull(userId)
                .ifPresent(
                        user -> {
                            int attempts = user.getFailedLoginAttempts() + 1;
                            user.setFailedLoginAttempts(attempts);
                            if (attempts >= maxAttempts) {
                                user.setLockedUntil(Instant.now().plus(lockoutDuration));
                            }
                            user.setUpdatedAt(Instant.now());
                            userRepository.save(user);
                        });
    }

    @Transactional
    public void resetFailedLogins(UUID userId) {
        userRepository
                .findByIdAndDeletedAtIsNull(userId)
                .ifPresent(
                        user -> {
                            if (user.getFailedLoginAttempts() > 0
                                    || user.getLockedUntil() != null) {
                                user.setFailedLoginAttempts(0);
                                user.setLockedUntil(null);
                                user.setUpdatedAt(Instant.now());
                                userRepository.save(user);
                            }
                        });
    }

    private String generateUniqueDefaultUsername(String email) {
        String localPart = email.split("@", 2)[0].replaceAll("[^a-zA-Z0-9_]", "").toLowerCase();
        if (localPart.length() < 3) {
            localPart = "learner";
        }
        if (localPart.length() > 20) {
            localPart = localPart.substring(0, 20);
        }
        for (int i = 0; i < 10; i++) {
            int suffix = 1000 + RANDOM.nextInt(900000);
            String candidate = localPart + "_" + suffix;
            if (!userRepository.existsByUsernameIgnoreCase(candidate)) {
                return candidate;
            }
        }
        return "learner_" + Math.abs(RANDOM.nextInt());
    }
}
