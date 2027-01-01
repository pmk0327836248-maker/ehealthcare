package com.ehealthcare.ehealthcare.service.pharmacy;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiPhiTamTinhDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiTietThuocViewDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaTraCuuDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamLookupItemDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamQuayThuocDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamQuayThuocDto.TrangThaiManHinh;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.ChiTietDonThuoc;
import com.ehealthcare.ehealthcare.entity.HoaDon;
import com.ehealthcare.ehealthcare.entity.LoaiBaoHiem;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.entity.Thuoc;
import com.ehealthcare.ehealthcare.repository.ChiTietDonThuocRepository;
import com.ehealthcare.ehealthcare.repository.HoaDonRepository;
import com.ehealthcare.ehealthcare.repository.LoaiBaoHiemRepository;
import com.ehealthcare.ehealthcare.repository.PhieuKhamRepository;
import com.ehealthcare.ehealthcare.repository.TheBaoHiemRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ Quầy phát thuốc &amp; Thu ngân — Giai đoạn 1: UC13 (Tra cứu phiếu khám bệnh).
 */
@Service
public class QuayThuocService {

    private static final int MAX_SEARCH_RESULTS = 30;
    private static final int MAX_PENDING_SHORTCUTS = 8;

    private final PhieuKhamRepository phieuKhamRepository;
    private final ChiTietDonThuocRepository chiTietDonThuocRepository;
    private final HoaDonRepository hoaDonRepository;
    private final TheBaoHiemRepository theBaoHiemRepository;
    private final LoaiBaoHiemRepository loaiBaoHiemRepository;

    public QuayThuocService(
            PhieuKhamRepository phieuKhamRepository,
            ChiTietDonThuocRepository chiTietDonThuocRepository,
            HoaDonRepository hoaDonRepository,
            TheBaoHiemRepository theBaoHiemRepository,
            LoaiBaoHiemRepository loaiBaoHiemRepository) {
        this.phieuKhamRepository = phieuKhamRepository;
        this.chiTietDonThuocRepository = chiTietDonThuocRepository;
        this.hoaDonRepository = hoaDonRepository;
        this.theBaoHiemRepository = theBaoHiemRepository;
        this.loaiBaoHiemRepository = loaiBaoHiemRepository;
    }

    /**
     * UC13: Tra cứu phiếu khám theo từ khóa đa tiêu chí (Mã phiếu / Mã thẻ BH / Họ tên / SĐT)
     * và/hoặc chọn trực tiếp một {@code maPhieuKham} cụ thể.
     */
    @Transactional(readOnly = true)
    public KetQuaTraCuuDto traCuuPhieuKham(String tuKhoaRaw, String maPhieuKhamChon) {
        KetQuaTraCuuDto ketQua = new KetQuaTraCuuDto();
        String tuKhoa = (tuKhoaRaw == null) ? "" : tuKhoaRaw.trim();
        String maChon = (maPhieuKhamChon == null) ? "" : maPhieuKhamChon.trim();
        ketQua.setTuKhoa(tuKhoa);

        if (tuKhoa.isEmpty() && !maChon.isEmpty()) {
            ketQua.setDaTimKiem(true);
            Optional<PhieuKham> exact = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(maChon);
            if (exact.isEmpty()) {
                ketQua.setTimThay(false);
                ketQua.setThongBaoLoi("Không tìm thấy phiếu khám có mã \"" + maChon + "\" (UC13-2a).");
                return ketQua;
            }
            PhieuKham pk = exact.get();
            ketQua.setTuKhoa(pk.getMaPhieuKham());
            ketQua.setTimThay(true);
            ketQua.setDanhSachKetQua(buildLookupSummaryList(List.of(pk)));
            ketQua.setPhieuKhamDangChon(buildChiTietPhieuKham(pk));
            return ketQua;
        }

        if (tuKhoa.isEmpty()) {
            ketQua.setDaTimKiem(false);
            ketQua.setTimThay(false);
            return ketQua;
        }

        ketQua.setDaTimKiem(true);

        Optional<PhieuKham> exactByCode = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(tuKhoa);
        if (exactByCode.isPresent() && maChon.isEmpty()) {
            PhieuKham pk = exactByCode.get();
            ketQua.setTimThay(true);
            ketQua.setDanhSachKetQua(buildLookupSummaryList(List.of(pk)));
            ketQua.setPhieuKhamDangChon(buildChiTietPhieuKham(pk));
            return ketQua;
        }

        List<PhieuKham> matches = phieuKhamRepository.searchForPharmacy(tuKhoa, PageRequest.of(0, MAX_SEARCH_RESULTS));
        if (matches.isEmpty()) {
            ketQua.setTimThay(false);
            ketQua.setThongBaoLoi("Không tìm thấy phiếu khám nào phù hợp với từ khóa \"" + tuKhoa
                    + "\". Vui lòng kiểm tra lại Mã phiếu, Mã thẻ BH, Họ tên hoặc SĐT (UC13-2a).");
            return ketQua;
        }

        ketQua.setTimThay(true);
        List<PhieuKhamLookupItemDto> summaries = buildLookupSummaryList(matches);
        ketQua.setDanhSachKetQua(summaries);

        PhieuKham selected = selectTargetPhieuKham(matches, summaries, maChon);
        ketQua.setPhieuKhamDangChon(buildChiTietPhieuKham(selected));
        return ketQua;
    }

