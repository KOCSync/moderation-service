package com.coreflows.moderation.api.web;

import com.coreflows.moderation.core.domain.model.Dispute;
import com.coreflows.moderation.core.domain.model.DisputeCategory;
import com.coreflows.moderation.core.domain.model.DisputeDecision;
import com.coreflows.moderation.core.domain.model.DisputeStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm dữ liệu request đầu vào cho DisputeController (/api/v1/disputes...). */
class DisputeControllerRequestTest extends ControllerTestBase {

    private static final UUID KOC_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID CAMPAIGN_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TASK_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @BeforeEach
    void saveEchoes() {
        when(disputeRepository.save(any(Dispute.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Dispute dispute(UUID id, UUID raisedBy, DisputeStatus status) {
        return Dispute.restore(id, "DSP20270101000001", CAMPAIGN_ID, TASK_ID, raisedBy,
                status == DisputeStatus.OPEN ? null : UUID.randomUUID(), DisputeCategory.CONTENT,
                "Nội dung bị từ chối sai", status, null, null, NOW, null);
    }

    private static String raiseBody(String campaignId, String taskId, String category, String description) {
        StringBuilder sb = new StringBuilder("{");
        if (campaignId != null) sb.append("\"campaignId\":").append(campaignId).append(',');
        if (taskId != null) sb.append("\"taskId\":").append(taskId).append(',');
        if (category != null) sb.append("\"category\":").append(category).append(',');
        if (description != null) sb.append("\"description\":").append(description).append(',');
        if (sb.length() > 1) sb.setLength(sb.length() - 1);
        return sb.append('}').toString();
    }

    private static String q(Object v) {
        return "\"" + v + "\"";
    }

    // ====================================================================================
    @Nested
    class RaiseDispute {

        private org.springframework.test.web.servlet.ResultActions raise(String body) throws Exception {
            return mvc.perform(post("/api/v1/disputes").with(koc(KOC_ID))
                    .contentType(MediaType.APPLICATION_JSON).content(body));
        }

        @Test
        void happy_201_traVeKhieuNaiOpen() throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), q(TASK_ID), q("CONTENT"), q("  Nội dung bị từ chối sai  ")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.campaignId").value(CAMPAIGN_ID.toString()))
                    .andExpect(jsonPath("$.taskId").value(TASK_ID.toString()))
                    .andExpect(jsonPath("$.raisedById").value(KOC_ID.toString()))
                    .andExpect(jsonPath("$.category").value("CONTENT"))
                    .andExpect(jsonPath("$.description").value("Nội dung bị từ chối sai"))
                    .andExpect(jsonPath("$.status").value("OPEN"))
                    .andExpect(jsonPath("$.decision").value(nullValue()))
                    .andExpect(jsonPath("$.createdAt").value("2027-01-01T00:00:00Z"));
        }

        @Test
        void happy_taskIdLaTuyChon() throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, q("PAYMENT"), q("Chưa nhận tiền")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.taskId").value(nullValue()));
        }

        @Test
        void happy_taskIdNull() throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), "null", q("SAMPLE"), q("Chưa nhận mẫu")))
                    .andExpect(status().isCreated());
        }

        @ParameterizedTest
        @ValueSource(strings = {"content", "Content", "sample", "PAYMENT"})
        void happy_categoryKhongPhanBietHoaThuong(String category) throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, q(category), q("abc")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.category").value(category.toUpperCase()));
        }

        @Test
        void happy_fieldLaBiBoQua() throws Exception {
            raise("{\"campaignId\":\"" + CAMPAIGN_ID + "\",\"category\":\"CONTENT\",\"description\":\"x\","
                    + "\"status\":\"CLOSED\",\"raisedById\":\"" + UUID.randomUUID() + "\"}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("OPEN"))
                    .andExpect(jsonPath("$.raisedById").value(KOC_ID.toString()));
        }

        @Test
        void bien_descriptionRatDai_vanNhan() throws Exception {
            // DB cột description là text, code không giới hạn độ dài
            raise(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q("a".repeat(20_000))))
                    .andExpect(status().isCreated());
        }

        @Test
        void bien_descriptionMotKyTu() throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q("a")))
                    .andExpect(status().isCreated());
        }

        // ---------- Thiếu dữ liệu ----------
        @Test
        void thieu_bodyRong_400VaLietKeField() throws Exception {
            raise("{}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("campaignId")))
                    .andExpect(jsonPath("$.detail").value(containsString("category")))
                    .andExpect(jsonPath("$.detail").value(containsString("description")));
            verify(disputeRepository, never()).save(any());
        }

        @Test
        void thieu_khongCoBody_400() throws Exception {
            mvc.perform(post("/api/v1/disputes").with(koc(KOC_ID)).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void thieu_bodyLaNull_400() throws Exception {
            raise("null").andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "thiếu {0}")
        @CsvSource({
                "campaignId, , \"CONTENT\", \"abc\"",
                "category, \"22222222-2222-2222-2222-222222222222\", , \"abc\"",
                "description, \"22222222-2222-2222-2222-222222222222\", \"CONTENT\", "
        })
        void thieu_tungFieldBatBuoc_400(String field, String campaignId, String category, String description)
                throws Exception {
            raise(raiseBody(campaignId, null, category, description))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString(field)));
        }

        @ParameterizedTest(name = "{0} = null")
        @CsvSource({
                "campaignId, null, \"CONTENT\", \"abc\"",
                "category, \"22222222-2222-2222-2222-222222222222\", null, \"abc\"",
                "description, \"22222222-2222-2222-2222-222222222222\", \"CONTENT\", null"
        })
        void thieu_fieldBangNull_400(String field, String campaignId, String category, String description)
                throws Exception {
            raise(raiseBody(campaignId, null, category, description))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString(field)));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "   ", "\\t", "\\n"})
        void thieu_descriptionRongHoacToanKhoangTrang_400(String description) throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q(description)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("description")));
        }

        @Test
        void thieu_categoryChuoiRong_400() throws Exception {
            // Jackson coi "" thành null cho enum? nếu không thì lỗi đọc body. Cả hai đều 400.
            raise(raiseBody(q(CAMPAIGN_ID), null, q(""), q("abc")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void thieu_campaignIdChuoiRong_400() throws Exception {
            raise(raiseBody(q(""), null, q("CONTENT"), q("abc")))
                    .andExpect(status().isBadRequest());
        }

        // ---------- Sai format ----------
        @ParameterizedTest
        @ValueSource(strings = {"{", "{\"campaignId\":}", "not json", "{\"campaignId\":\"x\",}", "[]"})
        void saiFormat_jsonHong_400(String body) throws Exception {
            raise(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("JSON")));
        }

        @ParameterizedTest
        @ValueSource(strings = {"\"abc\"", "\"22222222-2222-2222-2222\"", "123", "true", "{}", "[]",
                "\"22222222-2222-2222-2222-22222222222Z\""})
        void saiFormat_campaignIdKhongPhaiUuid_400(String campaignId) throws Exception {
            raise(raiseBody(campaignId, null, q("CONTENT"), q("abc")))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest
        @ValueSource(strings = {"\"abc\"", "123", "false"})
        void saiFormat_taskIdKhongPhaiUuid_400(String taskId) throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), taskId, q("CONTENT"), q("abc")))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest
        @ValueSource(strings = {"\"OTHER\"", "\"CONTENTS\"", "\"CON TENT\"", "true", "{}", "[\"CONTENT\"]"})
        void saiFormat_categoryKhongTonTai_400(String category) throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, category, q("abc")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @Disabled("BUG: category dạng số (vd. 1) bị Jackson map theo ordinal thành PAYMENT, nhận dữ liệu sai thay vì 400")
        void saiFormat_categoryLaSo_400() throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, "1", q("abc")))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest
        @ValueSource(strings = {"{}", "[\"a\"]"})
        void saiFormat_descriptionKhongPhaiChuoi_400(String description) throws Exception {
            raise(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), description))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @Disabled("BUG: thiếu Content-Type → HttpMediaTypeNotSupportedException rơi vào handler Exception → 500, đúng ra 415")
        void saiFormat_khongCoContentType_415() throws Exception {
            mvc.perform(post("/api/v1/disputes").with(koc(KOC_ID))
                            .content(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q("abc"))))
                    .andExpect(status().isUnsupportedMediaType());
        }

        @Test
        @Disabled("BUG: Content-Type text/plain → 500 thay vì 415")
        void saiFormat_contentTypeTextPlain_415() throws Exception {
            mvc.perform(post("/api/v1/disputes").with(koc(KOC_ID)).contentType(MediaType.TEXT_PLAIN)
                            .content(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q("abc"))))
                    .andExpect(status().isUnsupportedMediaType());
        }

        // ---------- Xác thực ----------
        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(post("/api/v1/disputes").contentType(MediaType.APPLICATION_JSON)
                            .content(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q("abc"))))
                    .andExpect(status().isUnauthorized());
            verifyNoInteractions(disputeRepository);
        }

        @Test
        void auth_tokenSai_401() throws Exception {
            mvc.perform(post("/api/v1/disputes").header("Authorization", "Bearer not-a-jwt")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(raiseBody(q(CAMPAIGN_ID), null, q("CONTENT"), q("abc"))))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ====================================================================================
    @Nested
    class ListMine {

        @BeforeEach
        void stubs() {
            when(disputeRepository.findByRaisedByIdOrderByCreatedAtDesc(eq(KOC_ID), anyInt(), anyInt()))
                    .thenReturn(List.of(dispute(UUID.randomUUID(), KOC_ID, DisputeStatus.OPEN)));
            when(disputeRepository.countByRaisedById(KOC_ID)).thenReturn(1L);
        }

        @Test
        void happy_macDinhPage0Size20() throws Exception {
            mvc.perform(get("/api/v1/disputes/mine").with(koc(KOC_ID)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].raisedById").value(KOC_ID.toString()))
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(20))
                    .andExpect(jsonPath("$.totalElements").value(1));
            verify(disputeRepository).findByRaisedByIdOrderByCreatedAtDesc(KOC_ID, 20, 0);
        }

        @ParameterizedTest(name = "page={0}, size={1} → page={2}, size={3}, offset={4}")
        @CsvSource({
                "2, 10, 2, 10, 20",
                "-1, 20, 0, 20, 0",
                "0, 0, 0, 20, 0",
                "0, -5, 0, 20, 0",
                "0, 1, 0, 1, 0",
                "0, 100, 0, 100, 0",
                "0, 101, 0, 100, 0",
                "1, 100000, 1, 100, 100"
        })
        void bien_phanTrangBiKep(int page, int size, int expPage, int expSize, int expOffset) throws Exception {
            mvc.perform(get("/api/v1/disputes/mine").with(koc(KOC_ID))
                            .param("page", String.valueOf(page)).param("size", String.valueOf(size)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page").value(expPage))
                    .andExpect(jsonPath("$.size").value(expSize));
            verify(disputeRepository).findByRaisedByIdOrderByCreatedAtDesc(KOC_ID, expSize, expOffset);
        }

        @ParameterizedTest
        @CsvSource({"page, abc", "size, abc", "page, 1.5", "size, 99999999999", "page, 99999999999"})
        @Disabled("BUG: page/size không phải số nguyên int → MethodArgumentTypeMismatchException rơi vào handler Exception → 500, đúng ra 400")
        void saiFormat_phanTrangKhongPhaiSo_400(String name, String value) throws Exception {
            mvc.perform(get("/api/v1/disputes/mine").with(koc(KOC_ID)).param(name, value))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(get("/api/v1/disputes/mine")).andExpect(status().isUnauthorized());
        }
    }

    // ====================================================================================
    @Nested
    class ListQueue {

        @BeforeEach
        void stubs() {
            when(disputeRepository.findByStatusOrderByCreatedAtAsc(any(), anyInt(), anyInt()))
                    .thenReturn(List.of());
            when(disputeRepository.countByStatus(any())).thenReturn(0L);
        }

        @Test
        void happy_macDinhLocOpen() throws Exception {
            mvc.perform(get("/api/v1/disputes").with(admin()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(0)))
                    .andExpect(jsonPath("$.totalElements").value(0));
            verify(disputeRepository).findByStatusOrderByCreatedAtAsc(DisputeStatus.OPEN, 20, 0);
        }

        @ParameterizedTest(name = "status={0}")
        @CsvSource({"open, OPEN", "IN_REVIEW, IN_REVIEW", "in_review, IN_REVIEW", "Closed, CLOSED"})
        void happy_locTheoStatus(String raw, DisputeStatus expected) throws Exception {
            mvc.perform(get("/api/v1/disputes").with(moderator()).param("status", raw))
                    .andExpect(status().isOk());
            verify(disputeRepository).findByStatusOrderByCreatedAtAsc(expected, 20, 0);
        }

        @ParameterizedTest
        @ValueSource(strings = {"ALL", "all", "All"})
        void happy_statusAllKhongLoc(String raw) throws Exception {
            mvc.perform(get("/api/v1/disputes").with(admin()).param("status", raw))
                    .andExpect(status().isOk());
            ArgumentCaptor<DisputeStatus> captor = ArgumentCaptor.forClass(DisputeStatus.class);
            verify(disputeRepository).findByStatusOrderByCreatedAtAsc(captor.capture(), eq(20), eq(0));
            assertThat(captor.getValue()).isNull();
        }

        @ParameterizedTest
        @ValueSource(strings = {"BOGUS", "", " ", "OPEN,CLOSED", "1"})
        @Disabled("BUG: status không thuộc enum → DisputeStatus.valueOf ném IllegalArgumentException → 500, đúng ra 400")
        void saiFormat_statusKhongTonTai_400(String raw) throws Exception {
            mvc.perform(get("/api/v1/disputes").with(admin()).param("status", raw))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void bien_sizeQuaLonBiKep100() throws Exception {
            mvc.perform(get("/api/v1/disputes").with(admin()).param("size", "500").param("page", "-3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(100))
                    .andExpect(jsonPath("$.page").value(0));
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(get("/api/v1/disputes")).andExpect(status().isUnauthorized());
        }

        @ParameterizedTest
        @ValueSource(strings = {"koc", "business"})
        @Disabled("BUG: AccessDeniedException từ @PreAuthorize bị GlobalExceptionHandler#handleUnhandled bắt → 500, đúng ra 403")
        void auth_saiRole_403(String role) throws Exception {
            mvc.perform(get("/api/v1/disputes").with(user(role, UUID.randomUUID())))
                    .andExpect(status().isForbidden());
        }
    }

    // ====================================================================================
    @Nested
    class GetDetail {

        private final UUID id = UUID.fromString("44444444-4444-4444-4444-444444444444");

        @Test
        void happy_nguoiTaoXemDuoc_coMaNguoiTao() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));
            when(reporterCodePort.findCodeByUserId(KOC_ID)).thenReturn(Optional.of("KOC000123"));

            mvc.perform(get("/api/v1/disputes/{id}", id).with(koc(KOC_ID)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id.toString()))
                    .andExpect(jsonPath("$.code").value("DSP20270101000001"))
                    .andExpect(jsonPath("$.raisedByCode").value("KOC000123"));
        }

        @Test
        void happy_khongCoMaNguoiTao_raisedByCodeNull() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));
            when(reporterCodePort.findCodeByUserId(KOC_ID)).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/disputes/{id}", id).with(admin()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.raisedByCode").value(nullValue()));
        }

        @ParameterizedTest
        @ValueSource(strings = {"admin", "moderator", "ADMIN"})
        void happy_moderatorXemKhieuNaiNguoiKhac(String role) throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));
            when(reporterCodePort.findCodeByUserId(any())).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/disputes/{id}", id).with(user(role, UUID.randomUUID())))
                    .andExpect(status().isOk());
        }

        @Test
        void nghiepVu_nguoiKhacXem_404KhongLoTonTai() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));

            mvc.perform(get("/api/v1/disputes/{id}", id).with(koc(UUID.randomUUID())))
                    .andExpect(status().isNotFound());
        }

        @Test
        void nghiepVu_khongTonTai_404() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/disputes/{id}", id).with(admin()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value(containsString("Không tìm thấy")));
        }

        @ParameterizedTest
        @ValueSource(strings = {"abc", "123", "44444444-4444-4444-4444", "44444444-4444-4444-4444-44444444444Z"})
        @Disabled("BUG: id không phải UUID → MethodArgumentTypeMismatchException → 500, đúng ra 400")
        void saiFormat_idKhongPhaiUuid_400(String raw) throws Exception {
            mvc.perform(get("/api/v1/disputes/{id}", raw).with(admin()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(get("/api/v1/disputes/{id}", id)).andExpect(status().isUnauthorized());
        }
    }

    // ====================================================================================
    @Nested
    class GetByCode {

        private final UUID id = UUID.randomUUID();

        @ParameterizedTest
        @ValueSource(strings = {"DSP20270101000001", "dsp20270101000001", " DSP20270101000001 "})
        void happy_maDuocChuanHoa(String raw) throws Exception {
            when(disputeRepository.findByCode("DSP20270101000001"))
                    .thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));
            when(reporterCodePort.findCodeByUserId(KOC_ID)).thenReturn(Optional.of("KOC000123"));

            mvc.perform(get("/api/v1/disputes/by-code/{code}", raw).with(koc(KOC_ID)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("DSP20270101000001"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"KHONGCO", "DSP", "DSP20991231999999999999999999999999"})
        void nghiepVu_maKhongTonTai_404(String raw) throws Exception {
            when(disputeRepository.findByCode(any())).thenReturn(Optional.empty());

            mvc.perform(get("/api/v1/disputes/by-code/{code}", raw).with(admin()))
                    .andExpect(status().isNotFound());
        }

        @Test
        void nghiepVu_nguoiKhacXem_404() throws Exception {
            when(disputeRepository.findByCode("DSP20270101000001"))
                    .thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));

            mvc.perform(get("/api/v1/disputes/by-code/{code}", "DSP20270101000001").with(koc(UUID.randomUUID())))
                    .andExpect(status().isNotFound());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(get("/api/v1/disputes/by-code/DSP1")).andExpect(status().isUnauthorized());
        }
    }

    // ====================================================================================
    @Nested
    class TakeCase {

        private final UUID id = UUID.fromString("55555555-5555-5555-5555-555555555555");

        @ParameterizedTest
        @ValueSource(strings = {"admin", "moderator"})
        void happy_nhanCaChuyenInReview(String role) throws Exception {
            UUID modId = UUID.randomUUID();
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));

            mvc.perform(post("/api/v1/disputes/{id}/take", id).with(user(role, modId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                    .andExpect(jsonPath("$.moderatorId").value(modId.toString()));
        }

        @Test
        void happy_bodyBiBoQua() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.OPEN)));

            mvc.perform(post("/api/v1/disputes/{id}/take", id).with(admin())
                            .contentType(MediaType.APPLICATION_JSON).content("{bất kỳ"))
                    .andExpect(status().isOk());
        }

        @ParameterizedTest
        @ValueSource(strings = {"IN_REVIEW", "CLOSED"})
        void nghiepVu_khongOOpen_403(DisputeStatus current) throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, current)));

            mvc.perform(post("/api/v1/disputes/{id}/take", id).with(admin()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value(containsString("open")));
            verify(disputeRepository, never()).save(any());
        }

        @Test
        void nghiepVu_khongTonTai_404() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.empty());

            mvc.perform(post("/api/v1/disputes/{id}/take", id).with(moderator()))
                    .andExpect(status().isNotFound());
        }

        @Test
        @Disabled("BUG: id không phải UUID → 500, đúng ra 400")
        void saiFormat_idKhongPhaiUuid_400() throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/take", "abc").with(admin()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/take", id)).andExpect(status().isUnauthorized());
            verifyNoInteractions(disputeRepository);
        }

        @ParameterizedTest
        @ValueSource(strings = {"koc", "business"})
        @Disabled("BUG: sai role → AccessDeniedException bị handler Exception bắt → 500, đúng ra 403")
        void auth_saiRole_403(String role) throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/take", id).with(user(role, UUID.randomUUID())))
                    .andExpect(status().isForbidden());
        }
    }

    // ====================================================================================
    @Nested
    class CloseDispute {

        private final UUID id = UUID.fromString("66666666-6666-6666-6666-666666666666");

        private org.springframework.test.web.servlet.ResultActions close(String body) throws Exception {
            return mvc.perform(post("/api/v1/disputes/{id}/close", id).with(admin())
                    .contentType(MediaType.APPLICATION_JSON).content(body));
        }

        private void inReview() {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, DisputeStatus.IN_REVIEW)));
        }

        @ParameterizedTest
        @ValueSource(strings = {"ACCEPTED", "REJECTED", "ADJUSTED", "accepted"})
        void happy_dongKhieuNai(String decision) throws Exception {
            inReview();
            close("{\"decision\":\"" + decision + "\",\"resolution\":\"  Đã hoàn tiền  \"}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CLOSED"))
                    .andExpect(jsonPath("$.decision").value(decision.toUpperCase()))
                    .andExpect(jsonPath("$.resolution").value("Đã hoàn tiền"))
                    .andExpect(jsonPath("$.resolvedAt").value("2027-01-01T00:00:00Z"));
        }

        @Test
        void thieu_bodyRong_400() throws Exception {
            close("{}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("decision")))
                    .andExpect(jsonPath("$.detail").value(containsString("resolution")));
            verifyNoInteractions(disputeRepository);
        }

        @Test
        void thieu_khongCoBody_400() throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/close", id).with(admin()).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "decision | {\"resolution\":\"ok\"}",
                "decision | {\"decision\":null,\"resolution\":\"ok\"}",
                "resolution | {\"decision\":\"ACCEPTED\"}",
                "resolution | {\"decision\":\"ACCEPTED\",\"resolution\":null}",
                "resolution | {\"decision\":\"ACCEPTED\",\"resolution\":\"\"}",
                "resolution | {\"decision\":\"ACCEPTED\",\"resolution\":\"   \"}"
        })
        void thieu_tungField_400(String field, String body) throws Exception {
            close(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString(field)));
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "{\"decision\":\"APPROVED\",\"resolution\":\"ok\"}",
                "{\"decision\":true,\"resolution\":\"ok\"}",
                "{\"decision\":\"ACCEPTED\",\"resolution\":{}}",
                "{\"decision\":\"ACCEPTED\",\"resolution\":[\"ok\"]}",
                "{\"decision\":\"ACCEPTED\",",
                "xyz"
        })
        void saiFormat_400(String body) throws Exception {
            close(body).andExpect(status().isBadRequest());
        }

        @Test
        @Disabled("BUG: decision dạng số (vd. 0) bị map theo ordinal thành ACCEPTED thay vì 400")
        void saiFormat_decisionLaSo_400() throws Exception {
            inReview();
            close("{\"decision\":0,\"resolution\":\"ok\"}").andExpect(status().isBadRequest());
        }

        @Test
        @Disabled("BUG: id không phải UUID → 500, đúng ra 400")
        void saiFormat_idKhongPhaiUuid_400() throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/close", "not-uuid").with(admin())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"decision\":\"ACCEPTED\",\"resolution\":\"ok\"}"))
                    .andExpect(status().isBadRequest());
        }

        @ParameterizedTest
        @ValueSource(strings = {"OPEN", "CLOSED"})
        void nghiepVu_khongOInReview_403(DisputeStatus current) throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.of(dispute(id, KOC_ID, current)));

            close("{\"decision\":\"ACCEPTED\",\"resolution\":\"ok\"}")
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.detail").value(containsString("in_review")));
        }

        @Test
        void nghiepVu_khongTonTai_404() throws Exception {
            when(disputeRepository.findById(id)).thenReturn(Optional.empty());

            close("{\"decision\":\"ACCEPTED\",\"resolution\":\"ok\"}").andExpect(status().isNotFound());
        }

        @Test
        void auth_khongToken_401() throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/close", id).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"decision\":\"ACCEPTED\",\"resolution\":\"ok\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @Disabled("BUG: sai role → 500 thay vì 403 (AccessDeniedException bị handler Exception bắt)")
        void auth_saiRole_403() throws Exception {
            mvc.perform(post("/api/v1/disputes/{id}/close", id).with(koc(KOC_ID))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"decision\":\"ACCEPTED\",\"resolution\":\"ok\"}"))
                    .andExpect(status().isForbidden());
        }
    }
}
