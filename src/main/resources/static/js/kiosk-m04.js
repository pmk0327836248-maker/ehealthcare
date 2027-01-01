/**
 * Kiosk M04 — Điều khiển in Phiếu STT (BM3) và bộ đếm tự động quay về M01 sau 5 giây.
 * (Thành viên 1 phụ trách).
 */
(function () {
    'use strict';

    const countdownEl = document.getElementById('m04CountdownSeconds');
    const btnPrint = document.getElementById('btnPrintAndFinish');
    let remainingSeconds = 5;
    let pausedForPrint = false;

    function goBackToM01() {
        window.location.href = '/kiosk';
    }

    const timerId = setInterval(function () {
        if (pausedForPrint) {
            return;
        }
        remainingSeconds -= 1;
        if (countdownEl) {
            countdownEl.textContent = String(Math.max(remainingSeconds, 0));
        }
        if (remainingSeconds <= 0) {
            clearInterval(timerId);
            goBackToM01();
        }
    }, 1000);

    if (btnPrint) {
        btnPrint.addEventListener('click', function () {
            pausedForPrint = true;
            window.print();
        });
    }

    // Sau khi đóng hộp thoại in BM3 -> quay ngay về M01 phục vụ bệnh nhân tiếp theo
    window.addEventListener('afterprint', function () {
        clearInterval(timerId);
        goBackToM01();
    });
})();