    /**
     * Lấy nhanh các phiếu khám gần nhất đang chờ thanh toán hoặc chờ phát thuốc để NV quầy chọn nhanh.
     */
    @Transactional(readOnly = true)
    public List<PhieuKhamLookupItemDto> layDanhSachChoXuLyGanNhat() {
        List<String> activeStates = List.of(
                AppConstants.TrangThaiDon.CHO_THANH_TOAN,
                AppConstants.TrangThaiDon.CHO_PHAT_THUOC,
                AppConstants.TrangThaiDon.KHONG_CO_DON,
                AppConstants.TrangThaiDon.TAM_DUNG_XAC_NHAN
        );
        List<PhieuKham> recent = phieuKhamRepository.findRecentByTrangThaiDonIn(
                activeStates, PageRequest.of(0, MAX_PENDING_SHORTCUTS));

        List<PhieuKhamLookupItemDto> items = buildLookupSummaryList(recent);
        return items.stream()
                .filter(i -> !(i.isDaThanhToan() && AppConstants.TrangThaiDon.KHONG_CO_DON.equals(i.getTrangThaiDon())))
                .collect(Collectors.toList());
    }

    /**
     * Nạp chi tiết 01 phiếu khám cho màn hình M06a / M06b (gồm chi tiết thuốc, đơn giá và tính tạm QĐ1/NFR05).
     */
    @Transactional(readOnly = true)
    public PhieuKhamQuayThuocDto buildChiTietPhieuKham(PhieuKham pk) {
        PhieuKhamQuayThuocDto dto = new PhieuKhamQuayThuocDto();
        BenhNhan bn = pk.getBenhNhan();

        dto.setMaPhieuKham(pk.getMaPhieuKham());
        dto.setNgayGioKham(pk.getNgayGioKham());
        dto.setMaBenhNhan(bn.getMaBenhNhan());
        dto.setHoTenBenhNhan(bn.getHoTen());
        dto.setSdtBenhNhan(bn.getSdtBenhNhan());

        if (pk.getChuyenKhoa() != null) {
            dto.setMaChuyenKhoa(pk.getChuyenKhoa().getMaChuyenKhoa());
            dto.setTenChuyenKhoa(pk.getChuyenKhoa().getTenChuyenKhoa());
        }
        if (pk.getBacSi() != null) {
            String trinhDo = pk.getBacSi().getTrinhDo();
            String hoTenBs = pk.getBacSi().getHoTen();
            dto.setTenBacSi((trinhDo != null && !trinhDo.isBlank()) ? (trinhDo + " " + hoTenBs) : hoTenBs);
        }

        dto.setTrieuChung(pk.getTrieuChung());
        dto.setChanDoan(pk.getChanDoan());
        dto.setTrangThaiDon(pk.getTrangThaiDon());
        dto.setLyDoBatThuong(pk.getLyDoBatThuong());
        dto.setThoiGianPhatThuoc(pk.getThoiGianPhatThuoc());
        if (pk.getNhanVienPhatThuoc() != null) {
            dto.setTenNhanVienPhatThuoc(pk.getNhanVienPhatThuoc().getHoTen());
        }

        // 1. Tra cứu thẻ bảo hiểm ưu tiên thẻ đang hiệu lực (FR09, QĐ1)
        List<TheBaoHiem> theList = theBaoHiemRepository.findByMaBenhNhanPrioritizingActive(
                bn.getMaBenhNhan(), AppConstants.TrangThaiTheBH.DANG_HIEU_LUC);
        TheBaoHiem activeCard = theList.isEmpty() ? null : theList.get(0);
        LoaiBaoHiem loaiBH = resolveLoaiBaoHiem(activeCard);

        if (activeCard != null) {
            dto.setMaTheTu(activeCard.getMaTheTu());
            dto.setTrangThaiTheBH(activeCard.getTrangThai());
            boolean expired = !AppConstants.TrangThaiTheBH.DANG_HIEU_LUC.equals(activeCard.getTrangThai())
                    || (activeCard.getNgayHetHan() != null && activeCard.getNgayHetHan().isBefore(LocalDate.now()));
            dto.setTheHetHan(expired);
        }

        // 2. Nạp chi tiết đơn thuốc & đơn giá đóng băng (BR09, FR31, FR36, FR37)
        List<ChiTietDonThuoc> rawItems = chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc(pk.getMaPhieuKham());
        boolean coDonThuoc = !AppConstants.TrangThaiDon.KHONG_CO_DON.equals(pk.getTrangThaiDon()) && !rawItems.isEmpty();
        dto.setCoDonThuoc(coDonThuoc);

        List<ChiTietThuocViewDto> drugDtos = new ArrayList<>();
        List<String> sumParts = new ArrayList<>();
        BigDecimal tongTienThuoc = BigDecimal.ZERO;
        boolean thieuDonGiaThuoc = false;
        boolean thieuTonKhoBatKy = false;

        int stt = 1;
        for (ChiTietDonThuoc ct : rawItems) {
            ChiTietThuocViewDto itemDto = mapChiTietThuoc(stt++, ct);
            drugDtos.add(itemDto);

            if (itemDto.isThieuDonGia()) {
                thieuDonGiaThuoc = true;
            } else {
                tongTienThuoc = tongTienThuoc.add(itemDto.getThanhTien());
                sumParts.add(CurrencyFormatUtils.formatNumber(itemDto.getThanhTien()));
            }
            if (!itemDto.isDuTonKho()) {
                thieuTonKhoBatKy = true;
            }
        }
        dto.setDanhSachThuoc(drugDtos);
        dto.setThieuTonKhoBatKy(thieuTonKhoBatKy);

        if (coDonThuoc && !thieuDonGiaThuoc && !sumParts.isEmpty()) {
            if (sumParts.size() == 1) {
                dto.setBieuThucTongTienThuoc(CurrencyFormatUtils.formatVnd(tongTienThuoc));
            } else {
                dto.setBieuThucTongTienThuoc(
                        String.join(" + ", sumParts) + " = " + CurrencyFormatUtils.formatVnd(tongTienThuoc));
            }
        } else if (!coDonThuoc) {
            dto.setBieuThucTongTienThuoc("0 VNĐ (Phiếu khám không kê đơn thuốc)");
        }

        // 3. Kiểm tra Hóa đơn hiện có & tính chi phí (QĐ1, BR08, BR11-15, NFR05)
        Optional<HoaDon> hoaDonOpt = hoaDonRepository.findDetailByMaPhieuKham(pk.getMaPhieuKham());
        boolean daThanhToan = hoaDonOpt.isPresent()
                && AppConstants.TrangThaiHoaDon.DA_THANH_TOAN.equals(hoaDonOpt.get().getTrangThai());
        dto.setDaThanhToan(daThanhToan);

        ChiPhiTamTinhDto chiPhi;
        if (daThanhToan) {
            chiPhi = buildChiPhiTuHoaDonDaThanhToan(hoaDonOpt.get());
        } else {
            BigDecimal tienKham = pk.getDonGiaKhamTaiThoiDiem();
            boolean thieuDonGiaKham = (tienKham == null || tienKham.compareTo(BigDecimal.ZERO) < 0);
            chiPhi = tinhChiPhiTamTinh(
                    tienKham,
                    coDonThuoc ? tongTienThuoc : BigDecimal.ZERO,
                    loaiBH,
                    thieuDonGiaKham,
                    thieuDonGiaThuoc
            );
        }
        dto.setChiPhi(chiPhi);

        // 4. Xác định trạng thái điều phối khung M06a / M06b theo Flowchart 5a (Bước 2) & BR10 / BR19
        applyScreenStateRouting(dto);
        return dto;
    }

