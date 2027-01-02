package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static com.ehealthcare.ehealthcare.service.admin.AdminForms.*;

import static com.ehealthcare.ehealthcare.common.AppConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

/** Chạy mặc định trên SQL Server vừa nạp dữ liệu V5 (đặt TV4_DEMO_TESTS=false để bỏ qua nếu cần). Mỗi test tự rollback. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisabledIfEnvironmentVariable(named = "TV4_DEMO_TESTS", matches = "false")
class AdminIntegrationTest {
    @Autowired EntityManager em;
    @Autowired JdbcTemplate sql;
    @Autowired DoctorService doctors;
    @Autowired CatalogService catalog;
    @Autowired SettingsService settings;
    @Autowired ScheduleStore store;
    @Autowired MockMvc mvc;
    @Autowired TransactionTemplate transactions;

    private final LocalDate future = LocalDate.now().plusDays(3);
    private final String employee = "NV001";

    private CustomUserDetails admin() {
        return new CustomUserDetails(em.find(TaiKhoanNhanVien.class, employee));
    }

    @Test
    void permissionsAndCsrf() throws Exception {
        mvc.perform(get("/admin/config").with(user("doctor").roles("DOCTOR"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/doctors/status").with(user(admin()))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/catalog/medicines/receive").with(user("pharmacy").roles("PHARMACY")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void screensRenderForAdmin() throws Exception {
        mvc.perform(get("/admin/doctors").with(user(admin())))
                .andExpect(content().string(containsString("data-doctor=\"BS001\"")));
        for (String path : new String[]{"doctors","catalog","catalog/medicines","config"}) {
            mvc.perform(get("/admin/" + path).with(user(admin())))
                    .andExpect(status().isOk()).andExpect(content().string(containsString("CA HIỆN TẠI")));
        }
    }

    @Test
    void requiresPhoneAndSpecialty() {
        assertThrows(ConstraintViolationException.class, () -> doctors.save(new AdminForms.Doctor(
                "QA01","Bác sĩ mẫu","Thạc sĩ","","P901","",null,null,true), true));
    }

    @Test
    void sameDoctorCannotTakeTwoRooms() {
        doctors.assign(new AdminForms.Duty(null, future,"CA01","BS002","P105"));
        assertThrows(AdminRule.class, () -> doctors.assign(new AdminForms.Duty(null,future,"CA01","BS002","P106")));
    }

    @Test
    void sameRoomCannotHostTwoDoctors() {
        doctors.assign(new AdminForms.Duty(null, future,"CA01","BS002","P105"));
        assertThrows(AdminRule.class, () -> doctors.assign(new AdminForms.Duty(null,future,"CA01","BS003","P105")));
    }

    @Test
    void blocksStartedDuty() {
        assertThrows(AdminRule.class, () -> doctors.assign(new AdminForms.Duty(null,
                LocalDate.now().minusDays(1),"CA02","BS003","P102")));
    }

    @Test
    void blocksEditEvenWithCompletedRegistration() {
        doctors.assign(new AdminForms.Duty(null, future,"CA01","BS002","P105"));
        var duty = store.on(future).getFirst();
        register(duty, LUOT_DA_KHAM);
        assertThrows(AdminRule.class, () -> doctors.assign(new AdminForms.Duty(
                duty.getMaLichTruc(),future,"CA02","BS002","P105")));
    }

    @Test
    void stopDoctorWithFutureDutyFails() {
        ensureDuty(future, idleShift(), "BS001", "P101");
        assertThrows(AdminRule.class, () -> doctors.setWorking("BS001",false));
    }

    @Test
    void stopSpecialtyWithDutyFails() {
        ensureDuty(future, idleShift(), "BS001", "P101");
        assertThrows(AdminRule.class, () -> catalog.setSpecialtyActive("NOI",false,employee));
    }

    @Test
    void returningDoctorNeedsActiveSpecialty() {
        doctors.setWorking("BS002",false);
        catalog.setSpecialtyActive("NHI",false,employee);
        assertThrows(AdminRule.class, () -> doctors.setWorking("BS002",true));
    }

    @Test
    void inactiveDoctorCannotBeAssigned() {
        doctors.setWorking("BS002",false);
        assertThrows(AdminRule.class, () -> doctors.assign(new AdminForms.Duty(null, future,"CA01","BS002","P105")));
    }

    @Test
    void priceEditDoesNotOverwriteStockAndLogsAreJson() {
        catalog.receive("T002",1,employee);
        catalog.saveMedicine(new AdminForms.Medicine("T002","Vitamin C 500 mg","Viên",null,BigDecimal.TEN),false,employee);
        em.flush();
        assertEquals(21, sql.queryForObject("select SoLuongTon from Thuoc where MaThuoc='T002'",Integer.class));
        assertEquals(1,sql.queryForObject("""
                select count(*) from NhatKyHeThong where MaDoiTuong='T002' and MaNhanVien='NV001'
                and JSON_VALUE(GiaTriCu,'$.soLuongTon')='20' and JSON_VALUE(GiaTriMoi,'$.soLuongTon')='21'
                """,Integer.class));
    }

    @Test
    void stockOverflowFails() {
        assertThrows(AdminRule.class, () -> catalog.receive("T001",Integer.MAX_VALUE,employee));
    }

    @Test
    void noInsuranceCannotBeEditedEvenWithZeroValues() throws Exception {
        mvc.perform(post("/admin/config/insurance").with(user(admin())).with(csrf())
                        .param("id","KBH").param("fee","0").param("percent","0").param("cap","0"))
                .andExpect(status().isConflict()).andExpect(content().string(containsString("E4a")));
    }

    private CaTruc idleShift() {
        return store.lockShifts().stream().filter(c -> !DutyTimes.active(c, LocalDateTime.now()))
                .filter(c -> c.getThuTu() < 5).findFirst().orElseThrow();
    }

    private void register(LichTruc duty, String status) {
        em.persist(LuotDangKy.builder().lichTruc(duty).soThuTu(1).trangThai(status)
                .benhNhan(em.getReference(BenhNhan.class,"BN001")).thoiGianDangKy(LocalDateTime.now()).build());
        em.flush();
    }

    private LichTruc ensureDuty(LocalDate day, CaTruc shift, String doctorId, String room) {
        return store.on(day).stream()
                .filter(l -> l.getCaTruc().getMaCaTruc().equals(shift.getMaCaTruc())
                        && l.getBacSi().getMaBacSi().equals(doctorId))
                .findFirst()
                .orElseGet(() -> {
                    var duty = LichTruc.builder()
                            .ngayTruc(day)
                            .caTruc(shift)
                            .bacSi(em.getReference(BacSi.class, doctorId))
                            .maPhongKham(room)
                            .build();
                    em.persist(duty);
                    em.flush();
                    return duty;
                });
    }

    @Test
    void shiftInProgressIsLocked() {
        var active = store.lockShifts().stream().filter(c -> DutyTimes.active(c, LocalDateTime.now())).findFirst().orElseThrow();
        assertThrows(AdminRule.class, () -> settings.shift(new AdminForms.Shift(active.getMaCaTruc(),
                active.getGioBatDau().plusMinutes(10),active.getGioKetThuc(),true),employee));
    }

    @Test
    void uncheckedMoveRequiresConfirmation() throws Exception {
        var c = idleShift();
        ensureDuty(future, c, "BS002", "P105");
        mvc.perform(post("/admin/config/shifts").with(user(admin())).with(csrf()).param("id",c.getMaCaTruc())
                .param("start",c.getGioBatDau().plusMinutes(10).toString()).param("end",c.getGioKetThuc().toString()))
                .andExpect(status().isConflict()).andExpect(content().string(containsString("xác nhận chuyển")));
    }

    @Test
    void futureRegistrationPreventsMove() {
        var c = idleShift();
        var duty = ensureDuty(future, c, "BS002", "P105");
        register(duty, LUOT_VANG_MAT);
        assertThrows(AdminRule.class, () -> settings.shift(new AdminForms.Shift(c.getMaCaTruc(),
                c.getGioBatDau().plusMinutes(10),c.getGioKetThuc(),true),employee));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void auditForeignKeyFailureRollsBackShiftAndAllAssignments() {
        var shift = transactions.execute(status -> idleShift());
        var beforeShifts = sql.queryForList("select * from CaTruc order by MaCaTruc");
        var beforeDuties = sql.queryForList("select * from LichTruc order by MaLichTruc");
        var beforeLogs = sql.queryForObject("select count(*) from NhatKyHeThong",Integer.class);
        // NV không tồn tại gây lỗi FK ngay khi insert nhật ký. Dùng giao dịch thực của service.
        assertThrows(DataIntegrityViolationException.class, () -> settings.shift(new AdminForms.Shift(
                shift.getMaCaTruc(), shift.getGioBatDau().plusMinutes(5), shift.getGioKetThuc(), true), "MISSING_TV4"));
        assertEquals(beforeShifts, sql.queryForList("select * from CaTruc order by MaCaTruc"));
        assertEquals(beforeDuties, sql.queryForList("select * from LichTruc order by MaLichTruc"));
        assertEquals(beforeLogs, sql.queryForObject("select count(*) from NhatKyHeThong",Integer.class));
    }

    @Test
    void previousDateWithWaitingPatientStillPreventsShiftChange() {
        var c = idleShift();
        var past = LichTruc.builder().bacSi(em.getReference(BacSi.class,"BS003")).maPhongKham("P112")
                .caTruc(c).ngayTruc(LocalDate.now().minusDays(5)).build();
        em.persist(past);
        register(past, LUOT_CHO_KHAM);
        assertThrows(AdminRule.class, () -> settings.shift(new AdminForms.Shift(c.getMaCaTruc(),
                c.getGioBatDau().plusMinutes(10),c.getGioKetThuc(),true),employee));
    }

    @Test
    void versionedShiftPreservesHistoryAndMovesOnlyEmptyFutureDuties() {
        var c = idleShift();
        String oldId = c.getMaCaTruc();
        var past = LichTruc.builder().bacSi(em.getReference(BacSi.class,"BS002")).maPhongKham("P110")
                .caTruc(c).ngayTruc(LocalDate.now().minusDays(3)).build();
        em.persist(past);
        var next = ensureDuty(future, c, "BS002", "P105");
        settings.shift(new AdminForms.Shift(oldId,c.getGioBatDau().plusMinutes(10),c.getGioKetThuc(),true),employee);
        em.flush();
        em.clear();
        assertEquals(CA_NGUNG_AP_DUNG, em.find(CaTruc.class,oldId).getTrangThai());
        assertEquals(oldId,em.find(LichTruc.class,past.getMaLichTruc()).getCaTruc().getMaCaTruc());
        String newId = em.find(LichTruc.class,next.getMaLichTruc()).getCaTruc().getMaCaTruc();
        assertNotEquals(oldId,newId);
        assertEquals(newId,sql.queryForObject("""
                select top 1 JSON_VALUE(GiaTriMoi,'$.maCaTruc') from NhatKyHeThong
                where DoiTuong='CaTruc' and MaDoiTuong=? order by MaLog desc
                """,String.class,oldId));
    }

    private Configuration config() {
        var active = store.lockShifts();
        var plans = em.createQuery("from LoaiBaoHiem order by maLoaiBH", LoaiBaoHiem.class).getResultList();
        var rows = new ArrayList<ShiftRow>();
        active.forEach(c -> rows.add(new ShiftRow(c.getMaCaTruc(), c.getTenCaTruc(), c.getGioBatDau(), c.getGioKetThuc())));
        var editable = new ArrayList<Insurance>();
        plans.stream().filter(p -> !"KBH".equals(p.getMaLoaiBH())).forEach(p -> editable.add(
                new Insurance(p.getMaLoaiBH(),p.getPhiHangThang(),p.getTyLeChiTra(),p.getMucToiDa())));
        return new Configuration(settings.revision(active,plans), rows, new ArrayList<>(), true, editable);
    }

    @Test
    void reportDefaultsAndDistinctDemoSalts() {
        var draft = config();
        assertEquals(List.of("07:00-11:00","11:00-14:00","14:00-17:30","17:30-21:00","21:00-07:00"),
                draft.shifts().stream().map(s -> s.start()+"-"+s.end()).toList());
        assertEquals(List.of("BH1/100000/50/500000","BH2/300000/80/1000000"),draft.plans().stream()
                .map(p -> p.id()+"/"+p.fee()+"/"+p.percent().intValueExact()+"/"+p.cap()).toList());
        assertEquals(1,sql.queryForObject("select count(*) from LoaiBaoHiem where MaLoaiBH='KBH' and PhiHangThang=0 and TyLeChiTra=0 and MucToiDa=0",Integer.class));
        assertEquals(4,sql.queryForObject("select count(distinct left(MatKhauHash,29)) from TaiKhoanNhanVien",Integer.class));
    }

    @Test
    void profileCannotBypassPauseRule() {
        ensureDuty(future, idleShift(), "BS001", "P101");
        assertThrows(AdminRule.class, () -> doctors.save(new Doctor("BS001","Bác sĩ","TS","NOI",
                "P.201","0900000101","bs@ehc.vn","",false), false));
    }

    @Test
    void newPausedDoctorMustBeReactivated() {
        doctors.save(new Doctor("BSQA","Bác sĩ QA","TS","NHI","P.201","0900000104","bs@ehc.vn","",false), true);
        assertEquals(BS_TAM_NGHI, em.find(BacSi.class,"BSQA").getTrangThai());
        doctors.setWorking("BSQA",true);
        assertEquals(BS_DANG_LAM_VIEC, em.find(BacSi.class,"BSQA").getTrangThai());
    }

    @Test
    void medicineHasInitialStockAndCannotOverwriteItOnEdit() {
        var form = new Medicine("TQA","Thuốc thử","Viên",20,BigDecimal.TEN);
        catalog.saveMedicine(form, true, employee);
        assertEquals(20,em.find(Thuoc.class,"TQA").getSoLuongTon());
        catalog.receive("TQA",1,employee);
        assertThrows(AdminRule.class, () -> catalog.saveMedicine(form,false,employee));
    }

    @Test
    void rejectNegativeStock() {
        assertThrows(ConstraintViolationException.class, () -> catalog.saveMedicine(
                new Medicine("TQA","Thuốc thử","Viên",-1,BigDecimal.TEN),true,employee));
    }

    @Test
    void unchangedConfigNeedsNoAuditEvenWhenShiftIsRunning() {
        int before = sql.queryForObject("select count(*) from NhatKyHeThong",Integer.class);
        settings.save(config(), employee);
        em.flush();
        assertEquals(before, sql.queryForObject("select count(*) from NhatKyHeThong",Integer.class));
    }

    @Test
    void configRequiresAtLeastOneShift() {
        var draft = config();
        draft.shifts().clear();
        assertThrows(ConstraintViolationException.class, () -> settings.save(draft,employee));
    }

    @Test
    void newConfigAlsoRejectsKbh() {
        var draft = config();
        draft.plans().add(new Insurance("KBH",BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO));
        assertThrows(AdminRule.class, () -> settings.save(draft,employee));
    }

    @Test
    void nestedPercentCannotExceed100() {
        var draft = config();
        draft.plans().set(0,new Insurance("BH1",BigDecimal.ZERO,new BigDecimal("100.01"),BigDecimal.ZERO));
        assertThrows(ConstraintViolationException.class, () -> settings.save(draft,employee));
    }

    @Test
    void overnightOverlapDetectedBetweenLastAndFirst() {
        var draft = config();
        draft.shifts().set(0,new ShiftRow("CA01","Ca Sáng",LocalTime.of(6,59),LocalTime.of(11,0)));
        var error = assertThrows(AdminRule.class, () -> settings.save(draft,employee));
        assertTrue(error.getMessage().contains("trùng"));
    }

    @Test
    void splitRenameAndRemoveShiftWithHistoryAndAudit() {
        var draft = config();
        var idle = idleShift();
        int index = idle.getThuTu()-1;
        var c = draft.shifts().get(index);
        var split = c.start().plusMinutes(30);
        draft.shifts().set(index,new ShiftRow(c.id(),c.name(),split,c.end()));
        draft.shifts().add(new ShiftRow(null,"Ca phụ",c.start(),split));
        settings.save(draft,employee);
        em.flush();
        assertEquals(6,store.lockShifts().size());
        var added = store.lockShifts().stream().filter(s -> "Ca phụ".equals(s.getTenCaTruc())).findFirst().orElseThrow();
        var id = added.getMaCaTruc();
        var rename = config();
        rename.shifts().replaceAll(r -> id.equals(r.id()) ? new ShiftRow(id,"Ca mới",r.start(),r.end()) : r);
        settings.save(rename,employee);
        assertEquals("Ca mới",added.getTenCaTruc());
        var remove = config();
        remove.shifts().removeIf(r -> id.equals(r.id()));
        remove.removed().add(id);
        settings.save(remove,employee);
        em.flush();
        assertEquals(CA_NGUNG_AP_DUNG,added.getTrangThai());
        assertEquals(5,store.lockShifts().size());
        assertEquals(3,sql.queryForObject("select count(*) from NhatKyHeThong where MaDoiTuong=? and ISJSON(GiaTriMoi)=1",Integer.class,id));
    }

    @Test
    void cannotRemoveShiftWithFutureDuties() {
        var shift = idleShift();
        ensureDuty(future, shift, "BS002", "P105");
        var draft = config();
        String idle = shift.getMaCaTruc();
        draft.shifts().removeIf(r -> idle.equals(r.id()));
        draft.removed().add(idle);
        assertThrows(AdminRule.class, () -> settings.save(draft,employee));
    }

    @Test
    void staleFormCannotOverwriteNewInsurance() {
        var draft = config();
        settings.insurance(new Insurance("BH1",BigDecimal.TEN,BigDecimal.TEN,BigDecimal.TEN),employee);
        assertThrows(AdminRule.class, () -> settings.save(draft,employee));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void invalidShiftRollsBackInsuranceAndAuditTogether() {
        var draft = transactions.execute(status -> config());
        int count = sql.queryForObject("select count(*) from NhatKyHeThong",Integer.class);
        draft.plans().set(0,new Insurance("BH1",BigDecimal.TEN,BigDecimal.TEN,BigDecimal.TEN));
        draft.shifts().add(new ShiftRow(null,"Ca trùng",LocalTime.of(23,0),LocalTime.of(8,0)));
        assertThrows(AdminRule.class, () -> settings.save(draft,employee));
        assertEquals(100000,sql.queryForObject("select PhiHangThang from LoaiBaoHiem where MaLoaiBH='BH1'",Integer.class));
        assertEquals(count,sql.queryForObject("select count(*) from NhatKyHeThong",Integer.class));
    }

    @Test
    void createWorkingDoctorAndSwitchFromClosedSpecialty() {
        var input = new Doctor("BSQA","Bác sĩ QA","TS","NHI","P.201","0900000104","bs@ehc.vn","",true);
        doctors.save(input,true);
        assertEquals(BS_DANG_LAM_VIEC,em.find(BacSi.class,"BSQA").getTrangThai());
        doctors.setWorking("BSQA",false);
        catalog.setSpecialtyActive("NHI",false,employee);
        doctors.save(new Doctor("BSQA","Bác sĩ QA","TS","MAT","P.202","0900000104",null,null,true),false);
        assertEquals("MAT",em.find(BacSi.class,"BSQA").getChuyenKhoa().getMaChuyenKhoa());
        assertEquals(BS_DANG_LAM_VIEC,em.find(BacSi.class,"BSQA").getTrangThai());
    }

    @Test
    void sharedDutyViewUsesNightStartDateAndSwitchesAtSeven() {
        var day = future;
        ensureDuty(day.minusDays(1), em.find(CaTruc.class, "CA05"), "BS001", "P101");
        ensureDuty(day, em.find(CaTruc.class, "CA01"), "BS001", "P101");
        ensureDuty(day, em.find(CaTruc.class, "CA05"), "BS001", "P101");
        var midnight = store.dutiesAt(day.atStartOfDay());
        assertEquals(1,midnight.size());
        assertEquals(day.minusDays(1),midnight.getFirst().ngayTruc());
        assertEquals("CA05",midnight.getFirst().maCaTruc());
        assertEquals("CA01",store.dutiesAt(day.atTime(7,0)).getFirst().maCaTruc());
        assertEquals("CA05",store.dutiesAt(day.atTime(21,0)).getFirst().maCaTruc());
    }

    @Test
    void sharedDutyViewExcludesUnavailableStaffEvenWithExistingSchedule() {
        var day = future;
        ensureDuty(day, em.find(CaTruc.class, "CA01"), "BS001", "P101");
        var time = day.atTime(7,0);
        assertFalse(store.dutiesAt(time).isEmpty());
        var doctor = em.find(BacSi.class,"BS001");
        doctor.setTrangThai(BS_TAM_NGHI);
        assertTrue(store.dutiesAt(time).isEmpty());
        doctor.setTrangThai(BS_DANG_LAM_VIEC);
        doctor.getChuyenKhoa().setTrangThai(DM_NGUNG_SU_DUNG);
        assertTrue(store.dutiesAt(time).isEmpty());
        doctor.getChuyenKhoa().setTrangThai(DM_DANG_SU_DUNG);
        em.find(CaTruc.class,"CA01").setTrangThai(CA_NGUNG_AP_DUNG);
        assertTrue(store.dutiesAt(time).isEmpty());
    }
}
