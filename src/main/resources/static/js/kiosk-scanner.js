/**
 * Kiosk M01 — Trình lắng nghe đầu đọc thẻ bảo hiểm từ USB (HID keyboard wedge)
 * và điều khiển hộp thoại Chế độ bảo trì / Demo (NFR12, UC06 Alt 1a).
 * (Thành viên 1 phụ trách).
 */
(function () {
    'use strict';

    const autoForm = document.getElementById('kioskAutoScanForm');
    const usbInput = document.getElementById('usbCardInput');
    const demoModal = document.getElementById('demoModalBackdrop');
    const btnOpenDemo = document.getElementById('btnOpenDemoModal');
    const manualInput = document.getElementById('manualCardCode');
    const readerVisual = document.getElementById('cardReaderVisual');

    // Bộ đệm đọc luồng bàn phím nhanh từ đầu đọc thẻ từ USB (kết thúc bằng Enter)
    let scanBuffer = '';
    let lastKeyTime = 0;
    const MAX_SCAN_INTERVAL_MS = 120;

    function isAnyModalOpen() {
        const modals = document.querySelectorAll('.kiosk-modal-backdrop:not(.hidden)');
        return modals.length > 0;
    }

    function submitScannedCode(code) {
        const cleaned = (code || '').trim();
        if (!cleaned || !autoForm || !usbInput) {
            return;
        }
        usbInput.value = cleaned;
        autoForm.submit();
    }

    // Lắng nghe phím toàn màn hình để nhận đầu đọc thẻ USB ngay cả khi không focus ô input
    document.addEventListener('keydown', function (event) {
        if (isAnyModalOpen()) {
            return;
        }
        // Bỏ qua phím điều khiển
        if (event.ctrlKey || event.altKey || event.metaKey) {
            return;
        }

        const now = Date.now();
        if (now - lastKeyTime > MAX_SCAN_INTERVAL_MS && scanBuffer.length > 0) {
            scanBuffer = '';
        }
        lastKeyTime = now;

        if (event.key === 'Enter') {
            if (scanBuffer.length >= 4) {
                event.preventDefault();
                const captured = scanBuffer;
                scanBuffer = '';
                submitScannedCode(captured);
            } else {
                scanBuffer = '';
            }
            return;
        }

        if (event.key.length === 1) {
            scanBuffer += event.key;
        }
    });

    // Chạm vào khung đầu đọc cho phép mở nhanh khung nhập Demo nếu cần
    if (readerVisual) {
        readerVisual.addEventListener('dblclick', function () {
            openDemoModal();
        });
    }

    function openDemoModal() {
        if (!demoModal) return;
        demoModal.classList.remove('hidden');
        if (manualInput) {
            manualInput.focus();
            manualInput.select();
        }
    }

    if (btnOpenDemo) {
        btnOpenDemo.addEventListener('click', openDemoModal);
    }

    // Gán nút chọn nhanh mã thẻ mẫu trong chế độ Demo
    document.querySelectorAll('[data-demo-card]').forEach(function (chip) {
        chip.addEventListener('click', function () {
            if (manualInput) {
                manualInput.value = chip.getAttribute('data-demo-card') || '';
                manualInput.focus();
            }
        });
    });

    // Đóng các modal (Báo lỗi thẻ / Demo / Lỗi CSDL)
    document.querySelectorAll('[data-close-modal]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            const targetId = btn.getAttribute('data-close-modal');
            const target = document.getElementById(targetId);
            if (target) {
                target.classList.add('hidden');
            }
        });
    });

    // Tự động đóng Popup báo lỗi thẻ sau 8 giây quay về trạng thái chờ sẵn sàng quét thẻ tiếp theo
    const cardErrorModal = document.getElementById('cardErrorModal');
    if (cardErrorModal) {
        setTimeout(function () {
            cardErrorModal.classList.add('hidden');
        }, 8000);
    }
})();