    /**
     * Công thức tính viện phí chuẩn QĐ1 + BR11–BR15 + NFR05 (dùng chung cho tạm tính UC13 và lập hóa đơn UC14).
     */
    public ChiPhiTamTinhDto tinhChiPhiTamTinh(
            BigDecimal tienKham,
            BigDecimal tienThuoc,
            LoaiBaoHiem loaiBH,
            boolean thieuDonGiaKham,
            boolean thieuDonGiaThuoc) {

        ChiPhiTamTinhDto dto = new ChiPhiTamTinhDto();
        dto.setDaThanhToan(false);

        if (loaiBH != null) {
            dto.setMaLoaiBH(loaiBH.getMaLoaiBH());
            dto.setTenLoaiBH(loaiBH.getTenLoaiBH());
            dto.setTyLeChiTra(loaiBH.getTyLeChiTra() != null ? loaiBH.getTyLeChiTra() : BigDecimal.ZERO);
            dto.setMucToiDa(loaiBH.getMucToiDa() != null ? loaiBH.getMucToiDa() : BigDecimal.ZERO);
        } else {
            dto.setMaLoaiBH(AppConstants.MaLoaiBH.KHONG_BH);
            dto.setTenLoaiBH("Không bảo hiểm");
            dto.setTyLeChiTra(BigDecimal.ZERO);
            dto.setMucToiDa(BigDecimal.ZERO);
        }

        if (thieuDonGiaKham || thieuDonGiaThuoc) {
            dto.setThieuDonGia(true);
            if (thieuDonGiaKham && thieuDonGiaThuoc) {
                dto.setLyDoThieuDonGia("Thiếu đơn giá chuyên khoa và đơn giá thuốc — không thể xuất hóa đơn (UC14-1b).");
            } else if (thieuDonGiaKham) {
                dto.setLyDoThieuDonGia("Thiếu dữ liệu đơn giá khám chuyên khoa — vui lòng báo Nhân viên quản lý kiểm tra (UC14-1b).");
            } else {
                dto.setLyDoThieuDonGia("Thiếu dữ liệu đơn giá của một số thuốc trong đơn — vui lòng báo Nhân viên quản lý kiểm tra (UC14-1b).");
            }
        }

        BigDecimal safeTienKham = (tienKham == null || tienKham.compareTo(BigDecimal.ZERO) < 0)
                ? BigDecimal.ZERO : tienKham.setScale(0, RoundingMode.HALF_UP);
        BigDecimal safeTienThuoc = (tienThuoc == null || tienThuoc.compareTo(BigDecimal.ZERO) < 0)
                ? BigDecimal.ZERO : tienThuoc.setScale(0, RoundingMode.HALF_UP);

        BigDecimal tongChiPhi = safeTienKham.add(safeTienThuoc);

        // NFR05: Tính trung gian thập phân tuyệt đối (không làm tròn trước khi áp trần)
        BigDecimal rawBh = tongChiPhi.multiply(dto.getTyLeChiTra()).movePointLeft(2);
        BigDecimal cappedBh = rawBh.min(dto.getMucToiDa()).min(tongChiPhi).max(BigDecimal.ZERO);
        BigDecimal tienBHChiTra = cappedBh.setScale(0, RoundingMode.HALF_UP);
        BigDecimal tienBNThucThu = tongChiPhi.subtract(tienBHChiTra);

        dto.setTienKham(safeTienKham);
        dto.setTienThuoc(safeTienThuoc);
        dto.setTongChiPhi(tongChiPhi);
        dto.setTienBHChiTra(tienBHChiTra);
        dto.setTienBNThucThu(tienBNThucThu);

        return dto;
    }

