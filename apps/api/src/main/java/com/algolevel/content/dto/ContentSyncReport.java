package com.algolevel.content.dto;

import java.util.List;

public record ContentSyncReport(
        int filesScanned, int createdVersions, int unchangedFiles, List<String> syncedSlugs) {}
