/**
 * eHealthCare - Màn hình M13: Thống kê Doanh thu & Lượt khám (UC17)
 *  - Điều phối chế độ thời gian (RANGE / DAY / MONTH / YEAR) & chặn tuNgay > denNgay
 *  - Lọc liên động dropdown Bác sĩ theo Chuyên khoa
 *  - Vẽ biểu đồ cột xếp chồng Chart.js (offline WebJar) so sánh (Tiền khám + Tiền thuốc) vs (Thực thu + BH chi trả)
 *  - Chuyển đổi bảng theo Chuyên khoa / Bác sĩ / Chi tiết Hóa đơn
 */
(function () {
    "use strict";

    document.addEventListener("DOMContentLoaded", function () {
        const modeSelect = document.getElementById("cheDoThoiGian");
        const tuNgayInput = document.getElementById("tuNgay");
        const denNgayInput = document.getElementById("denNgay");
        const specialtySelect = document.getElementById("maChuyenKhoa");
        const doctorSelect = document.getElementById("maBacSi");
        const filterForm = document.getElementById("m13FilterForm");
        const clientError = document.getElementById("m13ClientError");
        const canvas = document.getElementById("m13StackedBarChart");
        const chartEmpty = document.getElementById("m13ChartEmpty");

        let chartInstance = null;

        // 1. Chuyển đổi trường ngày theo chế độ thời gian
        function syncDateFieldsByMode() {
            if (!modeSelect) return;
            const mode = modeSelect.value || "RANGE";
            document.querySelectorAll("[data-mode]").forEach(function (el) {
                const match = el.getAttribute("data-mode") === mode;
                el.hidden = !match;
                el.querySelectorAll("input").forEach(function (inp) {
                    inp.disabled = !match;
                });
            });
        }

        if (modeSelect) {
            modeSelect.addEventListener("change", syncDateFieldsByMode);
            syncDateFieldsByMode();
        }

        // 2. Chặn tuNgay > denNgay ngay tại client (cùng với kiểm tra server)
        if (filterForm) {
            filterForm.addEventListener("submit", function (event) {
                const mode = modeSelect ? modeSelect.value : "RANGE";
                if (mode === "RANGE" && tuNgayInput && denNgayInput && tuNgayInput.value && denNgayInput.value) {
                    if (tuNgayInput.value > denNgayInput.value) {
                        event.preventDefault();
                        if (clientError) {
                            clientError.textContent = "Khoảng thời gian không hợp lệ: Từ ngày không được lớn hơn Đến ngày.";
                            clientError.hidden = false;
                        }
                        tuNgayInput.focus();
                        return;
                    }
                }
                if (clientError) {
                    clientError.hidden = true;
                }
            });
        }

        // 3. Lọc liên động dropdown Bác sĩ theo Chuyên khoa đang chọn
        function syncDoctorOptions() {
            if (!specialtySelect || !doctorSelect) return;
            const selectedSpec = specialtySelect.value;
            let selectedStillVisible = false;

            Array.from(doctorSelect.options).forEach(function (opt) {
                if (!opt.value) {
                    opt.hidden = false;
                    return;
                }
                const docSpec = opt.getAttribute("data-specialty") || "";
                const show = !selectedSpec || docSpec === selectedSpec;
                opt.hidden = !show;
                if (show && opt.selected) {
                    selectedStillVisible = true;
                }
            });

            if (doctorSelect.value && !selectedStillVisible) {
                doctorSelect.value = "";
            }
        }

        if (specialtySelect && doctorSelect) {
            specialtySelect.addEventListener("change", syncDoctorOptions);
            syncDoctorOptions();
        }

        // 4. Chuyển tab bảng đối soát chi tiết
        document.querySelectorAll(".m13-table-tab").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const targetId = btn.getAttribute("data-table-tab");
                document.querySelectorAll(".m13-table-tab").forEach(function (b) {
                    b.classList.toggle("active", b === btn);
                });
                document.querySelectorAll(".m13-tab-pane").forEach(function (pane) {
                    pane.hidden = pane.id !== targetId;
                });
            });
        });

        // 5. Đọc dữ liệu chuỗi từ DOM & vẽ biểu đồ cột xếp chồng Chart.js
        function readSeries(groupKey) {
            let elements;
            if (groupKey === "date") {
                elements = document.querySelectorAll("#m13DateSeries > span");
            } else {
                elements = document.querySelectorAll('[data-series-row="' + groupKey + '"]');
            }

            const labels = [];
            const visits = [];
            const exam = [];
            const drug = [];
            const insurance = [];
            const net = [];

            elements.forEach(function (el) {
                labels.push(el.getAttribute("data-label") || "");
                visits.push(Number(el.getAttribute("data-visits") || 0));
                exam.push(Number(el.getAttribute("data-exam") || 0));
                drug.push(Number(el.getAttribute("data-drug") || 0));
                insurance.push(Number(el.getAttribute("data-ins") || 0));
                net.push(Number(el.getAttribute("data-net") || 0));
            });

            return { labels, visits, exam, drug, insurance, net };
        }

        function formatVnd(val) {
            return new Intl.NumberFormat("vi-VN").format(Math.round(val || 0)) + " VNĐ";
        }

        function renderChart(groupKey) {
            if (!canvas) return;
            const series = readSeries(groupKey);
            const hasData = series.labels.length > 0;

            canvas.hidden = !hasData;
            if (chartEmpty) {
                chartEmpty.hidden = hasData;
            }
            if (!hasData || typeof window.Chart === "undefined") {
                return;
            }

            if (chartInstance) {
                chartInstance.destroy();
            }

            chartInstance = new window.Chart(canvas.getContext("2d"), {
                type: "bar",
                data: {
                    labels: series.labels,
                    datasets: [
                        {
                            label: "Tiền khám",
                            data: series.exam,
                            backgroundColor: "#2563eb",
                            borderRadius: 4,
                            stack: "tongChiPhi"
                        },
                        {
                            label: "Tiền thuốc",
                            data: series.drug,
                            backgroundColor: "#0ea5e9",
                            borderRadius: 4,
                            stack: "tongChiPhi"
                        },
                        {
                            label: "Thực thu (T - B)",
                            data: series.net,
                            backgroundColor: "#dc2626",
                            borderRadius: 4,
                            stack: "phanBoThanhToan"
                        },
                        {
                            label: "BH chi trả (B)",
                            data: series.insurance,
                            backgroundColor: "#16a34a",
                            borderRadius: 4,
                            stack: "phanBoThanhToan"
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    interaction: {
                        mode: "index",
                        intersect: false
                    },
                    plugins: {
                        legend: {
                            position: "top",
                            labels: {
                                usePointStyle: true,
                                font: { size: 12.5, weight: "600" }
                            }
                        },
                        tooltip: {
                            callbacks: {
                                title: function (items) {
                                    if (!items || !items.length) return "";
                                    const idx = items[0].dataIndex;
                                    return series.labels[idx] + " (" + series.visits[idx] + " lượt khám)";
                                },
                                label: function (ctx) {
                                    return " " + ctx.dataset.label + ": " + formatVnd(ctx.parsed.y);
                                }
                            }
                        }
                    },
                    scales: {
                        x: {
                            stacked: true,
                            grid: { display: false }
                        },
                        y: {
                            stacked: true,
                            beginAtZero: true,
                            ticks: {
                                callback: function (value) {
                                    return new Intl.NumberFormat("vi-VN").format(value) + " đ";
                                }
                            }
                        }
                    }
                }
            });
        }

        document.querySelectorAll(".m13-tab-pill").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const groupKey = btn.getAttribute("data-chart-group") || "specialty";
                document.querySelectorAll(".m13-tab-pill").forEach(function (b) {
                    b.classList.toggle("active", b === btn);
                });
                renderChart(groupKey);
            });
        });

        renderChart("specialty");
    });
})();
