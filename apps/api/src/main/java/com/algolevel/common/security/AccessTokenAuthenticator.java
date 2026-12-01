package com.algolevel.common.security;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface AccessTokenAuthenticator {

    Optional<AuthenticatedUser> authenticateBearer(String token);

    record AuthenticatedUser(UUID userId, Set<String> roles) {}
}
