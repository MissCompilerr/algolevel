package com.algolevel.analytics.dto;

import java.util.UUID;

public record GuestSessionResponse(UUID anonymousId, boolean created) {}
