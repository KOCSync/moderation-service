package com.coreflows.moderation.core.application.port.in;

import com.coreflows.moderation.core.domain.model.TargetType;

import java.util.UUID;

public interface ResolveTargetUseCase {

    ResolvedTarget resolve(String code);

    record ResolvedTarget(TargetType targetType, UUID targetId, String displayName) {
    }
}