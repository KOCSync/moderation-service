package com.coreflows.moderation.api.web;

import com.coreflows.moderation.api.security.SecurityConfig;
import com.coreflows.moderation.core.application.port.out.BusinessProfileInternalPort;
import com.coreflows.moderation.core.application.port.out.DisputeReporterCodePort;
import com.coreflows.moderation.core.application.port.out.DisputeRepositoryPort;
import com.coreflows.moderation.core.application.port.out.KocProfileInternalPort;
import com.coreflows.moderation.core.application.port.out.ModerationActionRepositoryPort;
import com.coreflows.moderation.core.application.service.DisputeService;
import com.coreflows.moderation.core.application.service.ModerationService;
import com.coreflows.moderation.core.application.service.TargetResolveService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Nền chung cho test dữ liệu request: slice MVC + SecurityConfig thật + GlobalExceptionHandler thật,
 * use case là service thật (core), chỉ mock các port ra ngoài (DB, service khác).
 */
@WebMvcTest(controllers = {DisputeController.class, ModerationController.class, InternalModerationController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class, ControllerTestBase.UseCases.class})
abstract class ControllerTestBase {

    static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");
    static final String INTERNAL_SECRET = "test-internal-value";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DisputeRepositoryPort disputeRepository;
    @MockitoBean
    ModerationActionRepositoryPort actionRepository;
    @MockitoBean
    DisputeReporterCodePort reporterCodePort;
    @MockitoBean
    KocProfileInternalPort kocInternal;
    @MockitoBean
    BusinessProfileInternalPort businessInternal;

    @TestConfiguration
    static class UseCases {
        private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

        @Bean
        ModerationService moderationService(ModerationActionRepositoryPort repository) {
            return new ModerationService(repository, CLOCK);
        }

        @Bean
        DisputeService disputeService(DisputeRepositoryPort repository) {
            return new DisputeService(repository, CLOCK);
        }

        @Bean
        TargetResolveService targetResolveService(KocProfileInternalPort koc, BusinessProfileInternalPort business) {
            return new TargetResolveService(koc, business);
        }
    }

    /** JWT giả: sub = userId, claim role giống identity-service, authority ROLE_<ROLE> như SecurityConfig. */
    static RequestPostProcessor user(String role, UUID userId) {
        return jwt()
                .jwt(j -> j.subject(userId.toString()).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(Locale.ROOT)));
    }

    static RequestPostProcessor koc(UUID userId) {
        return user("koc", userId);
    }

    static RequestPostProcessor admin() {
        return user("admin", UUID.randomUUID());
    }

    static RequestPostProcessor moderator() {
        return user("moderator", UUID.randomUUID());
    }

    static RequestPostProcessor business() {
        return user("business", UUID.randomUUID());
    }
}
