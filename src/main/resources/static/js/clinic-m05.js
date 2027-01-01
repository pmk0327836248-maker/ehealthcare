/**
 * Bộ điều khiển phía trình duyệt cho Phòng khám Bác sĩ M05a & Lịch sử khám M05b (UC09–UC12).
 * Khớp 100% đường dẫn /clinic/api/** và tên trường Entity của repo chính.
 * (Thành viên 2 phụ trách).
 */
(function () {
    'use strict';

    let workspace = window.INITIAL_CLINIC_WORKSPACE || null;
    let prescriptionRows = [];
    let selectedMedicineCandidate = null;
    let historyDataCache = null;
    let searchDebounceTimer = null;

    const csrfToken = document.querySelector('meta[name="_csrf"]')?.getAttribute('content');
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.getAttribute('content');

    function buildHeaders(jsonBody) {
        const headers = { 'Accept': 'application/json' };
        if (jsonBody) headers['Content-Type'] = 'application/json';
        if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
        return headers;
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;')
            .replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }

    function showBanner(type, message) {
        const banner = document.getElementById('clinicAlertBanner');
        if (!banner) return;
        banner.className = 'clinic-alert clinic-alert-' + type;
        banner.textContent = message;
        banner.classList.remove('hidden');
        setTimeout(function () { banner.classList.add('hidden'); }, 6000);
    }

    function formatStt(stt) {
        if (stt === null || stt === undefined) return '--';
        const n = Number(stt);
        return n < 10 ? '0' + n : String(n);
    }

    function formatDateVn(isoDate) {
        if (!isoDate) return '--';
        const parts = String(isoDate).slice(0, 10).split('-');
        return parts.length === 3 ? parts[2] + '/' + parts[1] + '/' + parts[0] : isoDate;
    }

    function formatDateTimeVn(isoDateTime) {
        if (!isoDateTime) {
            const now = new Date();
            const pad = function (x) { return x < 10 ? '0' + x : String(x); };
            return pad(now.getDate()) + '/' + pad(now.getMonth() + 1) + '/' + now.getFullYear()
                + ' – ' + pad(now.getHours()) + ':' + pad(now.getMinutes());
        }
        const raw = String(isoDateTime).replace('T', ' ');
        return formatDateVn(raw.slice(0, 10)) + (raw.slice(11, 16) ? ' – ' + raw.slice(11, 16) : '');
    }

    function statusTagClass(status) {
        if (status === 'Đã khám') return 'tag-success';
        if (status === 'Đang khám') return 'tag-primary';
        if (status === 'Chờ khám') return 'tag-warning';
        return 'tag-danger';
    }

    function renderQueueColumnOnly(ws) {
        if (!ws) return;
        const waitEl = document.getElementById('queueWaitingCount');
        if (waitEl) waitEl.textContent = String(ws.soNguoiCho || 0);

        const sttLabel = document.getElementById('currentSttLabel');
        const subLabel = document.getElementById('currentPatientSub');
        const btnAbsent = document.getElementById('btnMarkAbsent');
        const btnHistory = document.getElementById('btnOpenHistoryModal');

        if (ws.currentPatient) {
            if (sttLabel) sttLabel.textContent = 'Đang khám: STT ' + formatStt(ws.currentPatient.soThuTu);
            if (subLabel) subLabel.textContent = ws.currentPatient.hoTenBenhNhan + ' (' + ws.currentPatient.tenLoaiBH + ')';
            if (btnAbsent) btnAbsent.disabled = !ws.hasActiveSchedule || Boolean(ws.currentPatient.daLuuPhieuKham);
            if (btnHistory) btnHistory.disabled = false;
        } else {
            if (sttLabel) sttLabel.textContent = (ws.soNguoiCho > 0) ? 'Chưa gọi bệnh nhân' : 'Hết danh sách chờ';
            if (subLabel) {
                subLabel.textContent = (ws.soNguoiCho > 0)
                    ? 'Bấm "Gọi STT tiếp theo" để mời bệnh nhân vào phòng'
                    : 'Chưa có bệnh nhân chờ trong ca trực hiện tại';
            }
            if (btnAbsent) btnAbsent.disabled = true;
            if (btnHistory) btnHistory.disabled = true;
        }

        const tbody = document.getElementById('clinicQueueTableBody');
        if (!tbody) return;
        if (!ws.queueItems || ws.queueItems.length === 0) {
            tbody.innerHTML = '<tr><td colspan="3" class="empty-cell">Chưa có bệnh nhân đăng ký trong ca trực này.</td></tr>';
            return;
        }
        tbody.innerHTML = ws.queueItems.map(function (item) {
            const activeClass = item.trangThai === 'Đang khám' ? ' class="queue-row-active"' : '';
            return '<tr' + activeClass + '>'
                + '<td><strong>' + escapeHtml(formatStt(item.soThuTu)) + '</strong></td>'
                + '<td>' + escapeHtml(item.hoTenBenhNhan) + '</td>'
                + '<td class="text-right"><span class="status-tag ' + statusTagClass(item.trangThai) + '">'
                + escapeHtml(item.trangThai) + '</span></td>'
                + '</tr>';
        }).join('');
    }

    function renderBm2AndExamForm(ws) {
        if (!ws) return;
        const bm2 = ws.currentPatientBm2;
        const cur = ws.currentPatient;
        const pk = ws.currentPhieuKham;

        const setText = function (id, val) {
            const el = document.getElementById(id);
            if (el) el.textContent = val;
        };

        if (bm2) {
            setText('bm2PatientHeader', bm2.hoTen + ' (' + bm2.gioiTinh + ', ' + bm2.tuoi + 't)');
            setText('bm2NhomMau', bm2.nhomMau ? (bm2.nhomMau + (bm2.yeuToRh ? ' (' + bm2.yeuToRh + ')' : '')) : '--');
            setText('bm2ChieuCao', bm2.chieuCao !== null && bm2.chieuCao !== undefined ? bm2.chieuCao + ' cm' : '--');
            setText('bm2CanNang', bm2.canNang !== null && bm2.canNang !== undefined ? bm2.canNang + ' kg' : '--');
            setText('bm2NhipTim', bm2.nhipTim !== null && bm2.nhipTim !== undefined ? bm2.nhipTim + ' l/p' : '--');
            setText('bm2NgayCapNhat', formatDateVn(bm2.ngayDo));
        } else {
            setText('bm2PatientHeader', 'Chưa có bệnh nhân');
            setText('bm2NhomMau', '--');
            setText('bm2ChieuCao', '--');
            setText('bm2CanNang', '--');
            setText('bm2NhipTim', '--');
            setText('bm2NgayCapNhat', '--');
        }

        const btnSaveOnly = document.getElementById('btnSaveExamOnly');
        const btnSavePrint = document.getElementById('btnSaveAndPrintBm4');
        const savedBadge = document.getElementById('examSavedBadge');
        const inputTrieuChung = document.getElementById('inputTrieuChung');
        const inputChanDoan = document.getElementById('inputChanDoan');
        const chkKhongCoDon = document.getElementById('chkKhongCoDon');

        if (!cur) {
            setText('metaMaPhieu', '--');
            setText('metaNgayGioKham', '--');
            setText('metaBenhNhan', '--');
            setText('metaTheBh', '--');
            if (inputTrieuChung) inputTrieuChung.value = '';
            if (inputChanDoan) inputChanDoan.value = '';
            if (chkKhongCoDon) chkKhongCoDon.checked = false;
            prescriptionRows = [];
            renderPrescriptionTable();
            toggleNoRxState();
            if (savedBadge) savedBadge.classList.add('hidden');
            if (btnSaveOnly) btnSaveOnly.disabled = true;
            if (btnSavePrint) btnSavePrint.disabled = true;
            return;
        }

        if (btnSaveOnly) btnSaveOnly.disabled = false;
        if (btnSavePrint) btnSavePrint.disabled = false;

        setText('metaBenhNhan', cur.hoTenBenhNhan + ' (' + cur.gioiTinh + ', ' + cur.tuoi + 't)');
        setText('metaTheBh', cur.maTheTu + ' (' + cur.tenLoaiBH + ')');
        setText('metaKhoaBs', ws.tenChuyenKhoa + ' / ' + ws.tenBacSiDayDu);

        if (pk) {
            setText('metaMaPhieu', pk.maPhieuKham);
            setText('metaNgayGioKham', formatDateTimeVn(pk.ngayGioKham));
            if (inputTrieuChung) inputTrieuChung.value = pk.trieuChung || '';
            if (inputChanDoan) inputChanDoan.value = pk.chanDoan || '';
            if (chkKhongCoDon) chkKhongCoDon.checked = !pk.coDonThuoc;
            prescriptionRows = (pk.chiTietDonThuoc || []).map(function (line) {
                return {
                    maThuoc: line.maThuoc,
                    tenThuoc: line.tenThuoc,
                    donViTinh: line.donViTinh,
                    tongSoLuong: line.tongSoLuong,
                    lieuSang: Number(line.lieuSang || 0),
                    lieuTrua: Number(line.lieuTrua || 0),
                    lieuChieu: Number(line.lieuChieu || 0),
                    lieuToi: Number(line.lieuToi || 0),
                    thoiDiemUong: line.thoiDiemUong || 'Sau khi ăn'
                };
            });
            if (savedBadge) {
                savedBadge.textContent = '✓ Đã lưu: ' + pk.maPhieuKham;
                savedBadge.classList.remove('hidden');
            }
        } else {
            setText('metaMaPhieu', '-- (Tự sinh khi lưu)');
            setText('metaNgayGioKham', formatDateTimeVn(null));
            if (inputTrieuChung) inputTrieuChung.value = '';
            if (inputChanDoan) inputChanDoan.value = '';
            if (chkKhongCoDon) chkKhongCoDon.checked = false;
            prescriptionRows = [];
            if (savedBadge) savedBadge.classList.add('hidden');
        }

        renderPrescriptionTable();
        toggleNoRxState();
    }

    function applyFullWorkspace(newWs) {
        const previousTurnId = workspace?.currentPatient?.maLuotDK || null;
        const nextTurnId = newWs?.currentPatient?.maLuotDK || null;
        workspace = newWs;
        renderQueueColumnOnly(workspace);
        if (previousTurnId !== nextTurnId) {
            renderBm2AndExamForm(workspace);
        }
    }

    function renderPrescriptionTable() {
        const tbody = document.getElementById('prescriptionTableBody');
        if (!tbody) return;
        if (prescriptionRows.length === 0) {
            tbody.innerHTML = '<tr class="rx-empty-row"><td colspan="10">'
                + 'Chưa kê thuốc nào. Tìm thuốc ở ô trên để thêm hoặc tích "Không có đơn thuốc".'
                + '</td></tr>';
            return;
        }
        tbody.innerHTML = prescriptionRows.map(function (row, idx) {
            return '<tr data-rx-idx="' + idx + '">'
                + '<td>' + (idx + 1) + '</td>'
                + '<td class="rx-name-cell">' + escapeHtml(row.tenThuoc) + '</td>'
                + '<td>' + escapeHtml(row.donViTinh) + '</td>'
                + '<td><input type="number" class="rx-num-input js-rx-field" data-field="tongSoLuong" min="1" step="1" value="' + row.tongSoLuong + '"/></td>'
                + '<td><input type="number" class="rx-num-input js-rx-field" data-field="lieuSang" min="0" max="999.5" step="0.5" value="' + row.lieuSang + '"/></td>'
                + '<td><input type="number" class="rx-num-input js-rx-field" data-field="lieuTrua" min="0" max="999.5" step="0.5" value="' + row.lieuTrua + '"/></td>'
                + '<td><input type="number" class="rx-num-input js-rx-field" data-field="lieuChieu" min="0" max="999.5" step="0.5" value="' + row.lieuChieu + '"/></td>'
                + '<td><input type="number" class="rx-num-input js-rx-field" data-field="lieuToi" min="0" max="999.5" step="0.5" value="' + row.lieuToi + '"/></td>'
                + '<td><select class="rx-select js-rx-field" data-field="thoiDiemUong">'
                + '<option value="Sau khi ăn"' + (row.thoiDiemUong === 'Sau khi ăn' ? ' selected' : '') + '>Sau ăn</option>'
                + '<option value="Trước khi ăn"' + (row.thoiDiemUong === 'Trước khi ăn' ? ' selected' : '') + '>Trước ăn</option>'
                + '</select></td>'
                + '<td><button type="button" class="btn-rx-remove js-rx-remove" data-idx="' + idx + '">×</button></td>'
                + '</tr>';
        }).join('');
    }

    function toggleNoRxState() {
        const chk = document.getElementById('chkKhongCoDon');
        const section = document.getElementById('prescriptionSection');
        const searchBox = document.getElementById('medicineSearchBox');
        const isNoRx = Boolean(chk && chk.checked);
        if (section) section.classList.toggle('disabled-rx', isNoRx);
        if (searchBox) searchBox.style.opacity = isNoRx ? '0.45' : '1';
    }

    function addMedicineToTable(med) {
        if (!med || !med.maThuoc) return;
        if (prescriptionRows.some(function (r) { return r.maThuoc === med.maThuoc; })) {
            showBanner('warning', 'Thuốc "' + med.tenThuoc + '" đã có trong đơn hiện tại.');
            return;
        }
        const chk = document.getElementById('chkKhongCoDon');
        if (chk && chk.checked) {
            chk.checked = false;
            toggleNoRxState();
        }
        prescriptionRows.push({
            maThuoc: med.maThuoc,
            tenThuoc: med.tenThuoc,
            donViTinh: med.donViTinh || 'Viên',
            tongSoLuong: 10,
            lieuSang: 1,
            lieuTrua: 0,
            lieuChieu: 1,
            lieuToi: 0,
            thoiDiemUong: 'Sau khi ăn'
        });
        renderPrescriptionTable();
    }

    function validateBeforeSave(chanDoan, isNoRx) {
        if (!workspace || !workspace.currentPatient) return 'Chưa có bệnh nhân đang khám để lập phiếu.';
        if (!chanDoan || !chanDoan.trim()) return 'FR26: Bắt buộc nhập Kết luận chẩn đoán trước khi lưu phiếu khám.';
        if (isNoRx || prescriptionRows.length === 0) return null;
        for (let i = 0; i < prescriptionRows.length; i++) {
            const r = prescriptionRows[i];
            const rowNo = i + 1;
            const sl = parseInt(r.tongSoLuong, 10);
            if (Number.isNaN(sl) || sl <= 0) return 'BR09 (Dòng ' + rowNo + '): Tổng số lượng phải > 0.';
            const doses = [r.lieuSang, r.lieuTrua, r.lieuChieu, r.lieuToi].map(Number);
            let sum = 0;
            for (const d of doses) {
                if (Number.isNaN(d) || d < 0) return 'BR09 (Dòng ' + rowNo + '): Liều dùng không được âm.';
                if (Math.abs((d * 10) % 5) > 0.0001) return 'BR09 (Dòng ' + rowNo + '): Liều dùng chỉ nhận bước lẻ 0.5.';
                sum += d;
            }
            if (sum <= 0) return 'BR09 (Dòng ' + rowNo + '): Tổng liều 4 buổi phải > 0.';
            if (r.thoiDiemUong !== 'Trước khi ăn' && r.thoiDiemUong !== 'Sau khi ăn') {
                return 'BR09 (Dòng ' + rowNo + '): Bắt buộc chọn Trước khi ăn hoặc Sau khi ăn.';
            }
        }
        return null;
    }

    function saveExamAndPrescription(printAfterSave) {
        const trieuChung = document.getElementById('inputTrieuChung')?.value || '';
        const chanDoan = document.getElementById('inputChanDoan')?.value || '';
        const isNoRx = Boolean(document.getElementById('chkKhongCoDon')?.checked);

        const clientErr = validateBeforeSave(chanDoan, isNoRx);
        if (clientErr) { showBanner('danger', clientErr); return; }

        const payload = {
            maLuotDK: workspace.currentPatient.maLuotDK,
            trieuChung: trieuChung,
            chanDoan: chanDoan,
            khongCoDon: isNoRx || prescriptionRows.length === 0,
            chiTietDonThuoc: (isNoRx ? [] : prescriptionRows.map(function (r) {
                return {
                    maThuoc: r.maThuoc,
                    tongSoLuong: parseInt(r.tongSoLuong, 10),
                    lieuSang: Number(r.lieuSang || 0),
                    lieuTrua: Number(r.lieuTrua || 0),
                    lieuChieu: Number(r.lieuChieu || 0),
                    lieuToi: Number(r.lieuToi || 0),
                    thoiDiemUong: r.thoiDiemUong
                };
            }))
        };

        fetch('/clinic/api/phieu-kham', {
            method: 'POST',
            headers: buildHeaders(true),
            body: JSON.stringify(payload)
        })
            .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
            .then(function (result) {
                if (!result.ok || !result.data.success) {
                    showBanner('danger', result.data.message || 'Không thể lưu phiếu khám.');
                    return;
                }
                workspace = result.data.workspace;
                renderQueueColumnOnly(workspace);
                renderBm2AndExamForm(workspace);
                showBanner('success', result.data.message);

                if (printAfterSave && result.data.phieuKham?.maPhieuKham) {
                    const url = '/clinic/phieu-kham/' + encodeURIComponent(result.data.phieuKham.maPhieuKham) + '/in-bm4?autoPrint=1';
                    window.open(url, '_blank', 'width=900,height=780');
                }
            })
            .catch(function () { showBanner('danger', 'Mất kết nối máy chủ khi lưu phiếu khám bệnh.'); });
    }

    function callNextPatient(confirmSkip) {
        fetch('/clinic/api/goi-tiep-theo?confirmSkip=' + (confirmSkip ? 'true' : 'false'), {
            method: 'POST',
            headers: buildHeaders(false)
        })
            .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
            .then(function (result) {
                if (!result.ok) { showBanner('danger', result.data.message || 'Không thể gọi STT tiếp theo.'); return; }
                if (result.data.requiresConfirmation) {
                    const msgEl = document.getElementById('confirmSkipMessage');
                    if (msgEl) msgEl.textContent = result.data.message;
                    document.getElementById('confirmSkipExamModal')?.classList.remove('hidden');
                    return;
                }
                if (result.data.workspace) {
                    workspace = result.data.workspace;
                    renderQueueColumnOnly(workspace);
                    renderBm2AndExamForm(workspace);
                }
                showBanner(result.data.queueEmpty ? 'warning' : 'success', result.data.message);
            })
            .catch(function () { showBanner('danger', 'Lỗi kết nối khi gọi số thứ tự tiếp theo.'); });
    }

    function markAbsent() {
        if (!workspace?.currentPatient) return;
        if (workspace.currentPatient.daLuuPhieuKham) {
            showBanner('danger', 'Cấm đánh dấu "Vắng mặt" đối với lượt đã lưu phiếu khám bệnh!');
            return;
        }
        fetch('/clinic/api/vang-mat', { method: 'POST', headers: buildHeaders(false) })
            .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
            .then(function (result) {
                if (!result.ok || !result.data.success) {
                    showBanner('danger', result.data.message || 'Không thể đánh dấu vắng mặt.');
                    return;
                }
                workspace = result.data.workspace;
                renderQueueColumnOnly(workspace);
                renderBm2AndExamForm(workspace);
                showBanner('warning', result.data.message);
            })
            .catch(function () { showBanner('danger', 'Lỗi kết nối khi đánh dấu vắng mặt.'); });
    }

    function loadHistoryM05b() {
        if (!workspace?.currentPatient) return;
        const maBenhNhan = workspace.currentPatient.maBenhNhan;
        const mode = document.getElementById('m05bFilterMode')?.value || 'ALL';
        const tuNgay = mode === 'RANGE' ? (document.getElementById('m05bFromDate')?.value || '') : '';
        const denNgay = mode === 'RANGE' ? (document.getElementById('m05bToDate')?.value || '') : '';
        const maChuyenKhoa = document.getElementById('m05bSpecialtyFilter')?.value || '';

        const params = new URLSearchParams();
        if (tuNgay) params.set('tuNgay', tuNgay);
        if (denNgay) params.set('denNgay', denNgay);
        if (maChuyenKhoa) params.set('maChuyenKhoa', maChuyenKhoa);

        const errBox = document.getElementById('m05bErrorBox');
        if (errBox) errBox.classList.add('hidden');

        fetch('/clinic/api/benh-nhan/' + encodeURIComponent(maBenhNhan) + '/lich-su?' + params.toString(), {
            headers: buildHeaders(false)
        })
            .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
            .then(function (result) {
                if (!result.ok || !result.data.success) {
                    if (errBox) {
                        errBox.textContent = result.data.message || 'Không thể tải lịch sử khám bệnh.';
                        errBox.classList.remove('hidden');
                    }
                    return;
                }
                historyDataCache = result.data.history;
                renderHistoryModal(historyDataCache);
            })
            .catch(function () {
                if (errBox) {
                    errBox.textContent = 'Mất kết nối CSDL khi tra cứu lịch sử khám bệnh.';
                    errBox.classList.remove('hidden');
                }
            });
    }

    function renderHistoryModal(history) {
        if (!history) return;
        const p = history.patientInfo;
        const titleEl = document.getElementById('m05bPatientTitle');
        if (titleEl && p) {
            const blood = p.nhomMau ? (p.nhomMau + (p.yeuToRh ? ', ' + p.yeuToRh : '')) : '--';
            titleEl.textContent = p.hoTen + ' (' + p.maTheTu + ' | ' + p.gioiTinh + ', ' + p.tuoi + 't | Nhóm máu: ' + blood + ')';
        }

        const exams = history.pastExams || [];
        document.getElementById('m05bExamCount').textContent = String(exams.length);
        const listEl = document.getElementById('m05bExamCardsList');
        if (listEl) {
            if (exams.length === 0) {
                listEl.innerHTML = '<div class="empty-cell">Không có lịch sử khám bệnh trong bộ lọc đã chọn.</div>';
                renderHistoryDetail(null);
            } else {
                listEl.innerHTML = exams.map(function (ex, idx) {
                    return '<button type="button" class="m05b-exam-card' + (idx === 0 ? ' active' : '') + '" data-exam-idx="' + idx + '">'
                        + '<div class="m05b-card-date">' + escapeHtml(formatDateVn(ex.ngayGioKham)) + ' – ' + escapeHtml(ex.maPhieuKham) + '</div>'
                        + '<div class="m05b-card-meta">' + escapeHtml(ex.tenChuyenKhoa) + ' | ' + escapeHtml(ex.bacSiDayDu || ex.tenBacSi) + '</div>'
                        + '<div class="m05b-card-diag">Chẩn đoán: ' + escapeHtml(ex.chanDoan) + '</div>'
                        + '</button>';
                }).join('');
                renderHistoryDetail(exams[0]);
            }
        }

        document.getElementById('m05bTrendRange').textContent = history.yearRangeLabel || '--';
        document.getElementById('m05bWeightTrend').textContent = history.weightTrendSummary || '--';
        document.getElementById('m05bHeightTrend').textContent = history.heightTrendSummary || '--';
        document.getElementById('m05bHeartTrend').textContent = history.heartRateTrendSummary || '--';

        const bm2Body = document.getElementById('m05bBm2TrendBody');
        const trends = history.healthTrends || [];
        if (bm2Body) {
            bm2Body.innerHTML = trends.length === 0
                ? '<tr><td colspan="6" class="empty-cell">Chưa có bản ghi BM2.</td></tr>'
                : trends.map(function (t) {
                    return '<tr>'
                        + '<td><strong>' + escapeHtml(t.namCapNhat) + '</strong></td>'
                        + '<td>' + escapeHtml(formatDateVn(t.ngayDo)) + '</td>'
                        + '<td>' + escapeHtml(t.chieuCao) + '</td>'
                        + '<td>' + escapeHtml(t.canNang) + '</td>'
                        + '<td>' + escapeHtml(t.nhipTim) + '</td>'
                        + '<td>' + escapeHtml(t.ghiChu || '') + '</td>'
                        + '</tr>';
                }).join('');
        }
    }

    function renderHistoryDetail(ex) {
        const setText = function (id, val) { const el = document.getElementById(id); if (el) el.textContent = val; };
        if (!ex) {
            ['m05bDetailTitle', 'm05bDetailStatus', 'm05bDetailDate', 'm05bDetailCode',
                'm05bDetailSpecialty', 'm05bDetailDoctor', 'm05bDetailSymptoms', 'm05bDetailDiagnosis']
                .forEach(function (id) { setText(id, '--'); });
            document.getElementById('m05bRxTableBody').innerHTML =
                '<tr><td colspan="8" class="empty-cell">Không có dữ liệu đơn thuốc.</td></tr>';
            return;
        }
        setText('m05bDetailTitle', 'Chi tiết phiếu khám (' + ex.maPhieuKham + ')');
        setText('m05bDetailStatus', ex.trangThaiDon || 'Đã hoàn tất');
        setText('m05bDetailDate', formatDateTimeVn(ex.ngayGioKham));
        setText('m05bDetailCode', ex.maPhieuKham);
        setText('m05bDetailSpecialty', ex.tenChuyenKhoa);
        setText('m05bDetailDoctor', ex.bacSiDayDu || ex.tenBacSi);
        setText('m05bDetailSymptoms', ex.trieuChung || '(Không ghi nhận)');
        setText('m05bDetailDiagnosis', ex.chanDoan || '--');

        const rxBody = document.getElementById('m05bRxTableBody');
        const lines = ex.chiTietDonThuoc || [];
        rxBody.innerHTML = (!ex.coDonThuoc || lines.length === 0)
            ? '<tr><td colspan="8" class="empty-cell">Phiếu khám này không kê đơn thuốc.</td></tr>'
            : lines.map(function (l) {
                return '<tr>'
                    + '<td class="rx-name-cell">' + escapeHtml(l.tenThuoc) + '</td>'
                    + '<td>' + escapeHtml(l.donViTinh) + '</td>'
                    + '<td><strong>' + escapeHtml(l.tongSoLuong) + '</strong></td>'
                    + '<td>' + escapeHtml(l.lieuSang) + '</td>'
                    + '<td>' + escapeHtml(l.lieuTrua) + '</td>'
                    + '<td>' + escapeHtml(l.lieuChieu) + '</td>'
                    + '<td>' + escapeHtml(l.lieuToi) + '</td>'
                    + '<td>' + escapeHtml(l.thoiDiemUong) + '</td>'
                    + '</tr>';
            }).join('');
    }

    function wireEvents() {
        document.getElementById('btnCallNextPatient')?.addEventListener('click', function () { callNextPatient(false); });
        document.getElementById('btnMarkAbsent')?.addEventListener('click', markAbsent);

        const closeSkipModal = function () { document.getElementById('confirmSkipExamModal')?.classList.add('hidden'); };
        document.getElementById('btnCloseSkipModal')?.addEventListener('click', closeSkipModal);
        document.getElementById('btnCancelSkip')?.addEventListener('click', closeSkipModal);
        document.getElementById('btnConfirmSkipAndCallNext')?.addEventListener('click', function () {
            closeSkipModal();
            callNextPatient(true);
        });

        document.getElementById('btnSaveExamOnly')?.addEventListener('click', function () { saveExamAndPrescription(false); });
        document.getElementById('btnSaveAndPrintBm4')?.addEventListener('click', function () { saveExamAndPrescription(true); });
        document.getElementById('chkKhongCoDon')?.addEventListener('change', toggleNoRxState);

        const syncRowField = function (e) {
            const target = e.target;
            if (!target.classList.contains('js-rx-field')) return;
            const tr = target.closest('tr[data-rx-idx]');
            if (!tr) return;
            const idx = parseInt(tr.getAttribute('data-rx-idx'), 10);
            if (prescriptionRows[idx]) prescriptionRows[idx][target.getAttribute('data-field')] = target.value;
        };
        document.getElementById('prescriptionTableBody')?.addEventListener('input', syncRowField);
        document.getElementById('prescriptionTableBody')?.addEventListener('change', syncRowField);
        document.getElementById('prescriptionTableBody')?.addEventListener('click', function (e) {
            const btn = e.target.closest('.js-rx-remove');
            if (!btn) return;
            prescriptionRows.splice(parseInt(btn.getAttribute('data-idx'), 10), 1);
            renderPrescriptionTable();
        });

        const searchInput = document.getElementById('medicineSearchInput');
        const dropdown = document.getElementById('medicineDropdown');
        const renderMedicineDropdown = function (items) {
            if (!dropdown) return;
            if (!items || items.length === 0) {
                dropdown.innerHTML = '<div class="autocomplete-item">Không tìm thấy thuốc đang sử dụng phù hợp.</div>';
                dropdown.classList.remove('hidden');
                return;
            }
            dropdown.innerHTML = items.map(function (m, idx) {
                return '<div class="autocomplete-item" data-med-idx="' + idx + '">'
                    + '<div><strong>' + escapeHtml(m.tenThuoc) + '</strong>'
                    + '<div class="autocomplete-item-meta">' + escapeHtml(m.maThuoc) + ' · ĐVT: ' + escapeHtml(m.donViTinh) + '</div></div>'
                    + '<div class="autocomplete-item-meta">Tồn: <strong>' + escapeHtml(m.soLuongTon) + '</strong></div>'
                    + '</div>';
            }).join('');
            dropdown._items = items;
            dropdown.classList.remove('hidden');
        };

        const runMedicineSearch = function (q) {
            fetch('/clinic/api/thuoc/search?q=' + encodeURIComponent(q || ''), { headers: buildHeaders(false) })
                .then(function (res) { return res.ok ? res.json() : []; })
                .then(function (items) {
                    selectedMedicineCandidate = items.length > 0 ? items[0] : null;
                    renderMedicineDropdown(items);
                })
                .catch(function () {});
        };

        if (searchInput) {
            searchInput.addEventListener('input', function () {
                clearTimeout(searchDebounceTimer);
                searchDebounceTimer = setTimeout(function () { runMedicineSearch(searchInput.value); }, 180);
            });
            searchInput.addEventListener('focus', function () {
                if (!dropdown || dropdown.classList.contains('hidden')) runMedicineSearch(searchInput.value);
            });
        }
        dropdown?.addEventListener('click', function (e) {
            const itemEl = e.target.closest('[data-med-idx]');
            if (!itemEl || !dropdown._items) return;
            addMedicineToTable(dropdown._items[parseInt(itemEl.getAttribute('data-med-idx'), 10)]);
            if (searchInput) searchInput.value = '';
            dropdown.classList.add('hidden');
        });
        document.getElementById('btnAddSelectedMedicine')?.addEventListener('click', function () {
            if (selectedMedicineCandidate) {
                addMedicineToTable(selectedMedicineCandidate);
                if (searchInput) searchInput.value = '';
                dropdown?.classList.add('hidden');
            } else {
                runMedicineSearch(searchInput?.value || '');
            }
        });
        document.addEventListener('click', function (e) {
            if (dropdown && !e.target.closest('#medicineSearchBox')) dropdown.classList.add('hidden');
        });

        const closeHistory = function () { document.getElementById('m05bHistoryModal')?.classList.add('hidden'); };
        document.getElementById('btnOpenHistoryModal')?.addEventListener('click', function () {
            document.getElementById('m05bHistoryModal')?.classList.remove('hidden');
            loadHistoryM05b();
        });
        document.getElementById('btnCloseHistoryX')?.addEventListener('click', closeHistory);
        document.getElementById('btnCloseHistoryFooter')?.addEventListener('click', closeHistory);
        document.getElementById('btnFilterHistory')?.addEventListener('click', loadHistoryM05b);

        const filterMode = document.getElementById('m05bFilterMode');
        filterMode?.addEventListener('change', function () {
            const showRange = filterMode.value === 'RANGE';
            document.getElementById('m05bFromWrap').style.display = showRange ? 'flex' : 'none';
            document.getElementById('m05bToWrap').style.display = showRange ? 'flex' : 'none';
        });

        document.getElementById('m05bExamCardsList')?.addEventListener('click', function (e) {
            const card = e.target.closest('.m05b-exam-card');
            if (!card || !historyDataCache) return;
            document.querySelectorAll('.m05b-exam-card').forEach(function (c) { c.classList.remove('active'); });
            card.classList.add('active');
            renderHistoryDetail(historyDataCache.pastExams[parseInt(card.getAttribute('data-exam-idx'), 10)]);
        });
    }

    function connectRealtimeQueue() {
        const wsBadge = document.getElementById('clinicWsBadge');
        if (!workspace?.maBacSi || !window.EhcQueueSocket) return;
        window.EhcQueueSocket.connect(
            function onConnected() {
                if (wsBadge) { wsBadge.textContent = '● Đồng bộ realtime'; wsBadge.className = 'ws-pill ws-connected'; }
                window.EhcQueueSocket.subscribeDoctor(workspace.maBacSi, function () {
                    fetch('/clinic/api/workspace', { headers: buildHeaders(false) })
                        .then(function (res) { return res.ok ? res.json() : null; })
                        .then(function (data) { if (data && data.success && data.workspace) applyFullWorkspace(data.workspace); })
                        .catch(function () {});
                });
            },
            function onDisconnect() {
                if (wsBadge) { wsBadge.textContent = '● Đang nối lại...'; wsBadge.className = 'ws-pill ws-connecting'; }
            }
        );
    }

    wireEvents();
    if (workspace) {
        renderQueueColumnOnly(workspace);
        renderBm2AndExamForm(workspace);
        connectRealtimeQueue();
    }
})();
