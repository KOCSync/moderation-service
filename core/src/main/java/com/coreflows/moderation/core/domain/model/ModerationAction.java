package com.coreflows.moderation.core.domain.model;

import com.coreflows.moderation.core.domain.exception.BadRequestException;

import java.time.Instant;
import java.util.UUID;

public final class ModerationAction {

    private final UUID id;
    private final TargetType targetType;
    private final UUID targetId;
    /** Khớp cột moderation_actions.target_code VARCHAR(20). */
    public static final int MAX_TARGET_CODE_LENGTH = 20;

    private final String targetCode;
    private final ActionType action;
    private final String reason;
    private final UUID moderatorId;
    private final Instant createdAt;

    private ModerationAction(UUID id, TargetType targetType, UUID targetId, String targetCode, ActionType action,
                             String reason, UUID moderatorId, Instant createdAt) {
        this.id = id;
        this.targetType = targetType;
        this.targetId = targetId;
        this.targetCode = targetCode;
        this.action = action;
        this.reason = reason;
        this.moderatorId = moderatorId;
        this.createdAt = createdAt;
    }

    public static ModerationAction raise(TargetType targetType, UUID targetId, String targetCode, ActionType action,
                                          String reason, UUID moderatorId, Instant now) {
        if (targetType == null || targetId == null || action == null || moderatorId == null) {
            throw new BadRequestException("targetType, targetId, action, moderatorId không được để trống");
        }
        String cleanCode = targetCode == null ? null : targetCode.trim().toUpperCase();
        if (cleanCode == null || cleanCode.isBlank()) {
            throw new BadRequestException("targetCode bắt buộc khi tạo moderation action");
        }
        if (cleanCode.length() > MAX_TARGET_CODE_LENGTH) {
            throw new BadRequestException("targetCode tối đa " + MAX_TARGET_CODE_LENGTH + " ký tự");
        }
        String cleanReason = reason == null ? null : reason.trim();
        if (cleanReason == null || cleanReason.isBlank()) {
            throw new BadRequestException("reason bắt buộc khi tạo moderation action");
        }
        Instant nowRef = now == null ? Instant.now() : now;
        return new ModerationAction(UUID.randomUUID(), targetType, targetId, cleanCode, action, cleanReason,
                moderatorId, nowRef);
    }

    public static ModerationAction restore(UUID id, TargetType targetType, UUID targetId, String targetCode,
                                            ActionType action, String reason, UUID moderatorId, Instant createdAt) {
        return new ModerationAction(id, targetType, targetId, targetCode, action, reason, moderatorId, createdAt);
    }

    public UUID getId() { return id; }
    public TargetType getTargetType() { return targetType; }
    public UUID getTargetId() { return targetId; }
    public String getTargetCode() { return targetCode; }
    public ActionType getAction() { return action; }
    public String getReason() { return reason; }
    public UUID getModeratorId() { return moderatorId; }
    public Instant getCreatedAt() { return createdAt; }
}