    private ChiPhiTamTinhDto buildChiPhiTuHoaDonDaThanhToan(HoaDon hd) {
        ChiPhiTamTinhDto dto = new ChiPhiTamTinhDto();
        dto.setDaThanhToan(true);
        dto.setMaHoaDon(hd.getMaHoaDon());
        dto.setNgayThanhToan(hd.getNgayThanhToan());
        if (hd.getNhanVienThuNgan() != null) {
            dto.setTenThuNgan(hd.getNhanVienThuNgan().getHoTen());
        }
        dto.setTienKham(hd.getTienKham());
        dto.setTienThuoc(hd.getTienThuoc());
        dto.setTongChiPhi(hd.getTongChiPhi());

        if (hd.getLoaiBaoHiem() != null) {
            dto.setMaLoaiBH(hd.getLoaiBaoHiem().getMaLoaiBH());
            dto.setTenLoaiBH(hd.getLoaiBaoHiem().getTenLoaiBH());
        }
        dto.setTyLeChiTra(hd.getTyLeChiTraApDung());
        dto.setMucToiDa(hd.getMucToiDaApDung());
        dto.setTienBHChiTra(hd.getTienBHChiTra());
        dto.setTienBNThucThu(hd.getTienBNThucThu());
        dto.setThieuDonGia(false);
        return dto;
    }

