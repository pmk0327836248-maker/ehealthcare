/**
 * Kiểm tra phía trình duyệt cho M09a (UC01) và M09b (UC02) trong repo chính:
 * - BR01: bắt buộc đủ SĐT bệnh nhân & SĐT người nhà đúng định dạng 10-11 chữ số bắt đầu bằng 0.
 * - Ngưỡng sinh lý: Chiều cao 30–250 cm, Cân nặng 2–300 kg, Nhịp tim 30–250 l/p.
 * (Thành viên 1 phụ trách).
 */
(function () {
    'use strict';

    function initPatientValidation() {
        const VN_PHONE_REGEX = /^0[0-9]{9,10}$/;
        const alertBox = document.getElementById('clientValidationAlert');

        function showError(msg) {
            if (!alertBox) { alert(msg); return; }
            alertBox.textContent = msg;
            alertBox.classList.remove('hidden');
            alertBox.scrollIntoView({ behavior: 'smooth', block: 'center' });
        }

        function clearError() {
            if (alertBox) { alertBox.textContent = ''; alertBox.classList.add('hidden'); }
        }

        function validateMetrics(heightVal, weightVal, hrVal) {
            const h = parseFloat(heightVal);
            const w = parseFloat(weightVal);
            const hr = parseInt(hrVal, 10);
            if (Number.isNaN(h) || h < 30 || h > 250) return 'Chiều cao phải nằm trong ngưỡng sinh lý từ 30 đến 250 cm.';
            if (Number.isNaN(w) || w < 2 || w > 300) return 'Cân nặng phải nằm trong ngưỡng sinh lý từ 2 đến 300 kg.';
            if (Number.isNaN(hr) || hr < 30 || hr > 250) return 'Nhịp tim phải nằm trong ngưỡng sinh lý từ 30 đến 250 lần/phút.';
            return null;
        }

        function validatePhones(sdtBn, sdtNn) {
            if (!VN_PHONE_REGEX.test((sdtBn || '').trim())) {
                return 'BR01: Số điện thoại bệnh nhân không hợp lệ (10–11 chữ số, bắt đầu bằng 0).';
            }
            if (!VN_PHONE_REGEX.test((sdtNn || '').trim())) {
                return 'BR01: Số điện thoại người nhà không hợp lệ (10–11 chữ số, bắt đầu bằng 0).';
            }
            return null;
        }

        const m09aForm = document.getElementById('patientCardForm');
        if (m09aForm) {
            m09aForm.addEventListener('submit', function (event) {
                clearError();
                const phoneErr = validatePhones(
                    document.getElementById('sdtBenhNhan')?.value,
                    document.getElementById('sdtNguoiNha')?.value
                );
                if (phoneErr) { event.preventDefault(); showError(phoneErr); return; }

                const ngayCap = document.getElementById('ngayCap')?.value;
                const ngayHetHan = document.getElementById('ngayHetHan')?.value;
                if (ngayCap && ngayHetHan && ngayHetHan < ngayCap) {
                    event.preventDefault();
                    showError('Ngày hết hạn thẻ bảo hiểm không được trước ngày cấp thẻ.');
                    return;
                }

                const maBn = m09aForm.querySelector('input[name="maBenhNhan"]')?.value;
                if (!maBn) {
                    const metricErr = validateMetrics(
                        document.getElementById('chieuCao')?.value,
                        document.getElementById('canNang')?.value,
                        document.getElementById('nhipTim')?.value
                    );
                    if (metricErr) { event.preventDefault(); showError(metricErr); }
                }
            });

            m09aForm.querySelectorAll('input[name="maLoaiBH"]').forEach(function (radio) {
                radio.addEventListener('change', function () {
                    const capInput = document.getElementById('ngayCap');
                    const expInput = document.getElementById('ngayHetHan');
                    if (!capInput || !expInput || !capInput.value) return;
                    const d = new Date(capInput.value);
                    d.setFullYear(d.getFullYear() + (radio.value === 'KBH' ? 10 : 1));
                    if (!expInput.value) expInput.value = d.toISOString().slice(0, 10);
                });
            });
        }

        const toggleContact = document.getElementById('toggleContactUpdate');
        const contactPanel = document.getElementById('contactUpdateFields');
        if (toggleContact && contactPanel) {
            const syncContactVisibility = function () {
                contactPanel.classList.toggle('hidden', !toggleContact.checked);
            };
            toggleContact.addEventListener('change', syncContactVisibility);
            syncContactVisibility();
        }

        const m09bForm = document.getElementById('annualHealthForm');
        if (m09bForm) {
            m09bForm.addEventListener('submit', function (event) {
                clearError();
                const metricErr = validateMetrics(
                    document.getElementById('bm2ChieuCao')?.value,
                    document.getElementById('bm2CanNang')?.value,
                    document.getElementById('bm2NhipTim')?.value
                );
                if (metricErr) { event.preventDefault(); showError(metricErr); return; }

                if (toggleContact && toggleContact.checked) {
                    const phoneErr = validatePhones(
                        document.getElementById('altSdtBn')?.value,
                        document.getElementById('altSdtNguoiNha')?.value
                    );
                    if (phoneErr) { event.preventDefault(); showError(phoneErr); }
                }
            });
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initPatientValidation);
    } else {
        initPatientValidation();
    }
})();
