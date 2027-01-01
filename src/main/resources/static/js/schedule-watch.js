// M03/M05a cung cấp hàm đọc lại lịch từ máy chủ mà không xóa dữ liệu đang nhập.
(() => {
    const endpoint = new URL('../kiosk/schedule-version', document.currentScript.src);
    window.watchDutySchedule = function (refresh) {
        let previous, timer, stopped = false;
        async function check() {
            try {
                const response = await fetch(endpoint, {cache: 'no-store'});
                if (!response.ok || response.redirected) return;
                const version = await response.text();
                if (version !== previous) {
                    await refresh();
                    previous = version;
                }
            } catch {
                // Thử lại khi LAN có kết nối.
            } finally {
                if (!stopped) timer = setTimeout(check, 1000);
            }
        }
        check();
        return () => { stopped = true; clearTimeout(timer); };
    };
})();