    private void applyScreenStateRouting(PhieuKhamQuayThuocDto dto) {
        String trangThaiDon = dto.getTrangThaiDon();
        boolean daTT = dto.isDaThanhToan();
        boolean coDon = dto.isCoDonThuoc();

        if (AppConstants.TrangThaiDon.TAM_DUNG_XAC_NHAN.equals(trangThaiDon)) {
            dto.setTrangThaiManHinh(TrangThaiManHinh.TAM_DUNG_BR19);
            dto.setTamDungBatThuong(true);
            dto.setChoPhepThanhToan(!daTT && !dto.getChiPhi().isThieuDonGia());
            dto.setChoPhepPhatThuoc(false);
            dto.setDangKhoaPhatThuoc(true);
            dto.setDaHoanTat(false);
            dto.setCanhBaoTrangThai("Đơn thuốc đang ở trạng thái 'Tạm dừng xác nhận' (BR19). "
                    + "Vui lòng liên hệ bác sĩ lập đơn xác nhận lại trước khi cấp phát.");
            return;
        }

        if (!daTT) {
            dto.setTrangThaiManHinh(TrangThaiManHinh.M06A_CHO_THANH_TOAN);
            dto.setChoPhepThanhToan(!dto.getChiPhi().isThieuDonGia());
            dto.setChoPhepPhatThuoc(false);
            dto.setDangKhoaPhatThuoc(true);
            dto.setTamDungBatThuong(false);
            dto.setDaHoanTat(false);
            if (dto.getChiPhi().isThieuDonGia()) {
                dto.setCanhBaoTrangThai(dto.getChiPhi().getLyDoThieuDonGia());
            }
            return;
        }

        if (coDon && AppConstants.TrangThaiDon.CHO_PHAT_THUOC.equals(trangThaiDon)) {
            dto.setTrangThaiManHinh(TrangThaiManHinh.M06B_CHO_PHAT_THUOC);
            dto.setChoPhepThanhToan(false);
            dto.setChoPhepPhatThuoc(true);
            dto.setDangKhoaPhatThuoc(false);
            dto.setTamDungBatThuong(false);
            dto.setDaHoanTat(false);
            if (dto.isThieuTonKhoBatKy()) {
                dto.setCanhBaoTrangThai("Cảnh báo tồn kho (UC15-3a): Có thuốc trong đơn không đủ số lượng tồn kho để cấp phát.");
            }
            return;
        }

        dto.setTrangThaiManHinh(TrangThaiManHinh.DA_HOAN_TAT);
        dto.setChoPhepThanhToan(false);
        dto.setChoPhepPhatThuoc(false);
        dto.setDangKhoaPhatThuoc(true);
        dto.setTamDungBatThuong(false);
        dto.setDaHoanTat(true);
        dto.setCanhBaoTrangThai("Phiếu khám này đã hoàn tất quy trình thanh toán"
                + (coDon ? " và cấp phát thuốc" : " (không có đơn thuốc)")
                + " trước đó (UC13-2a).");
    }

