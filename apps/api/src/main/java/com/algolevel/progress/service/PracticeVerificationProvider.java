package com.algolevel.progress.service;

import com.algolevel.common.security.ProgressActor;
import java.util.UUID;

public interface PracticeVerificationProvider {

    boolean hasServerVerifiedSolve(UUID algorithmId, ProgressActor actor);
}
