package com.coreflows.moderation.core.application.service;

import com.coreflows.moderation.core.application.port.in.ResolveTargetUseCase;
import com.coreflows.moderation.core.application.port.out.BusinessProfileInternalPort;
import com.coreflows.moderation.core.application.port.out.KocProfileInternalPort;
import com.coreflows.moderation.core.domain.exception.BadRequestException;
import com.coreflows.moderation.core.domain.exception.TargetNotFoundException;
import com.coreflows.moderation.core.domain.model.TargetType;

public class TargetResolveService implements ResolveTargetUseCase {

    private final KocProfileInternalPort kocInternal;
    private final BusinessProfileInternalPort businessInternal;

    public TargetResolveService(KocProfileInternalPort kocInternal,
                                BusinessProfileInternalPort businessInternal) {
        this.kocInternal = kocInternal;
        this.businessInternal = businessInternal;
    }

    @Override
    public ResolvedTarget resolve(String code) {
        if (code == null || code.isBlank()) {
            throw new BadRequestException("code là bắt buộc");
        }
        String upper = code.trim().toUpperCase(java.util.Locale.ROOT);

        if (upper.startsWith("KOC")) {
            return kocInternal.findByCode(upper)
                    .map(r -> new ResolvedTarget(TargetType.KOC, java.util.UUID.fromString(r.id()), r.fullName()))
                    .orElseThrow(() -> new TargetNotFoundException("Không tìm thấy KOC với mã " + upper));
        }
        if (upper.startsWith("BSN")) {
            return businessInternal.findByCode(upper)
                    .map(r -> new ResolvedTarget(TargetType.BUSINESS, java.util.UUID.fromString(r.id()), r.companyName()))
                    .orElseThrow(() -> new TargetNotFoundException("Không tìm thấy Business với mã " + upper));
        }
        throw new BadRequestException("Mã không hợp lệ: " + upper + " — phải bắt đầu bằng KOC hoặc BSN");
    }
}