package com.algolevel.auth.service;

import com.algolevel.auth.config.AuthProperties;
import com.algolevel.auth.dto.GoogleOAuthRequest;
import com.algolevel.auth.entity.OAuthAccountEntity;
import com.algolevel.auth.repository.OAuthAccountRepository;
import com.algolevel.common.exception.DomainException;
import com.algolevel.common.util.UuidV7Generator;
import com.algolevel.user.dto.UserAuthSnapshot;
import com.algolevel.user.service.UserAccountService;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class GoogleOAuthService {

    private static final String PROVIDER_GOOGLE = "google";

    private final AuthProperties authProperties;
    private final OAuthAccountRepository oauthAccountRepository;
    private final UserAccountService userAccountService;
    private final RestClient restClient;

    public GoogleOAuthService(
            AuthProperties authProperties,
            OAuthAccountRepository oauthAccountRepository,
            UserAccountService userAccountService,
            RestClient.Builder restClientBuilder) {
        this.authProperties = authProperties;
        this.oauthAccountRepository = oauthAccountRepository;
        this.userAccountService = userAccountService;
        this.restClient = restClientBuilder.build();
    }

    public String buildAuthorizationUrl(String state) {
        AuthProperties.OAuthGoogle google = authProperties.getGoogle();
        if (google.getClientId() == null || google.getClientId().isBlank()) {
            throw new DomainException(
                    "Google OAuth2 is not configured",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OAUTH_NOT_CONFIGURED");
        }
        String encodedRedirect = URLEncoder.encode(google.getRedirectUri(), StandardCharsets.UTF_8);
        String encodedState = URLEncoder.encode(state != null ? state : "", StandardCharsets.UTF_8);
        return "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id="
                + URLEncoder.encode(google.getClientId(), StandardCharsets.UTF_8)
                + "&redirect_uri="
                + encodedRedirect
                + "&response_type=code"
                + "&scope=openid%20email%20profile"
                + "&state="
                + encodedState
                + "&access_type=offline&prompt=select_account";
    }

    @Transactional
    public UserAuthSnapshot authenticate(GoogleOAuthRequest request) {
        String idToken = request.idToken();
        if ((idToken == null || idToken.isBlank())
                && request.code() != null
                && !request.code().isBlank()) {
            idToken = exchangeCodeForIdToken(request.code(), request.redirectUri());
        }
        if (idToken == null || idToken.isBlank()) {
            throw new DomainException(
                    "Google ID token or authorization code is required",
                    HttpStatus.BAD_REQUEST,
                    "OAUTH_INVALID_REQUEST");
        }

        GoogleTokenInfo info = verifyIdToken(idToken);
        if (!Boolean.parseBoolean(info.emailVerified()) || info.email() == null) {
            throw new DomainException(
                    "Google account email must be verified",
                    HttpStatus.UNAUTHORIZED,
                    "OAUTH_EMAIL_NOT_VERIFIED");
        }

        Optional<OAuthAccountEntity> linked =
                oauthAccountRepository.findByProviderAndProviderUserId(PROVIDER_GOOGLE, info.sub());
        if (linked.isPresent()) {
            return userAccountService
                    .findAuthSnapshotById(linked.get().getUserId())
                    .orElseThrow(
                            () ->
                                    new DomainException(
                                            "Linked account not found",
                                            HttpStatus.UNAUTHORIZED,
                                            "OAUTH_ACCOUNT_MISSING"));
        }

        // Link by verified email or create a new student account
        UserAuthSnapshot user =
                userAccountService
                        .findAuthSnapshotByEmail(info.email())
                        .orElseGet(
                                () ->
                                        userAccountService.createStudentUser(
                                                info.email(), null, null, true));

        if (!user.emailVerified()) {
            userAccountService.markEmailVerified(user.id());
        }

        Instant now = Instant.now();
        oauthAccountRepository.save(
                new OAuthAccountEntity(
                        UuidV7Generator.next(),
                        user.id(),
                        PROVIDER_GOOGLE,
                        info.sub(),
                        info.email(),
                        now,
                        now));
        return user;
    }

    private String exchangeCodeForIdToken(String code, String redirectUriOverride) {
        AuthProperties.OAuthGoogle google = authProperties.getGoogle();
        if (google.getClientId().isBlank() || google.getClientSecret().isBlank()) {
            throw new DomainException(
                    "Google OAuth2 client credentials are not configured",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OAUTH_NOT_CONFIGURED");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", google.getClientId());
        form.add("client_secret", google.getClientSecret());
        form.add(
                "redirect_uri",
                redirectUriOverride != null && !redirectUriOverride.isBlank()
                        ? redirectUriOverride
                        : google.getRedirectUri());
        form.add("grant_type", "authorization_code");

        GoogleTokenResponse tokenResp =
                restClient
                        .post()
                        .uri(google.getTokenExchangeUrl())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form)
                        .retrieve()
                        .body(GoogleTokenResponse.class);

        if (tokenResp == null || tokenResp.idToken() == null) {
            throw new DomainException(
                    "Failed to exchange Google authorization code",
                    HttpStatus.UNAUTHORIZED,
                    "OAUTH_EXCHANGE_FAILED");
        }
        return tokenResp.idToken();
    }

    private GoogleTokenInfo verifyIdToken(String idToken) {
        AuthProperties.OAuthGoogle google = authProperties.getGoogle();
        try {
            GoogleTokenInfo info =
                    restClient
                            .get()
                            .uri(google.getTokenInfoUrl() + "?id_token={token}", idToken)
                            .retrieve()
                            .body(GoogleTokenInfo.class);

            if (info == null || info.sub() == null) {
                throw new DomainException(
                        "Invalid Google ID token", HttpStatus.UNAUTHORIZED, "OAUTH_INVALID_TOKEN");
            }
            if (!google.getClientId().isBlank() && !google.getClientId().equals(info.aud())) {
                throw new DomainException(
                        "Google token audience mismatch",
                        HttpStatus.UNAUTHORIZED,
                        "OAUTH_AUDIENCE_MISMATCH");
            }
            return info;
        } catch (DomainException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new DomainException(
                    "Failed to verify Google ID token",
                    HttpStatus.UNAUTHORIZED,
                    "OAUTH_INVALID_TOKEN");
        }
    }

    private record GoogleTokenResponse(@JsonProperty("id_token") String idToken) {}

    private record GoogleTokenInfo(
            String sub,
            String email,
            @JsonProperty("email_verified") String emailVerified,
            String aud) {}
}
