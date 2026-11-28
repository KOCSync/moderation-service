package com.coreflows.moderation.api.web.dto;

import com.coreflows.moderation.core.domain.model.Dispute;

import java.time.Instant;
import java.util.UUID;

public record DisputeResponse(
        UUID id,
        String code,
        UUID campaignId,
        UUID taskId,
        UUID raisedById,
        String raisedByCode,
        UUID moderatorId,
        String category,
        String description,
        String status,
        String decision,
        String resolution,
        Instant createdAt,
        Instant resolvedAt) {

    public static DisputeResponse from(Dispute d) {
        return from(d, null);
    }

    public static DisputeResponse from(Dispute d, String raisedByCode) {
        return new DisputeResponse(
                d.getId(), d.getCode(), d.getCampaignId(), d.getTaskId(),
                d.getRaisedById(), raisedByCode, d.getModeratorId(),
                d.getCategory().name(), d.getDescription(),
                d.getStatus().name(),
                d.getDecision() == null ? null : d.getDecision().name(),
                d.getResolution(),
                d.getCreatedAt(), d.getResolvedAt());
    }
}
