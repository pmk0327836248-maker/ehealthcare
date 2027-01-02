/**
 * eHealthCare - Màn hình Quầy phát thuốc & Thu ngân (M06a / M06b / M07)
 * Giai đoạn 1–3:
 *  - UC13: Tra cứu phiếu khám đa tiêu chí, hỗ trợ phím tắt F2 & máy quét thẻ USB
 *  - UC14 (M06a -> M07): Xác nhận thanh toán, lưu HoaDon, mở Modal xem trước & in BM5 (A5/K80)
 *  - UC15 (M06b): Xác nhận phát thuốc & trừ kho 1 lần (BR18), Báo đơn bất thường (BR19)
 */
(function () {
    "use strict";

    document.addEventListener("DOMContentLoaded", function () {
        const searchInput = document.getElementById("uc13SearchInput");
        const clearBtn = document.getElementById("uc13ClearBtn");
        const searchForm = document.getElementById("uc13SearchForm");
        const toastEl = document.getElementById("pharmacyToast");
        const workspace = document.getElementById("m06Workspace");

        const btnConfirmPayment = document.getElementById("btnConfirmPayment");
        const btnReprintBm5 = document.getElementById("btnReprintBm5");
        const btnConfirmDispense = document.getElementById("btnConfirmDispense");
        const btnReportAbnormal = document.getElementById("btnReportAbnormal");

        // Modal M07 (BM5)
        const m07Modal = document.getElementById("m07InvoiceModal");
        const m07PrintSheet = document.getElementById("m07PrintSheet");
        const btnM07Print = document.getElementById("btnM07Print");
        const btnM07Close = document.getElementById("btnM07Close");

        // Modal xác nhận phát thuốc (UC15)
        const dispenseModal = document.getElementById("dispenseConfirmModal");
        const btnSubmitDispense = document.getElementById("btnSubmitDispense");

        // Modal báo đơn bất thường (BR19)
        const br19Modal = document.getElementById("br19ReportModal");
        const br19ReasonInput = document.getElementById("br19ReasonInput");
        const br19ValidationError = document.getElementById("br19ValidationError");
        const btnSubmitBr19 = document.getElementById("btnSubmitBr19");

        let toastTimer = null;
        let reloadOnM07Close = false;
        let activeMaPhieu = workspace ? (workspace.getAttribute("data-ma-phieu") || "") : "";
        let activeTuKhoa = workspace ? (workspace.getAttribute("data-tu-khoa") || "") : "";

        // Đọc CSRF token chuẩn Spring Security
        const csrfToken = document.querySelector('meta[name="_csrf"]')?.getAttribute("content");
        const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.getAttribute("content");

        function showToast(message, type) {
            if (!toastEl) return;
            toastEl.textContent = message;
            toastEl.classList.remove("toast-success", "toast-error");
            if (type === "success") toastEl.classList.add("toast-success");
            if (type === "error") toastEl.classList.add("toast-error");
            toastEl.classList.add("visible");
            if (toastTimer) window.clearTimeout(toastTimer);
            toastTimer = window.setTimeout(function () {
                toastEl.classList.remove("visible");
            }, 4500);
        }

        function buildHeaders(isJson) {
            const headers = { "Accept": "application/json" };
            if (isJson) {
                headers["Content-Type"] = "application/json";
            }
            if (csrfToken && csrfHeader) {
                headers[csrfHeader] = csrfToken;
            }
            return headers;
        }

        function reloadCurrentExam(maPhieu) {
            const url = new URL("/pharmacy", window.location.origin);
            if (activeTuKhoa) {
                url.searchParams.set("tuKhoa", activeTuKhoa);
            }
            if (maPhieu) {
                url.searchParams.set("maPhieuKham", maPhieu);
            }
            window.location.href = url.toString();
        }

        function openModal(modalEl) {
            if (modalEl) modalEl.classList.remove("hidden");
        }

        function closeModal(modalEl) {
            if (modalEl) modalEl.classList.add("hidden");
        }

        function setLoading(button, isLoading, loadingText) {
            if (!button) return;
            if (isLoading) {
                button.dataset.origHtml = button.innerHTML;
                button.disabled = true;
                button.textContent = loadingText || "Đang xử lý...";
            } else {
                button.disabled = false;
                if (button.dataset.origHtml) {
                    button.innerHTML = button.dataset.origHtml;
                }
            }
        }

        // Phím tắt F2 & Escape
        document.addEventListener("keydown", function (event) {
            if (event.key === "F2" && searchInput) {
                event.preventDefault();
                searchInput.focus();
                searchInput.select();
            } else if (event.key === "Escape") {
                if (dispenseModal && !dispenseModal.classList.contains("hidden")) {
                    closeModal(dispenseModal);
                } else if (br19Modal && !br19Modal.classList.contains("hidden")) {
                    closeModal(br19Modal);
                } else if (m07Modal && !m07Modal.classList.contains("hidden")) {
                    handleCloseM07();
                }
            }
        });

        // Đóng modal qua nút data-close-modal
        document.querySelectorAll("[data-close-modal]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const targetId = btn.getAttribute("data-close-modal");
                closeModal(document.getElementById(targetId));
            });
        });

        // Xóa nhanh & chuẩn hóa tìm kiếm UC13
        if (clearBtn && searchInput) {
            clearBtn.addEventListener("click", function () {
                searchInput.value = "";
                searchInput.focus();
            });
        }

        if (searchForm && searchInput) {
            searchForm.addEventListener("submit", function () {
                searchInput.value = searchInput.value.trim();
            });
        }

        // =====================================================================
        // M07 (BM5): Đổ dữ liệu Hóa đơn, chuyển khổ giấy A5/K80 & In
        // =====================================================================
        function populateM07Modal(bm5) {
            if (!bm5) return;
            setText("bm5MaHoaDon", bm5.maHoaDon);
            setText("bm5MaPhieuKham", bm5.maPhieuKham);
            setText("bm5NgayThanhToan", bm5.ngayThanhToanText);
            setText("bm5HoTen", bm5.hoTenBenhNhan);
            setText("bm5MaTheTu", bm5.maTheTu ? (bm5.theHetHan ? bm5.maTheTu + " (Hết hạn)" : bm5.maTheTu) : "Không có thẻ");
            setText("bm5ChuyenKhoa", bm5.tenChuyenKhoa);
            setText("bm5BacSi", bm5.tenBacSi);
            setText("bm5ChanDoan", bm5.chanDoan);
            setText("bm5HinhThucBH", bm5.moTaHinhThucBH);

            setText("bm5TienKham", bm5.tienKhamText);
            setText("bm5TienThuoc", bm5.tienThuocText);
            setText("bm5TongChiPhi", bm5.tongChiPhiText);
            setText("bm5CongThucBHLabel", (bm5.congThucBHLabel || "BH chi trả (B)") + ":");
            setText("bm5TienBHChiTra", bm5.tienBHChiTraText);
            setText("bm5ThucThu", bm5.tienBNThucThuText);

            setText("bm5SignPatient", bm5.hoTenBenhNhan || "");
            setText("bm5SignCashier", bm5.tenNhanVienThuNgan || "");

            // Dựng bảng kê chi tiết (hỗ trợ cả nhánh có đơn & nhánh không đơn Alt 1a)
            const tbody = document.getElementById("bm5ItemsBody");
            const noRxNote = document.getElementById("bm5NoRxNote");
            const tienThuocRow = document.getElementById("bm5TienThuocRow");

            if (tbody) {
                tbody.innerHTML = "";
                // Dòng 1: Tiền khám chuyên khoa
                tbody.appendChild(createInvoiceRow(
                    "1",
                    "Khám chuyên khoa (" + (bm5.tenChuyenKhoa || "") + ")",
                    "1 lần",
                    bm5.tienKhamText,
                    bm5.tienKhamText
                ));

                if (bm5.coDonThuoc && Array.isArray(bm5.danhSachThuoc) && bm5.danhSachThuoc.length > 0) {
                    if (noRxNote) noRxNote.classList.add("hidden");
                    if (tienThuocRow) tienThuocRow.classList.remove("hidden");
                    bm5.danhSachThuoc.forEach(function (item, idx) {
                        tbody.appendChild(createInvoiceRow(
                            String(idx + 2),
                            item.tenThuoc || "",
                            (item.tongSoLuong || 0) + " " + (item.donViTinhThuong || ""),
                            item.donGiaText || "",
                            item.thanhTienText || ""
                        ));
                    });
                } else {
                    // Nhánh không có đơn (UC14 Alt 1a): chỉ hiện tiền khám
                    if (noRxNote) noRxNote.classList.remove("hidden");
                    if (tienThuocRow) tienThuocRow.classList.add("hidden");
                }
            }

            // Tiêu đề phụ & nút đóng đúng quy tắc M07
            const subtitle = document.getElementById("m07ModalSubtitle");
            if (subtitle) {
                if (bm5.inLai) {
                    subtitle.textContent = "Chế độ In lại hóa đơn BM5 — Mã HĐ: " + bm5.maHoaDon;
                } else if (bm5.coDonThuoc) {
                    subtitle.textContent = "Đã lưu hóa đơn " + bm5.maHoaDon + " — Đóng cửa sổ này để chuyển sang M06b phát thuốc.";
                } else {
                    subtitle.textContent = "Đã lưu hóa đơn " + bm5.maHoaDon + " (Phiếu không kê đơn thuốc — Alt 1a).";
                }
            }

            if (btnM07Close) {
                btnM07Close.textContent = bm5.nutDongText || ((!bm5.inLai && bm5.moKhoaPhatThuoc)
                    ? "Đóng & Mở khóa phát thuốc"
                    : "Đóng");
            }
        }

        function createInvoiceRow(stt, desc, qty, price, total) {
            const tr = document.createElement("tr");
            const td1 = document.createElement("td");
            td1.className = "col-center";
            td1.textContent = stt;

            const td2 = document.createElement("td");
            td2.textContent = desc;

            const td3 = document.createElement("td");
            td3.className = "col-center";
            td3.textContent = qty;

            const td4 = document.createElement("td");
            td4.className = "col-right";
            td4.textContent = price;

            const td5 = document.createElement("td");
            td5.className = "col-right";
            td5.textContent = total;

            tr.append(td1, td2, td3, td4, td5);
            return tr;
        }

        function setText(id, val) {
            const el = document.getElementById(id);
            if (el) el.textContent = val || "--";
        }

        function handleCloseM07() {
            closeModal(m07Modal);
            if (reloadOnM07Close && activeMaPhieu) {
                reloadCurrentExam(activeMaPhieu);
            }
        }

        // Chuyển khổ giấy A5 / K80 trong M07
        document.querySelectorAll(".paper-switch-btn").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const paper = btn.getAttribute("data-paper");
                document.querySelectorAll(".paper-switch-btn").forEach(function (b) {
                    b.classList.toggle("active", b === btn);
                });
                if (m07PrintSheet) {
                    m07PrintSheet.classList.remove("print-page-a5", "print-page-k80");
                    m07PrintSheet.classList.add(paper === "k80" ? "print-page-k80" : "print-page-a5");
                }
            });
        });

        // In BM5 chuẩn style-print.css (cô lập modal bằng body.printing-modal)
        if (btnM07Print) {
            btnM07Print.addEventListener("click", function () {
                document.body.classList.add("printing-modal");
                window.print();
            });
        }
        window.addEventListener("afterprint", function () {
            document.body.classList.remove("printing-modal");
        });

        if (btnM07Close) {
            btnM07Close.addEventListener("click", handleCloseM07);
        }

        // =====================================================================
        // UC14: XÁC NHẬN THANH TOÁN & MỞ M07 (BM5)
        // =====================================================================
        if (btnConfirmPayment) {
            btnConfirmPayment.addEventListener("click", async function () {
                if (btnConfirmPayment.disabled) return;
                const maPhieu = btnConfirmPayment.getAttribute("data-ma-phieu");
                if (!maPhieu) return;

                setLoading(btnConfirmPayment, true, "Đang lưu hóa đơn...");
                try {
                    const resp = await fetch("/pharmacy/api/thanh-toan", {
                        method: "POST",
                        headers: buildHeaders(true),
                        body: JSON.stringify({ maPhieuKham: maPhieu })
                    });
                    const data = await resp.json().catch(function () { return null; });
                    if (!resp.ok || !data || !data.thanhCong) {
                        showToast((data && data.thongBao) || "Không thể xác nhận thanh toán.", "error");
                        setLoading(btnConfirmPayment, false);
                        return;
                    }

                    activeMaPhieu = maPhieu;
                    reloadOnM07Close = true;
                    showToast(data.thongBao || "Thanh toán thành công.", "success");
                    populateM07Modal(data.hoaDonBm5);
                    openModal(m07Modal);
                } catch (err) {
                    showToast("Lỗi kết nối máy chủ khi xác nhận thanh toán.", "error");
                    setLoading(btnConfirmPayment, false);
                }
            });
        }

        // =====================================================================
        // M07 (IN LẠI HÓA ĐƠN BM5 TỪ M06b / HOÀN TẤT)
        // =====================================================================
        if (btnReprintBm5) {
            btnReprintBm5.addEventListener("click", async function () {
                const maPhieu = btnReprintBm5.getAttribute("data-ma-phieu");
                if (!maPhieu) return;

                setLoading(btnReprintBm5, true, "Đang tải hóa đơn BM5...");
                try {
                    const resp = await fetch("/pharmacy/api/hoa-don/" + encodeURIComponent(maPhieu), {
                        method: "GET",
                        headers: buildHeaders(false)
                    });
                    const data = await resp.json().catch(function () { return null; });
                    setLoading(btnReprintBm5, false);

                    if (!resp.ok || !data || !data.thanhCong || !data.hoaDonBm5) {
                        showToast((data && data.thongBao) || "Không tải được dữ liệu hóa đơn BM5.", "error");
                        return;
                    }

                    reloadOnM07Close = false;
                    populateM07Modal(data.hoaDonBm5);
                    openModal(m07Modal);
                } catch (err) {
                    setLoading(btnReprintBm5, false);
                    showToast("Lỗi kết nối khi tải hóa đơn BM5.", "error");
                }
            });
        }

        // =====================================================================
        // UC15 (M06b): XÁC NHẬN PHÁT THUỐC & TRỪ TỒN KHO 1 LẦN (BR18)
        // =====================================================================
        if (btnConfirmDispense) {
            btnConfirmDispense.addEventListener("click", function () {
                if (btnConfirmDispense.disabled) return;
                const maPhieu = btnConfirmDispense.getAttribute("data-ma-phieu");
                const hoTen = btnConfirmDispense.getAttribute("data-ho-ten");

                setText("dispenseExamCode", maPhieu);
                setText("dispensePatientName", hoTen);

                const listEl = document.getElementById("dispenseSummaryList");
                if (listEl) {
                    listEl.innerHTML = "";
                    document.querySelectorAll(".drug-item-card").forEach(function (card) {
                        const name = card.getAttribute("data-drug-name") || "";
                        const qty = card.getAttribute("data-drug-qty") || "0";
                        const unit = card.getAttribute("data-drug-unit") || "";
                        const stock = card.getAttribute("data-drug-stock") || "0";
                        const li = document.createElement("li");
                        li.textContent = name + " — Phát: " + qty + " " + unit + " (Tồn hiện tại: " + stock + ")";
                        listEl.appendChild(li);
                    });
                }

                openModal(dispenseModal);
            });
        }

        if (btnSubmitDispense) {
            btnSubmitDispense.addEventListener("click", async function () {
                const maPhieu = btnConfirmDispense ? btnConfirmDispense.getAttribute("data-ma-phieu") : activeMaPhieu;
                if (!maPhieu) return;

                setLoading(btnSubmitDispense, true, "Đang trừ kho...");
                try {
                    const resp = await fetch("/pharmacy/api/phat-thuoc", {
                        method: "POST",
                        headers: buildHeaders(true),
                        body: JSON.stringify({ maPhieuKham: maPhieu })
                    });
                    const data = await resp.json().catch(function () { return null; });
                    if (!resp.ok || !data || !data.thanhCong) {
                        setLoading(btnSubmitDispense, false);
                        closeModal(dispenseModal);
                        showToast((data && data.thongBao) || "Không thể xác nhận phát thuốc.", "error");
                        return;
                    }

                    closeModal(dispenseModal);
                    showToast(data.thongBao || "Đã cấp phát thuốc và trừ kho thành công.", "success");
                    window.setTimeout(function () {
                        reloadCurrentExam(maPhieu);
                    }, 750);
                } catch (err) {
                    setLoading(btnSubmitDispense, false);
                    showToast("Lỗi kết nối máy chủ khi xác nhận phát thuốc.", "error");
                }
            });
        }

        // =====================================================================
        // UC15 (BR19): BÁO ĐƠN THUỐC BẤT THƯỜNG -> TẠM DỪNG XÁC NHẬN
        // =====================================================================
        if (btnReportAbnormal) {
            btnReportAbnormal.addEventListener("click", function () {
                if (btnReportAbnormal.disabled) return;
                if (br19ReasonInput) br19ReasonInput.value = "";
                if (br19ValidationError) {
                    br19ValidationError.textContent = "";
                    br19ValidationError.classList.add("hidden");
                }
                openModal(br19Modal);
                if (br19ReasonInput) br19ReasonInput.focus();
            });
        }

        document.querySelectorAll(".quick-reason-chip").forEach(function (chip) {
            chip.addEventListener("click", function () {
                const reason = chip.getAttribute("data-reason") || "";
                if (br19ReasonInput) {
                    br19ReasonInput.value = reason;
                    br19ReasonInput.focus();
                }
                if (br19ValidationError) br19ValidationError.classList.add("hidden");
            });
        });

        if (btnSubmitBr19) {
            btnSubmitBr19.addEventListener("click", async function () {
                const maPhieu = btnReportAbnormal ? btnReportAbnormal.getAttribute("data-ma-phieu") : activeMaPhieu;
                const lyDo = br19ReasonInput ? br19ReasonInput.value.trim() : "";

                if (!lyDo) {
                    if (br19ValidationError) {
                        br19ValidationError.textContent = "Bắt buộc nhập lý do bất thường trước khi xác nhận (BR19).";
                        br19ValidationError.classList.remove("hidden");
                    }
                    if (br19ReasonInput) br19ReasonInput.focus();
                    return;
                }

                setLoading(btnSubmitBr19, true, "Đang ghi nhận...");
                try {
                    const resp = await fetch("/pharmacy/api/bao-bat-thuong", {
                        method: "POST",
                        headers: buildHeaders(true),
                        body: JSON.stringify({
                            maPhieuKham: maPhieu,
                            lyDoBatThuong: lyDo
                        })
                    });
                    const data = await resp.json().catch(function () { return null; });
                    if (!resp.ok || !data || !data.thanhCong) {
                        setLoading(btnSubmitBr19, false);
                        if (br19ValidationError) {
                            br19ValidationError.textContent = (data && data.thongBao) || "Không thể báo đơn bất thường.";
                            br19ValidationError.classList.remove("hidden");
                        }
                        return;
                    }

                    closeModal(br19Modal);
                    showToast(data.thongBao || "Đã chuyển đơn sang Tạm dừng xác nhận (BR19).", "success");
                    window.setTimeout(function () {
                        reloadCurrentExam(maPhieu);
                    }, 750);
                } catch (err) {
                    setLoading(btnSubmitBr19, false);
                    showToast("Lỗi kết nối máy chủ khi báo đơn bất thường.", "error");
                }
            });
        }
    });
})();
