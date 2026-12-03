package com.algolevel.content.dto;

import java.util.UUID;

public record WorldSummary(UUID id, String slug, String title, String description, int sortOrder) {}