    private ChiTietThuocViewDto mapChiTietThuoc(int stt, ChiTietDonThuoc ct) {
        ChiTietThuocViewDto item = new ChiTietThuocViewDto();
        Thuoc thuoc = ct.getThuoc();

        item.setStt(stt);
        item.setMaCTDonThuoc(ct.getMaCTDonThuoc());
        item.setMaThuoc(thuoc.getMaThuoc());
        item.setTenThuoc(thuoc.getTenThuoc());
        item.setDonViTinh(thuoc.getDonViTinh());
        item.setTongSoLuong(ct.getTongSoLuong());

        item.setLieuSang(ct.getLieuSang());
        item.setLieuTrua(ct.getLieuTrua());
        item.setLieuChieu(ct.getLieuChieu());
        item.setLieuToi(ct.getLieuToi());
        item.setThoiDiemUong(ct.getThoiDiemUong());

        BigDecimal donGia = ct.getDonGiaTaiThoiDiem();
        if (donGia == null || donGia.compareTo(BigDecimal.ZERO) < 0 || ct.getTongSoLuong() == null) {
            item.setThieuDonGia(true);
            item.setDonGiaTaiThoiDiem(null);
            item.setThanhTien(BigDecimal.ZERO);
        } else {
            item.setThieuDonGia(false);
            item.setDonGiaTaiThoiDiem(donGia);
            item.setThanhTien(donGia.multiply(BigDecimal.valueOf(ct.getTongSoLuong())));
        }

        int tonKho = (thuoc.getSoLuongTon() == null) ? 0 : thuoc.getSoLuongTon();
        int slKe = (ct.getTongSoLuong() == null) ? 0 : ct.getTongSoLuong();
        item.setSoLuongTon(tonKho);
        item.setDuTonKho(tonKho >= slKe);

        if (tonKho <= AppConstants.NguongTonKho.HET_HANG) {
            item.setTrangThaiTonKho("HET_HANG");
        } else if (tonKho < slKe) {
            item.setTrangThaiTonKho("THIEU_KHO");
        } else if (tonKho <= AppConstants.NguongTonKho.SAP_HET_TOI_DA) {
            item.setTrangThaiTonKho("SAP_HET");
        } else {
            item.setTrangThaiTonKho("BINH_THUONG");
        }

        return item;
    }

