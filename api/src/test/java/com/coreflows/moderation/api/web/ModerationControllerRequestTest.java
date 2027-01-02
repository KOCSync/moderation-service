package com.coreflows.moderation.api.web;

import com.coreflows.moderation.core.domain.model.ActionType;
import com.coreflows.moderation.core.domain.model.ModerationAction;
import com.coreflows.moderation.core.domain.model.TargetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm dữ liệu request đầu vào cho ModerationController (/api/v1/actions...). */
class ModerationControllerRequestTest extends ControllerTestBase {

    private static final UUID TARGET_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");
    private static final UUID MOD_ID = UUID.fromString("88888888-8888-8888-8888-888888888888");

    private static String body(String targetType, String targetId, String targetCode, String action, String reason) {
        StringBuilder sb = new StringBuilder("{");
        if (targetType != null) sb.append("\"targetType\":").append(targetType).append(',');
        if (targetId != null) sb.append("\"targetId\":").append(targetId).append(',');
        if (targetCode != null) sb.append("\"targetCode\":").append(targetCode).append(',');
        if (action != null) sb.append("\"action\":").append(action).append(',');
        if (reason != null) sb.append("\"reason\":").append(reason).append(',');
        if (sb.length() > 1) sb.setLength(sb.length() - 1);
        return sb.append('}').toString();
    }

    private static String q(Object v) {
        return "\"" + v + "\"";
    }

    private static ModerationAction sample(UUID id) {
        return ModerationAction.restore(id, TargetType.KOC, TARGET_ID, "KOC000123", ActionType.WARNING,
                "Spam", MOD_ID, NOW);
    }

    // ====================================================================================
    @Nested
    class RaiseAction {

        @BeforeEach
        void saveEchoes() {
            when(actionRepository.save(any(ModerationAction.class))).thenAnswer(inv -> inv.getArgument(0));
        }

        private ResultActions raise(String json) throws Exception {
            return mvc.perform(post("/api/v1/actions").with(user("moderator", MOD_ID))
                    .contentType(MediaType.APPLICATION_JSON).content(json));
        }

        private String valid() {
            return body(q("KOC"), q(TARGET_ID), q("koc000123"), q("WARNING"), q("  Spam link  "));
        }

        @Test
        void happy_201_chuanHoaCodeVaReason() throws Exception {
            raise(valid())
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.targetType").value("KOC"))
                    .andExpect(jsonPath("$.targetId").value(TARGET_ID.toString()))
                    .andExpect(jsonPath("$.targetCode").value("KOC000123"))
                    .andExpect(jsonPath("$.action").value("WARNING"))
                    .andExpect(jsonPath("$.reason").value("Spam link"))
                    .andExpect(jsonPath("$.moderatorId").value(MOD_ID.toString()))
                    .andExpect(jsonPath("$.createdAt").value("2027-01-01T00:00:00Z"));
        }

