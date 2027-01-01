/**
 * eHealthCare - Màn hình Quầy phát thuốc & Thu ngân (M06a / M06b)
 * Giai đoạn 1: Hỗ trợ tra cứu nhanh UC13 (kể cả quét đầu đọc thẻ từ / mã vạch USB),
 * phím tắt F2 tập trung ô tìm kiếm và gắn sẵn hook cho UC14/UC15 ở Giai đoạn 2–3.
 */
(function () {
    "use strict";

    document.addEventListener("DOMContentLoaded", function () {
        const searchInput = document.getElementById("uc13SearchInput");
        const clearBtn = document.getElementById("uc13ClearBtn");
        const toastEl = document.getElementById("pharmacyToast");
        let toastTimer = null;

        function showToast(message) {
            if (!toastEl) {
                return;
            }
            toastEl.textContent = message;
            toastEl.classList.add("visible");
            if (toastTimer) {
                window.clearTimeout(toastTimer);
            }
            toastTimer = window.setTimeout(function () {
                toastEl.classList.remove("visible");
            }, 4000);
        }

        document.addEventListener("keydown", function (event) {
            if (event.key === "F2" && searchInput) {
                event.preventDefault();
                searchInput.focus();
                searchInput.select();
            }
        });

        if (clearBtn && searchInput) {
            clearBtn.addEventListener("click", function () {
                searchInput.value = "";
                searchInput.focus();
            });
        }

        const searchForm = document.getElementById("uc13SearchForm");
        if (searchForm && searchInput) {
            searchForm.addEventListener("submit", function () {
                searchInput.value = searchInput.value.trim();
            });
        }

        document.querySelectorAll("[data-stage-notice]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                if (btn.disabled) {
                    return;
                }
                const message = btn.getAttribute("data-stage-notice");
                if (message) {
                    showToast(message);
                }
            });
        });
    });
})();
