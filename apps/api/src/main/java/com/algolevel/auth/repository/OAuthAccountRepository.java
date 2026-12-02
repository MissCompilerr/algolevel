package com.algolevel.auth.repository;

import com.algolevel.auth.entity.OAuthAccountEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthAccountRepository extends JpaRepository<OAuthAccountEntity, UUID> {
    Optional<OAuthAccountEntity> findByProviderAndProviderUserId(
            String provider, String providerUserId);
}
