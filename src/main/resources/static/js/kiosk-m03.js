/**
 * Kiosk M03 — Đồng bộ thời gian thực STT đang khám & Số người chờ cho nhiều tab Kiosk song song
 * thông qua WebSocket STOMP (/topic/queue/{maBacSi}) do Thành viên 2 cung cấp.
 * (Thành viên 1 phụ trách).
 */
(function () {
    'use strict';

    const container = document.getElementById('kioskM03Container');
    const statusPill = document.getElementById('wsRealtimeStatus');
    const doctorIds = Array.isArray(window.KIOSK_M03_DOCTOR_IDS) ? window.KIOSK_M03_DOCTOR_IDS : [];
    const specialtyId = container ? container.getAttribute('data-specialty-id') : '';

    function formatStt(stt) {
        if (stt === null || stt === undefined || stt === '') {
            return '--';
        }
        const n = Number(stt);
        if (Number.isNaN(n)) {
            return '--';
        }
        return 'STT ' + (n < 10 ? '0' + n : String(n));
    }

    function applyQueueUpdateToCard(payload) {
        if (!payload || !payload.maBacSi) {
            return;
        }
        const card = document.querySelector(
            '.doctor-card[data-ma-bac-si="' + CSS.escape(payload.maBacSi) + '"]'
        );
        if (!card) {
            return;
        }

        const sttEl = card.querySelector('.js-stt-dang-kham');
        const waitEl = card.querySelector('.js-so-nguoi-cho');

        if (sttEl) {
            sttEl.textContent = formatStt(payload.sttDangKham);
        }
        if (waitEl) {
            const count = Number(payload.soNguoiCho || 0);
            waitEl.textContent = count + ' người';
        }

        // Hiệu ứng nhấn nhẹ giúp nhận biết ngay sự thay đổi số thứ tự
        card.classList.remove('queue-updated-pulse');
        void card.offsetWidth;
        card.classList.add('queue-updated-pulse');
        setTimeout(function () {
            card.classList.remove('queue-updated-pulse');
        }, 1200);
    }

    function refreshSnapshotFallback() {
        if (!specialtyId) {
            return;
        }
        fetch('/kiosk/api/doctors?maChuyenKhoa=' + encodeURIComponent(specialtyId), {
            headers: { 'Accept': 'application/json' }
        })
            .then(function (res) { return res.ok ? res.json() : null; })
            .then(function (data) {
                if (data && data.success && Array.isArray(data.doctors)) {
                    data.doctors.forEach(function (doc) {
                        applyQueueUpdateToCard(doc);
                    });
                }
            })
            .catch(function () {
                // Giữ nguyên dữ liệu hiện tại nếu mạng LAN tạm gián đoạn
            });
    }

    function updateConnectionBadge(connected) {
        if (!statusPill) return;
        if (connected) {
            statusPill.textContent = '● Đồng bộ thời gian thực (< 1s)';
            statusPill.className = 'status-pill status-success';
        } else {
            statusPill.textContent = '● Đang nối lại đồng bộ...';
            statusPill.className = 'status-pill status-neutral';
        }
    }

    // Chống bấm đúp nhiều lần khi lấy số thứ tự trên màn hình cảm ứng
    document.querySelectorAll('.doctor-select-form').forEach(function (form) {
        form.addEventListener('submit', function () {
            const btn = form.querySelector('.js-select-doctor-btn');
            if (btn) {
                btn.disabled = true;
                btn.textContent = 'Đang cấp số...';
            }
        });
    });

    // Kết nối WebSocket đăng ký tất cả bác sĩ hiển thị trên màn hình M03
    if (doctorIds.length > 0 && window.EhcQueueSocket) {
        window.EhcQueueSocket.connect(
            function onConnected() {
                updateConnectionBadge(true);
                // Nạp lại snapshot một lần khi mới kết nối hoặc sau khi tự động reconnect
                refreshSnapshotFallback();
                window.EhcQueueSocket.subscribeDoctors(doctorIds, function (payload) {
                    applyQueueUpdateToCard(payload);
                });
            },
            function onDisconnect() {
                updateConnectionBadge(false);
            }
        );
    } else if (doctorIds.length > 0) {
        // Fallback polling mỗi 3 giây nếu thư viện SockJS/STOMP chưa được tải
        updateConnectionBadge(false);
        setInterval(refreshSnapshotFallback, 3000);
    }
})();
