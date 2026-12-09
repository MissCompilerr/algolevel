package com.algolevel.analytics.repository;

import com.algolevel.analytics.entity.AnalyticsEventEntity;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEventEntity, UUID> {

    boolean existsByEventId(UUID eventId);

    @Modifying
    @Query(
            "UPDATE AnalyticsEventEntity e SET e.userId = :userId "
                    + "WHERE e.anonymousId = :anonymousId AND e.userId IS NULL")
    int attachAnonymousEventsToUser(
            @Param("anonymousId") UUID anonymousId, @Param("userId") UUID userId);

    @Modifying
    @Query("DELETE FROM AnalyticsEventEntity e WHERE e.occurredAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
