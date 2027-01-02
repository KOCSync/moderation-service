package com.coreflows.moderation.api.web;

import com.coreflows.moderation.api.security.TokenRoles;
import com.coreflows.moderation.api.web.dto.CloseDisputeRequest;
import com.coreflows.moderation.api.web.dto.DisputeResponse;
import com.coreflows.moderation.api.web.dto.PageResponse;
import com.coreflows.moderation.api.web.dto.RaiseDisputeRequest;
import com.coreflows.moderation.core.application.port.in.Actor;
import com.coreflows.moderation.core.application.port.in.GetDisputeQuery;
import com.coreflows.moderation.core.application.port.in.ManageDisputeUseCase;
import com.coreflows.moderation.core.application.port.in.PageQuery;
import com.coreflows.moderation.core.application.port.out.DisputeReporterCodePort;
import com.coreflows.moderation.core.domain.model.Dispute;
import com.coreflows.moderation.core.domain.model.DisputeStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class DisputeController {

    private final ManageDisputeUseCase manageDisputeUseCase;
    private final GetDisputeQuery getDisputeQuery;
    private final DisputeReporterCodePort reporterCode;

    public DisputeController(ManageDisputeUseCase manageDisputeUseCase,
                             GetDisputeQuery getDisputeQuery,
                             DisputeReporterCodePort reporterCode) {
        this.manageDisputeUseCase = manageDisputeUseCase;
        this.getDisputeQuery = getDisputeQuery;
        this.reporterCode = reporterCode;
    }

    @PostMapping("/disputes")
    @ResponseStatus(HttpStatus.CREATED)
    public DisputeResponse raiseDispute(@Valid @RequestBody RaiseDisputeRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        var actor = new Actor(TokenRoles.userId(jwt), "koc");
        return DisputeResponse.from(manageDisputeUseCase.raiseDispute(actor,
                new ManageDisputeUseCase.RaiseDisputeCommand(
                        request.campaignId(), request.taskId(), request.category(), request.description())));
    }

    @GetMapping("/disputes/mine")
    public PageResponse<DisputeResponse> listMine(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var userId = TokenRoles.userId(jwt);
        return PageResponse.from(
                getDisputeQuery.listMine(userId, new PageQuery(page, size))
                        .map(DisputeResponse::from));
    }

    @GetMapping("/disputes")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public PageResponse<DisputeResponse> listQueue(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        // Không truyền hoặc ?status= rỗng → mặc định hàng chờ OPEN; ALL → mọi trạng thái.
        DisputeStatus ds = status == null || status.isBlank() ? DisputeStatus.OPEN
                : "ALL".equalsIgnoreCase(status) ? null : EnumParams.parse(DisputeStatus.class, status, "status");
        return PageResponse.from(
                getDisputeQuery.listQueue(ds, new PageQuery(page, size))
                        .map(DisputeResponse::from));
    }

    @GetMapping("/disputes/{id}")
    public DisputeResponse getDispute(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return detail(getDisputeQuery.getById(id, reader(jwt)));
    }

    @GetMapping("/disputes/by-code/{code}")
    public DisputeResponse getDisputeByCode(@PathVariable String code, @AuthenticationPrincipal Jwt jwt) {
        return detail(getDisputeQuery.getByCode(code, reader(jwt)));
    }

    private DisputeResponse detail(Dispute dispute) {
        return DisputeResponse.from(dispute, reporterCode.findCodeByUserId(dispute.getRaisedById()).orElse(null));
    }

    private Actor reader(Jwt jwt) {
        return new Actor(TokenRoles.userId(jwt), TokenRoles.canModerate(jwt) ? "moderator" : "reporter");
    }

    @PostMapping("/disputes/{id}/take")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public DisputeResponse takeCase(@PathVariable UUID id,
                                    @AuthenticationPrincipal Jwt jwt) {
        var actor = new Actor(TokenRoles.userId(jwt), TokenRoles.isAdmin(jwt) ? "admin" : "moderator");
        return DisputeResponse.from(manageDisputeUseCase.takeCase(id, actor));
    }

    @PostMapping("/disputes/{id}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public DisputeResponse closeDispute(@PathVariable UUID id,
                                        @Valid @RequestBody CloseDisputeRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        var actor = new Actor(TokenRoles.userId(jwt), TokenRoles.isAdmin(jwt) ? "admin" : "moderator");
        return DisputeResponse.from(manageDisputeUseCase.closeDispute(id, actor,
                new ManageDisputeUseCase.CloseDisputeCommand(request.decision(), request.resolution())));
    }
}
