package com.coreflows.moderation.api.web;

import com.coreflows.moderation.core.application.port.out.BusinessProfileInternalPort;
import com.coreflows.moderation.core.application.port.out.KocProfileInternalPort;
import com.coreflows.moderation.core.domain.model.ActionType;
import com.coreflows.moderation.core.domain.model.ModerationAction;
import com.coreflows.moderation.core.domain.model.TargetType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm dữ liệu request đầu vào cho InternalModerationController (/api/v1/internal/...). */
class InternalModerationControllerRequestTest extends ControllerTestBase {

    private static final String HEADER = "X-Internal-Secret";
    private static final UUID TARGET_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    // ====================================================================================
    @Nested
    class ResolveTarget {

        @ParameterizedTest(name = "code={0}")
        @ValueSource(strings = {"KOC000123", "koc000123", "  KOC000123  "})
        void happy_resolveKoc(String code) throws Exception {
            when(kocInternal.findByCode("KOC000123"))
                    .thenReturn(Optional.of(new KocProfileInternalPort.Resolved(TARGET_ID.toString(), "Nguyễn A")));

            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", code).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetType").value("KOC"))
                    .andExpect(jsonPath("$.targetId").value(TARGET_ID.toString()))
                    .andExpect(jsonPath("$.displayName").value("Nguyễn A"));
        }

        @Test
        void happy_resolveBusiness() throws Exception {
            when(businessInternal.findByCode("BSN000001"))
                    .thenReturn(Optional.of(new BusinessProfileInternalPort.Resolved(TARGET_ID.toString(), "Cty B")));

            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", "bsn000001").header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.targetType").value("BUSINESS"))
                    .andExpect(jsonPath("$.displayName").value("Cty B"));
        }

        @Test
        void happy_khongCanJwt() throws Exception {
            // /api/v1/internal/** là permitAll, chỉ dựa vào X-Internal-Secret
            when(kocInternal.findByCode("KOC1"))
                    .thenReturn(Optional.of(new KocProfileInternalPort.Resolved(TARGET_ID.toString(), "A")));
            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", "KOC1").header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isOk());
        }

        // ---------- Secret ----------
        @ParameterizedTest(name = "secret=''{0}''")
        @ValueSource(strings = {"sai", "", " ", "TEST-INTERNAL-VALUE", "test-internal-value ", "test-internal-valu"})
        void auth_secretSai_403(String secret) throws Exception {
            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", "KOC1").header(HEADER, secret))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value("Invalid internal secret"));
            verifyNoInteractions(kocInternal, businessInternal);
        }

        @Test
        void auth_thieuSecret_403() throws Exception {
            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", "KOC1"))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(kocInternal, businessInternal);
        }

        @Test
        void auth_jwtKhongThayDuocSecret_403() throws Exception {
            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", "KOC1").with(admin()))
                    .andExpect(status().isForbidden());
        }

        // ---------- Thiếu / sai dữ liệu ----------
        @Test
        void thieu_code_400() throws Exception {
            mvc.perform(get("/api/v1/internal/targets/resolve").header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "code=''{0}''")
        @ValueSource(strings = {"", "   "})
        void thieu_codeRong_400(String code) throws Exception {
            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", code).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "code={0}")
        @ValueSource(strings = {"XYZ123", "123", "DSP0001", "K0C1"})
        void saiFormat_tienToKhongHopLe_400(String code) throws Exception {
            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", code).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "code={0}")
        @ValueSource(strings = {"KOC999999", "BSN999999"})
        void nghiepVu_khongTonTai_404(String code) throws Exception {
            when(kocInternal.findByCode(any())).thenReturn(Optional.empty());
            when(businessInternal.findByCode(any())).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/internal/targets/resolve").param("code", code).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isNotFound());
        }
    }

    // ====================================================================================
    @Nested
    class LatestAction {

        private static ModerationAction ban() {
            return ModerationAction.restore(UUID.randomUUID(), TargetType.KOC, TARGET_ID, "KOC1", ActionType.BAN,
                    "Gian lận", UUID.randomUUID(), NOW);
        }

        @ParameterizedTest(name = "type={0}")
        @CsvSource({"koc, KOC", "KOC, KOC", "business, BUSINESS", "Business, BUSINESS"})
        void happy_coAction(String type, TargetType expected) throws Exception {
            when(actionRepository.findLatestByTarget(expected, TARGET_ID)).thenReturn(Optional.of(ban()));

            mvc.perform(get("/api/v1/internal/targets/{type}/{id}/latest-action", type, TARGET_ID)
                            .header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.action").value("BAN"))
                    .andExpect(jsonPath("$.targetId").value(TARGET_ID.toString()))
                    .andExpect(jsonPath("$.reason").value("Gian lận"));
            verify(actionRepository).findLatestByTarget(expected, TARGET_ID);
        }

        @Test
        void happy_chuaCoAction_200BodyToanNull() throws Exception {
            when(actionRepository.findLatestByTarget(TargetType.KOC, TARGET_ID)).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/internal/targets/koc/{id}/latest-action", TARGET_ID).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.action").value(nullValue()))
                    .andExpect(jsonPath("$.targetId").value(nullValue()));
        }

        @ParameterizedTest(name = "secret=''{0}''")
        @ValueSource(strings = {"sai", ""})
        void auth_secretSai_403(String secret) throws Exception {
            mvc.perform(get("/api/v1/internal/targets/koc/{id}/latest-action", TARGET_ID).header(HEADER, secret))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(actionRepository);
        }

        @Test
        void auth_thieuSecret_403() throws Exception {
            mvc.perform(get("/api/v1/internal/targets/koc/{id}/latest-action", TARGET_ID))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(actionRepository);
        }

        @Test
        void auth_secretSai_kiemTruocTypeSai() throws Exception {
            // secret được kiểm trước khi parse type → type sai mà secret sai vẫn là 403
            mvc.perform(get("/api/v1/internal/targets/alien/{id}/latest-action", TARGET_ID).header(HEADER, "sai"))
                    .andExpect(status().isForbidden());
        }

        @ParameterizedTest(name = "type={0}")
        @ValueSource(strings = {"alien", "kocs", "1", " "})
        void saiFormat_typeKhongHopLe_400(String type) throws Exception {
            mvc.perform(get("/api/v1/internal/targets/{type}/{id}/latest-action", type, TARGET_ID)
                            .header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "id={0}")
        @ValueSource(strings = {"abc", "123", "aaaaaaaa-aaaa-aaaa-aaaa"})
        void saiFormat_idKhongPhaiUuid_400(String id) throws Exception {
            mvc.perform(get("/api/v1/internal/targets/koc/{id}/latest-action", id).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
        }
    }

    // ====================================================================================
    @Nested
    class ActiveDispute {

        private static final String URL = "/api/v1/internal/disputes/active";

        @ParameterizedTest(name = "active={0}")
        @ValueSource(booleans = {true, false})
        void happy_traTrangThaiKhieuNai(boolean active) throws Exception {
            when(disputeRepository.existsActiveByCampaignId(TARGET_ID)).thenReturn(active);

            mvc.perform(get(URL).param("campaignId", TARGET_ID.toString()).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.campaignId").value(TARGET_ID.toString()))
                    .andExpect(jsonPath("$.active").value(active));
            verify(disputeRepository).existsActiveByCampaignId(TARGET_ID);
        }

        @ParameterizedTest(name = "secret=''{0}''")
        @ValueSource(strings = {"sai", ""})
        void auth_secretSai_403(String secret) throws Exception {
            mvc.perform(get(URL).param("campaignId", TARGET_ID.toString()).header(HEADER, secret))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(disputeRepository);
        }

        @Test
        void auth_thieuSecret_403() throws Exception {
            mvc.perform(get(URL).param("campaignId", TARGET_ID.toString()))
                    .andExpect(status().isForbidden());
            verifyNoInteractions(disputeRepository);
        }

        @Test
        void saiFormat_thieuCampaignId_400() throws Exception {
            mvc.perform(get(URL).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(disputeRepository);
        }

        @ParameterizedTest(name = "campaignId={0}")
        @ValueSource(strings = {"abc", "123", "aaaaaaaa-aaaa-aaaa-aaaa"})
        void saiFormat_campaignIdKhongPhaiUuid_400(String id) throws Exception {
            mvc.perform(get(URL).param("campaignId", id).header(HEADER, INTERNAL_SECRET))
                    .andExpect(status().isBadRequest());
            verifyNoInteractions(disputeRepository);
        }
    }

    @Test
    void chung_loiTraVeProblemDetailKhongLoSecret() throws Exception {
        mvc.perform(get("/api/v1/internal/targets/resolve").param("code", "KOC1").header(HEADER, "sai"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(containsString("Invalid")))
                .andExpect(jsonPath("$.status").value(403));
    }
}
