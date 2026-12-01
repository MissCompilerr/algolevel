package com.algolevel.auth.service;

import com.algolevel.auth.config.AuthProperties;
import com.algolevel.auth.dto.AuthTokenResponse;
import com.algolevel.auth.dto.LoginRequest;
import com.algolevel.auth.dto.MessageResponse;
import com.algolevel.auth.dto.RegisterRequest;
import com.algolevel.auth.entity.EmailVerificationTokenEntity;
import com.algolevel.auth.entity.RefreshTokenEntity;
import com.algolevel.auth.repository.EmailVerificationTokenRepository;
import com.algolevel.auth.repository.RefreshTokenRepository;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.user.dto.UserAuthSnapshot;
import com.algolevel.user.service.UserAccountService;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    private static final Duration LOCKOUT_DURATION = Duration.ofMinutes(15);
    private static final String GENERIC_REGISTER_MSG =
            "If this email is not already registered, a verification link has been sent.";
    private static final String GENERIC_RESEND_MSG =
            "If an unverified account exists for this email, a verification link has been sent.";

    private final UserAccountService userAccountService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyService passwordPolicyService;
    private final JwtService jwtService;
    private final AuthEmailService authEmailService;
    private final AuthProperties authProperties;

    public AuthService(
            UserAccountService userAccountService,
            RefreshTokenRepository refreshTokenRepository,
            EmailVerificationTokenRepository emailVerificationTokenRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicyService passwordPolicyService,
            JwtService jwtService,
            AuthEmailService authEmailService,
            AuthProperties authProperties) {
        this.userAccountService = userAccountService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyService = passwordPolicyService;
        this.jwtService = jwtService;
        this.authEmailService = authEmailService;
        this.authProperties = authProperties;
    }

    @Transactional
    public MessageResponse register(RegisterRequest request) {
        passwordPolicyService.validate(request.password(), request.email());

        // Never reveal whether the email is already registered
        if (userAccountService.existsByEmail(request.email())) {
            log.info("Registration requested for already-registered email; returning generic ack");
            return new MessageResponse(GENERIC_REGISTER_MSG);
        }

        String passwordHash = passwordEncoder.encode(request.password());
        UserAuthSnapshot created =
                userAccountService.createStudentUser(
                        request.email(), request.username(), passwordHash, false);

        issueAndSendVerificationToken(created);
        return new MessageResponse(GENERIC_REGISTER_MSG);
    }

    @Transactional
    public LoginResult login(LoginRequest request, String userAgent, String ipAddress) {
        UserAuthSnapshot user =
                userAccountService
                        .findAuthSnapshotByEmail(request.email())
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Invalid email or password",
                                                HttpStatus.UNAUTHORIZED,
                                                "INVALID_CREDENTIALS"));

        Instant now = Instant.now();
        if (user.lockedUntil() != null && user.lockedUntil().isAfter(now)) {
            throw new DomainException(
                    "Account is temporarily locked due to repeated failed login attempts",
                    HttpStatus.TOO_MANY_REQUESTS,
                    "ACCOUNT_LOCKED");
        }

        if (user.passwordHash() == null
                || !passwordEncoder.matches(request.password(), user.passwordHash())) {
            userAccountService.recordFailedLogin(
                    user.id(), MAX_FAILED_LOGIN_ATTEMPTS, LOCKOUT_DURATION);
            throw new DomainException(
                    "Invalid email or password", HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        }

        if (!user.active()) {
            throw new DomainException(
                    "Account is disabled", HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED");
        }

        if (!user.emailVerified()) {
            throw new DomainException(
                    "Please verify your email address before logging in",
                    HttpStatus.FORBIDDEN,
                    "EMAIL_NOT_VERIFIED");
        }

        userAccountService.resetFailedLogins(user.id());
        return issueTokenPair(user, UuidV7Generator.next(), userAgent, ipAddress);
    }

    @Transactional(noRollbackFor = DomainException.class)
    public LoginResult refresh(String rawRefreshToken, String userAgent, String ipAddress) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new DomainException(
                    "Refresh token is required", HttpStatus.UNAUTHORIZED, "MISSING_REFRESH_TOKEN");
        }

        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        RefreshTokenEntity existing =
                refreshTokenRepository
                        .findByTokenHash(tokenHash)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Invalid refresh token",
                                                HttpStatus.UNAUTHORIZED,
                                                "INVALID_REFRESH_TOKEN"));

        Instant now = Instant.now();
        if (existing.getRevokedAt() != null) {
            // Reuse of a rotated/revoked token: revoke the entire token family immediately
            refreshTokenRepository.revokeAllByFamilyId(existing.getFamilyId(), now);
            log.warn(
                    "Refresh token reuse detected for userId={} familyId={}; revoked family",
                    existing.getUserId(),
                    existing.getFamilyId());
            throw new DomainException(
                    "Refresh token reuse detected; session family revoked",
                    HttpStatus.UNAUTHORIZED,
                    "REFRESH_TOKEN_REUSED");
        }

        if (existing.getExpiresAt().isBefore(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new DomainException(
                    "Refresh token has expired", HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_EXPIRED");
        }

        UserAuthSnapshot user =
                userAccountService
                        .findAuthSnapshotById(existing.getUserId())
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "User account not found",
                                                HttpStatus.UNAUTHORIZED,
                                                "INVALID_REFRESH_TOKEN"));

        if (!user.active()) {
            refreshTokenRepository.revokeAllByFamilyId(existing.getFamilyId(), now);
            throw new DomainException(
                    "Account is disabled", HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED");
        }

        LoginResult rotated = issueTokenPair(user, existing.getFamilyId(), userAgent, ipAddress);
        existing.setRevokedAt(now);
        existing.setReplacedByTokenId(rotated.refreshTokenId());
        refreshTokenRepository.save(existing);
        return rotated;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        refreshTokenRepository
                .findByTokenHash(tokenHash)
                .ifPresent(
                        token -> {
                            if (token.getRevokedAt() == null) {
                                token.setRevokedAt(Instant.now());
                                refreshTokenRepository.save(token);
                            }
                        });
    }

    @Transactional
    public void logoutAll(UUID userId) {
        refreshTokenRepository.revokeAllByUserId(userId, Instant.now());
    }

    @Transactional
    public MessageResponse verifyEmail(String rawToken) {
        String tokenHash = TokenHashUtil.sha256Hex(rawToken);
        EmailVerificationTokenEntity token =
                emailVerificationTokenRepository
                        .findByTokenHash(tokenHash)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                "Invalid verification token",
                                                HttpStatus.BAD_REQUEST,
                                                "INVALID_VERIFICATION_TOKEN"));

        Instant now = Instant.now();
        if (token.getUsedAt() != null) {
            throw new DomainException(
                    "Verification token has already been used",
                    HttpStatus.BAD_REQUEST,
                    "VERIFICATION_TOKEN_USED");
        }
        if (token.getExpiresAt().isBefore(now)) {
            throw new DomainException(
                    "Verification token has expired",
                    HttpStatus.BAD_REQUEST,
                    "VERIFICATION_TOKEN_EXPIRED");
        }

        token.setUsedAt(now);
        emailVerificationTokenRepository.save(token);
        userAccountService.markEmailVerified(token.getUserId());
        return new MessageResponse("Email verified successfully.");
    }

    @Transactional
    public MessageResponse resendVerification(String email) {
        userAccountService
                .findAuthSnapshotByEmail(email)
                .ifPresent(
                        user -> {
                            if (user.emailVerified()) {
                                return;
                            }
                            Instant now = Instant.now();
                            long cooldownSeconds =
                                    authProperties
                                            .getEmailVerification()
                                            .getResendCooldownSeconds();
                            emailVerificationTokenRepository
                                    .findTopByUserIdOrderByCreatedAtDesc(user.id())
                                    .ifPresent(
                                            latest -> {
                                                if (latest.getCreatedAt()
                                                        .plusSeconds(cooldownSeconds)
                                                        .isAfter(now)) {
                                                    throw new DomainException(
                                                            "Please wait before requesting another"
                                                                    + " verification email",
                                                            HttpStatus.TOO_MANY_REQUESTS,
                                                            "VERIFICATION_COOLDOWN");
                                                }
                                            });
                            emailVerificationTokenRepository.invalidateUnusedByUserId(
                                    user.id(), now);
                            issueAndSendVerificationToken(user);
                        });
        return new MessageResponse(GENERIC_RESEND_MSG);
    }

    private void issueAndSendVerificationToken(UserAuthSnapshot user) {
        String rawToken = TokenHashUtil.generateOpaqueToken();
        String tokenHash = TokenHashUtil.sha256Hex(rawToken);
        Instant now = Instant.now();
        Instant expiresAt =
                now.plus(authProperties.getEmailVerification().getTtlHours(), ChronoUnit.HOURS);

        emailVerificationTokenRepository.save(
                new EmailVerificationTokenEntity(
                        UuidV7Generator.next(), user.id(), tokenHash, expiresAt, now));
        authEmailService.sendVerificationEmail(user.email(), user.username(), rawToken);
    }

    private LoginResult issueTokenPair(
            UserAuthSnapshot user, UUID familyId, String userAgent, String ipAddress) {
        String accessToken = jwtService.issueAccessToken(user);
        String rawRefreshToken = TokenHashUtil.generateOpaqueToken();
        String refreshHash = TokenHashUtil.sha256Hex(rawRefreshToken);

        Instant now = Instant.now();
        Instant expiresAt =
                now.plus(authProperties.getJwt().getRefreshTokenTtlDays(), ChronoUnit.DAYS);
        UUID refreshId = UuidV7Generator.next();

        refreshTokenRepository.save(
                new RefreshTokenEntity(
                        refreshId,
                        user.id(),
                        familyId,
                        refreshHash,
                        expiresAt,
                        truncate(userAgent, 512),
                        truncate(ipAddress, 64),
                        now));

        AuthTokenResponse response =
                AuthTokenResponse.bearer(
                        accessToken, jwtService.getAccessTokenTtlSeconds(), user.toSummary());
        return new LoginResult(response, rawRefreshToken, refreshId);
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    public record LoginResult(
            AuthTokenResponse response, String rawRefreshToken, UUID refreshTokenId) {}
}
