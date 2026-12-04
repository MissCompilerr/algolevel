package com.algolevel.common.event;

import java.util.UUID;

public record GuestMergedEvent(UUID anonymousId, UUID userId) {}