    private LoaiBaoHiem resolveLoaiBaoHiem(TheBaoHiem activeCard) {
        if (activeCard != null && activeCard.getLoaiBaoHiem() != null) {
            return activeCard.getLoaiBaoHiem();
        }
        return loaiBaoHiemRepository.findById(AppConstants.MaLoaiBH.KHONG_BH).orElse(null);
    }

    private List<PhieuKhamLookupItemDto> buildLookupSummaryList(List<PhieuKham> phieuKhams) {
        if (phieuKhams.isEmpty()) {
            return List.of();
        }

        List<String> maPkList = phieuKhams.stream()
                .map(PhieuKham::getMaPhieuKham)
                .collect(Collectors.toList());
        Set<String> maBnSet = phieuKhams.stream()
                .map(pk -> pk.getBenhNhan().getMaBenhNhan())
                .collect(Collectors.toSet());

        Map<String, HoaDon> hoaDonByPk = new HashMap<>();
        for (HoaDon hd : hoaDonRepository.findByMaPhieuKhamIn(maPkList)) {
            hoaDonByPk.put(hd.getPhieuKham().getMaPhieuKham(), hd);
        }

        Map<String, String> maTheByBn = new HashMap<>();
        for (TheBaoHiem tbh : theBaoHiemRepository.findByMaBenhNhanInPrioritizingActive(
                maBnSet, AppConstants.TrangThaiTheBH.DANG_HIEU_LUC)) {
            maTheByBn.putIfAbsent(tbh.getBenhNhan().getMaBenhNhan(), tbh.getMaTheTu());
        }

        List<PhieuKhamLookupItemDto> list = new ArrayList<>(phieuKhams.size());
        for (PhieuKham pk : phieuKhams) {
            PhieuKhamLookupItemDto item = new PhieuKhamLookupItemDto();
            item.setMaPhieuKham(pk.getMaPhieuKham());
            item.setNgayGioKham(pk.getNgayGioKham());
            item.setHoTenBenhNhan(pk.getBenhNhan().getHoTen());
            item.setSdtBenhNhan(pk.getBenhNhan().getSdtBenhNhan());
            item.setMaTheTu(maTheByBn.getOrDefault(pk.getBenhNhan().getMaBenhNhan(), ""));
            item.setTenChuyenKhoa(pk.getChuyenKhoa() != null ? pk.getChuyenKhoa().getTenChuyenKhoa() : "");
            item.setChanDoan(pk.getChanDoan());
            item.setTrangThaiDon(pk.getTrangThaiDon());

            HoaDon hd = hoaDonByPk.get(pk.getMaPhieuKham());
            boolean paid = hd != null && AppConstants.TrangThaiHoaDon.DA_THANH_TOAN.equals(hd.getTrangThai());
            item.setDaThanhToan(paid);
            item.setTrangThaiThanhToan(paid
                    ? AppConstants.TrangThaiHoaDon.DA_THANH_TOAN
                    : AppConstants.TrangThaiHoaDon.CHUA_THANH_TOAN);
            list.add(item);
        }
        return list;
    }

    private PhieuKham selectTargetPhieuKham(
            List<PhieuKham> matches,
            List<PhieuKhamLookupItemDto> summaries,
            String maChon) {

        if (!maChon.isEmpty()) {
            for (PhieuKham pk : matches) {
                if (pk.getMaPhieuKham().equalsIgnoreCase(maChon)) {
                    return pk;
                }
            }
        }

        for (int i = 0; i < matches.size(); i++) {
            PhieuKhamLookupItemDto s = summaries.get(i);
            boolean pendingPayment = !s.isDaThanhToan();
            boolean pendingDispense = s.isDaThanhToan()
                    && AppConstants.TrangThaiDon.CHO_PHAT_THUOC.equals(s.getTrangThaiDon());
            if (pendingPayment || pendingDispense) {
                return matches.get(i);
            }
        }

        return matches.get(0);
    }
}
