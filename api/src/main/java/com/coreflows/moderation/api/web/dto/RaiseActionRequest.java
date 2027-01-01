package com.coreflows.moderation.api.web.dto;

import com.coreflows.moderation.api.web.EnumParams;
import com.coreflows.moderation.core.domain.model.ActionType;
import com.coreflows.moderation.core.domain.model.TargetType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RaiseActionRequest(
        @NotNull String targetType,
        UUID targetId,
        String targetCode,
        @NotNull String action,
        String reason) {

    /** Không phân biệt hoa thường, giống GET /actions. Sai tên enum → 400. */
    public TargetType targetTypeEnum() {
        return EnumParams.parse(TargetType.class, targetType, "targetType");
    }

    public ActionType actionEnum() {
        return EnumParams.parse(ActionType.class, action, "action");
    }
}
