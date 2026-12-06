package com.algolevel.content.service;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"local", "staging", "prod"})
public class ContentSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ContentSeeder.class);

    private final ContentSyncService contentSyncService;

    public ContentSeeder(ContentSyncService contentSyncService) {
        this.contentSyncService = contentSyncService;
    }

    @Override
    public void run(ApplicationArguments args) {
        Path dir = contentSyncService.resolveContentDirectory();
        if (dir == null) {
            log.warn("Local ContentSeeder skipped: content/algorithms directory not found.");
            return;
        }
        contentSyncService.syncFromDirectory(dir, "local-startup");
    }
}
