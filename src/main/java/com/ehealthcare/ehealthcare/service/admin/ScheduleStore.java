package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static com.ehealthcare.ehealthcare.common.AppConstants.*;

@Repository
@RequiredArgsConstructor
public class ScheduleStore {
    private final EntityManager em;

    // Cùng thứ tự khóa cho M10, M11a và M12. Chỉ đọc ca áp dụng, không khóa lịch sử.
    List<CaTruc> lockShifts() {
        return em.createQuery("from CaTruc where trangThai=:state order by maCaTruc", CaTruc.class)
                .setParameter("state", CA_DANG_AP_DUNG)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
    }

    public List<LichTruc> on(LocalDate day) {
        return em.createQuery("""
                select l from LichTruc l join fetch l.caTruc c join fetch l.bacSi b
                join fetch b.chuyenKhoa where l.ngayTruc=:day order by c.thuTu,l.maPhongKham
                """, LichTruc.class).setParameter("day", day).getResultList();
    }

    /** M03 và M05a chỉ cần dữ liệu phân công, không truyền entity hay thông tin liên hệ. */
    public record CurrentDuty(Integer maLichTruc, LocalDate ngayTruc, String maCaTruc, String maBacSi,
                              String hoTen, String trinhDo, String maChuyenKhoa, String maPhongKham) {}

    public List<CurrentDuty> currentDuties() {
        return dutiesAt(LocalDateTime.now());
    }

    List<CurrentDuty> dutiesAt(LocalDateTime now) {
        var today = now.toLocalDate();
        return em.createQuery("""
                select l from LichTruc l join fetch l.caTruc c join fetch l.bacSi b
                join fetch b.chuyenKhoa k where l.ngayTruc between :yesterday and :today
                and c.trangThai=:active and b.trangThai=:working and k.trangThai=:enabled
                order by b.maBacSi
                """, LichTruc.class)
                .setParameter("yesterday", today.minusDays(1)).setParameter("today", today)
                .setParameter("active", CA_DANG_AP_DUNG).setParameter("working", BS_DANG_LAM_VIEC)
                .setParameter("enabled", DM_DANG_SU_DUNG).getResultList().stream()
                .filter(l -> DutyTimes.of(l).contains(now))
                .map(l -> {
                    var b = l.getBacSi();
                    return new CurrentDuty(l.getMaLichTruc(), l.getNgayTruc(), l.getCaTruc().getMaCaTruc(),
                            b.getMaBacSi(), b.getHoTen(), b.getTrinhDo(),
                            b.getChuyenKhoa().getMaChuyenKhoa(), l.getMaPhongKham());
                }).toList();
    }

    public List<BacSi> doctors() {
        return em.createQuery("from BacSi b join fetch b.chuyenKhoa order by b.maBacSi", BacSi.class)
                .getResultList();
    }

    boolean unfinished(BacSi doctor, ChuyenKhoa specialty, LocalDateTime now) {
        String filter = doctor != null ? "l.bacSi=:target" : "l.bacSi.chuyenKhoa=:target";
        return em.createQuery("from LichTruc l join fetch l.caTruc where l.ngayTruc>=:day and " + filter, LichTruc.class)
                .setParameter("day", now.toLocalDate().minusDays(1))
                .setParameter("target", doctor != null ? doctor : specialty)
                .getResultList().stream().anyMatch(l -> now.isBefore(DutyTimes.of(l).end()));
    }

    boolean registered(LichTruc duty) {
        return em.createQuery("select count(r) from LuotDangKy r where r.lichTruc=:duty", Long.class)
                .setParameter("duty", duty).getSingleResult() > 0;
    }

    boolean waiting(CaTruc shift) {
        return em.createQuery("""
                select count(r) from LuotDangKy r where r.lichTruc.caTruc=:shift
                and r.trangThai in (:states)
                """, Long.class).setParameter("shift", shift)
                .setParameter("states", List.of(LUOT_CHO_KHAM, LUOT_DANG_KHAM)).getSingleResult() > 0;
    }

    List<LichTruc> futureOrToday(CaTruc shift, LocalDate today) {
        return em.createQuery("from LichTruc where caTruc=:shift and ngayTruc>=:day", LichTruc.class)
                .setParameter("shift", shift).setParameter("day", today)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
    }

    boolean referenced(CaTruc shift) {
        return em.createQuery("select count(l) from LichTruc l where l.caTruc=:shift", Long.class)
                .setParameter("shift", shift).getSingleResult() > 0;
    }
}