        @ParameterizedTest(name = "{0} / {1}")
        @CsvSource({"KOC, WARNING", "KOC, SUSPENSION", "BUSINESS, BAN", "BUSINESS, WARNING"})
        void happy_moiCapTargetTypeAction(String targetType, String action) throws Exception {
            raise(body(q(targetType), q(TARGET_ID), q("BSN0001"), q(action), q("lý do")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.targetType").value(targetType))
                    .andExpect(jsonPath("$.action").value(action));
        }

        @Test
        void happy_adminCungTaoDuoc() throws Exception {
            mvc.perform(post("/api/v1/actions").with(admin()).contentType(MediaType.APPLICATION_JSON).content(valid()))
                    .andExpect(status().isCreated());
        }

        // ---------- Thiếu dữ liệu ----------
        @Test
        void thieu_bodyRong_400() throws Exception {
            raise("{}").andExpect(status().isBadRequest());
        }

        @Test
        void thieu_khongCoBody_400() throws Exception {
            mvc.perform(post("/api/v1/actions").with(moderator()).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "thiếu {0}")
        @ValueSource(strings = {"targetType", "action"})
        void thieu_enumBatBuoc_400(String field) throws Exception {
            String json = "targetType".equals(field)
                    ? body(null, q(TARGET_ID), q("KOC1"), q("BAN"), q("r"))
                    : body(q("KOC"), q(TARGET_ID), q("KOC1"), null, q("r"));
            raise(json).andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "targetId thiếu | ",
                "targetId null | null"
        })
        void thieu_targetId_400(String name, String targetId) throws Exception {
            raise(body(q("KOC"), targetId, q("KOC1"), q("BAN"), q("r")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("targetId")));
            verify(actionRepository, never()).save(any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"<absent>", "null", "\"\"", "\"   \""})
        void thieu_targetCode_400(String targetCode) throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), "<absent>".equals(targetCode) ? null : targetCode, q("BAN"), q("r")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("targetCode")));
        }

        @ParameterizedTest
        @ValueSource(strings = {"<absent>", "null", "\"\"", "\"   \"", "\"\\n\\t\""})
        void thieu_reason_400(String reason) throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), q("KOC1"), q("BAN"), "<absent>".equals(reason) ? null : reason))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("reason")));
        }

        @ParameterizedTest
        @ValueSource(strings = {"\"\"", "\" \""})
        void thieu_enumChuoiRong_400(String value) throws Exception {
            raise(body(value, q(TARGET_ID), q("KOC1"), q("BAN"), q("r"))).andExpect(status().isBadRequest());
        }

        // ---------- Sai format ----------
        @ParameterizedTest
        @ValueSource(strings = {"{", "{\"targetType\":\"KOC\",}", "plain text", "[]"})
        void saiFormat_jsonHong_400(String json) throws Exception {
            raise(json).andExpect(status().isBadRequest());
        }

        @ParameterizedTest
        @ValueSource(strings = {"\"abc\"", "123", "true", "\"77777777-7777-7777-7777\""})
        void saiFormat_targetIdKhongPhaiUuid_400(String targetId) throws Exception {
            raise(body(q("KOC"), targetId, q("KOC1"), q("BAN"), q("r"))).andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "targetType={0}")
        @ValueSource(strings = {"\"ALIEN\"", "\"KOCS\"", "\"KOC \"", "\" KOC\"", "\"1\""})
        void saiFormat_targetTypeKhongHopLe_400(String targetType) throws Exception {
            raise(body(targetType, q(TARGET_ID), q("KOC1"), q("BAN"), q("r")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("targetType")));
            verify(actionRepository, never()).save(any());
        }

        @ParameterizedTest(name = "action={0}")
        @ValueSource(strings = {"\"KICK\"", "\"BAN \"", "\"0\""})
        void saiFormat_actionKhongHopLe_400(String action) throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), q("KOC1"), action, q("r")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("action")));
            verify(actionRepository, never()).save(any());
        }

        @ParameterizedTest(name = "targetType={0}, action={1}")
        @CsvSource({"koc, warning, KOC, WARNING", "Business, Ban, BUSINESS, BAN", "kOc, suspension, KOC, SUSPENSION"})
        void happy_enumKhongPhanBietHoaThuong_giongGet(String tt, String ac, String expTt, String expAc)
                throws Exception {
            raise(body(q(tt), q(TARGET_ID), q("KOC1"), q(ac), q("r")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.targetType").value(expTt))
                    .andExpect(jsonPath("$.action").value(expAc));
        }

        @ParameterizedTest(name = "field={0}, value={1}")
        @CsvSource({"targetType, 1", "targetType, true", "targetCode, 123", "targetCode, 1.5",
                "action, 0", "action, false", "reason, 123", "reason, true"})
        void saiFormat_soHoacBooleanVaoFieldChuoi_400(String field, String value) throws Exception {
            String json = switch (field) {
                case "targetType" -> body(value, q(TARGET_ID), q("KOC1"), q("BAN"), q("r"));
                case "targetCode" -> body(q("KOC"), q(TARGET_ID), value, q("BAN"), q("r"));
                case "action" -> body(q("KOC"), q(TARGET_ID), q("KOC1"), value, q("r"));
                default -> body(q("KOC"), q(TARGET_ID), q("KOC1"), q("BAN"), value);
            };
            raise(json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("JSON")));
            verify(actionRepository, never()).save(any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"{}", "[\"KOC\"]"})
        void saiFormat_targetTypeKhongPhaiChuoi_400(String targetType) throws Exception {
            raise(body(targetType, q(TARGET_ID), q("KOC1"), q("BAN"), q("r"))).andExpect(status().isBadRequest());
        }

        @Test
        void saiFormat_khongContentType_415() throws Exception {
            mvc.perform(post("/api/v1/actions").with(moderator()).content(valid()))
                    .andExpect(status().isUnsupportedMediaType());
        }

        // ---------- Biên ----------
        @Test
        void bien_targetCode20KyTu_nhan() throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), q("K".repeat(20)), q("BAN"), q("r")))
                    .andExpect(status().isCreated());
        }

        @Test
        void bien_targetCode21KyTu_400() throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), q("K".repeat(21)), q("BAN"), q("r")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("targetCode")));
            verify(actionRepository, never()).save(any());
        }

        @Test
        void bien_targetCode20KyTuCoKhoangTrangHaiDau_nhanSauKhiTrim() throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), q("  " + "K".repeat(20) + "  "), q("BAN"), q("r")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.targetCode").value("K".repeat(20)));
        }

        @Test
        void bien_reasonRatDai_nhan() throws Exception {
            raise(body(q("KOC"), q(TARGET_ID), q("KOC1"), q("BAN"), q("r".repeat(20_000))))
                    .andExpect(status().isCreated());
        }

        // ---------- Xác thực / quyền ----------
        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(post("/api/v1/actions").contentType(MediaType.APPLICATION_JSON).content(valid()))
                    .andExpect(status().isUnauthorized());
            verifyNoInteractions(actionRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"koc", "business"})
        void auth_saiRole_403(String role) throws Exception {
            mvc.perform(post("/api/v1/actions").with(user(role, UUID.randomUUID()))
                            .contentType(MediaType.APPLICATION_JSON).content(valid()))
                    .andExpect(status().isForbidden());
        }

        @Test
        void auth_saiRole_khongGhiDB() throws Exception {
            mvc.perform(post("/api/v1/actions").with(koc(UUID.randomUUID()))
                    .contentType(MediaType.APPLICATION_JSON).content(valid()));
            verify(actionRepository, never()).save(any());
        }
    }

    // ====================================================================================
    @Nested
    class ListActions {

        @BeforeEach
        void stubs() {
            when(actionRepository.findByTarget(any(), any(), any(), anyInt(), anyInt()))
                    .thenReturn(List.of(sample(UUID.randomUUID())));
            when(actionRepository.countByTarget(any(), any(), any())).thenReturn(1L);
        }

        @Test
        void happy_khongLoc() throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].targetCode").value("KOC000123"))
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(20))
                    .andExpect(jsonPath("$.totalElements").value(1));
            verify(actionRepository).findByTarget(isNull(), isNull(), isNull(), eq(20), eq(0));
        }

        @ParameterizedTest(name = "targetType={0}, action={1}")
        @CsvSource({"koc, ban, KOC, BAN", "BUSINESS, WARNING, BUSINESS, WARNING", "Koc, Suspension, KOC, SUSPENSION"})
        void happy_locTheoEnumKhongPhanBietHoaThuong(String tt, String ac, TargetType expTt, ActionType expAc)
                throws Exception {
            mvc.perform(get("/api/v1/actions").with(moderator())
                            .param("targetType", tt).param("targetId", TARGET_ID.toString()).param("action", ac))
                    .andExpect(status().isOk());
            verify(actionRepository).findByTarget(expTt, TARGET_ID, expAc, 20, 0);
        }

        @ParameterizedTest(name = "page={0}, size={1}")
        @CsvSource({"3, 10, 3, 10, 30", "-1, 0, 0, 20, 0", "0, 101, 0, 100, 0", "0, 1, 0, 1, 0"})
        void bien_phanTrang(int page, int size, int expPage, int expSize, int expOffset) throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin())
                            .param("page", String.valueOf(page)).param("size", String.valueOf(size)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page").value(expPage))
                    .andExpect(jsonPath("$.size").value(expSize));
            ArgumentCaptor<Integer> offset = ArgumentCaptor.forClass(Integer.class);
            verify(actionRepository).findByTarget(any(), any(), any(), eq(expSize), offset.capture());
            assertThat(offset.getValue()).isEqualTo(expOffset);
        }

        @Test
        void bien_pageTranInt_offsetKhongAm() throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin()).param("page", String.valueOf(Integer.MAX_VALUE)))
                    .andExpect(status().isOk());
            ArgumentCaptor<Integer> offset = ArgumentCaptor.forClass(Integer.class);
            verify(actionRepository).findByTarget(any(), any(), any(), anyInt(), offset.capture());
            assertThat(offset.getValue()).isNotNegative();
        }

        @ParameterizedTest(name = "{0}={1}")
        @CsvSource({"targetType, ALIEN", "targetType, ' KOC'", "action, KICK", "action, 'BAN '", "action, 0"})
        void saiFormat_enumKhongHopLe_400(String name, String value) throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin()).param(name, value))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString(name)));
            verify(actionRepository, never()).findByTarget(any(), any(), any(), anyInt(), anyInt());
        }

        @ParameterizedTest(name = "{0}=''{1}''")
        @CsvSource({"targetType, ''", "targetType, ' '", "action, ''", "action, '   '", "targetId, ''", "targetId, ' '"})
        void happy_filterRong_coiNhuKhongLoc(String name, String value) throws Exception {
            mvc.perform(get("/api/v1/actions").with(moderator()).param(name, value))
                    .andExpect(status().isOk());
            verify(actionRepository).findByTarget(isNull(), isNull(), isNull(), eq(20), eq(0));
        }

        @Test
        void happy_moiFilterDeuRong_coiNhuKhongLoc() throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin())
                            .param("targetType", "").param("targetId", "").param("action", ""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1));
            verify(actionRepository).findByTarget(isNull(), isNull(), isNull(), eq(20), eq(0));
        }

        @Test
        void happy_motFilterRong_filterKhacVanLoc() throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin()).param("targetType", "koc").param("action", ""))
                    .andExpect(status().isOk());
            verify(actionRepository).findByTarget(eq(TargetType.KOC), isNull(), isNull(), eq(20), eq(0));
        }

        @ParameterizedTest(name = "{0}={1}")
        @CsvSource({"targetId, abc", "targetId, 123", "page, x", "size, 1.5", "size, 99999999999"})
        void saiFormat_saiKieu_400(String name, String value) throws Exception {
            mvc.perform(get("/api/v1/actions").with(admin()).param(name, value))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(get("/api/v1/actions")).andExpect(status().isUnauthorized());
        }

        @Test
        void auth_saiRole_403() throws Exception {
            mvc.perform(get("/api/v1/actions").with(koc(UUID.randomUUID()))).andExpect(status().isForbidden());
        }
    }

    // ====================================================================================
    @Nested
    class GetAction {

        private final UUID id = UUID.fromString("99999999-9999-9999-9999-999999999999");

        @Test
        void happy_200() throws Exception {
            when(actionRepository.findById(id)).thenReturn(Optional.of(sample(id)));

            mvc.perform(get("/api/v1/actions/{id}", id).with(moderator()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id.toString()))
                    .andExpect(jsonPath("$.action").value("WARNING"));
        }

        @Test
        void nghiepVu_khongTonTai_404() throws Exception {
            when(actionRepository.findById(id)).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/actions/{id}", id).with(admin()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value(containsString(id.toString())));
        }

        @Test
        void saiFormat_idKhongPhaiUuid_400() throws Exception {
            mvc.perform(get("/api/v1/actions/{id}", "abc").with(admin())).andExpect(status().isBadRequest());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(get("/api/v1/actions/{id}", id)).andExpect(status().isUnauthorized());
        }

        @Test
        void auth_saiRole_403() throws Exception {
            mvc.perform(get("/api/v1/actions/{id}", id).with(business())).andExpect(status().isForbidden());
        }
    }
}
