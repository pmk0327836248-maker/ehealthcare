(() => {
    const form = document.getElementById('settings');
    const table = document.getElementById('shifts');
    const notice = document.querySelector('.admin .notice');
    const saved = Array.from(form.querySelectorAll('[data-shift]'), el => el.dataset);
    const submit = form.querySelector('[type=submit]');
    function notify(text, error = false) {
        notice.hidden = false;
        notice.classList.toggle('error', error);
        notice.textContent = text;
        notice.scrollIntoView({block: 'nearest'});
    }
    function count() {
        document.getElementById('count').textContent = '(' + table.rows.length + ')';
        for (const row of table.rows) row.querySelector('button').disabled = table.rows.length === 1;
    }
    function add(values = {}, id = '') {
        const row = document.getElementById('shift-row').content.firstElementChild.cloneNode(true);
        row.dataset.id = id;
        row.querySelector('small').textContent = id || 'Ca mới';
        for (const field of row.querySelectorAll('input')) field.value = values[field.name] || '';
        row.querySelector('button').onclick = () => {
            if (table.rows.length > 1) row.remove();
            count();
        };
        table.append(row);
        count();
        return row;
    }
    for (const c of saved) add(c, c.shift);
    document.getElementById('add-shift').onclick = () => add().querySelector('input').focus();
    document.getElementById('undo').onclick = () => location.reload();
    document.getElementById('defaults').onclick = () => {
        table.replaceChildren();
        for (const c of form.querySelectorAll('[data-default-order]')) {
            add(c.dataset, saved.find(s => s.order === c.dataset.defaultOrder)?.shift);
        }
        for (const field of form.querySelectorAll('[data-default]')) field.value = field.dataset.default;
        form.elements.confirmMove.checked = false;
        notify('Đã điền mặc định vào bản nháp. Chọn Lưu cấu hình để áp dụng.');
    };
    function fields(row) {
        return Object.fromEntries(Array.from(row.querySelectorAll('input'), el => [el.name, el.value]));
    }
    form.onsubmit = async event => {
        event.preventDefault();
        const shifts = Array.from(table.rows, row => ({id: row.dataset.id || null, ...fields(row)}));
        const plans = Array.from(form.querySelectorAll('[data-plan]'), row => ({id: row.dataset.plan, ...fields(row)}));
        const removed = saved.map(s => s.shift).filter(id => !shifts.some(row => id === row.id));
        const question = removed.length ? 'Ngừng áp dụng ' + removed.join(', ') + ' và lưu toàn bộ cấu hình?' : 'Xác nhận lưu cấu hình và ghi nhật ký?';
        if (submit.disabled || !confirm(question)) return;
        const body = JSON.stringify({revision: form.dataset.revision, shifts, plans, removed,
            confirmMove: form.elements.confirmMove.checked});
        submit.disabled = true;
        try {
            const res = await fetch(form.action, {method: 'POST', body,
                headers: {'Content-Type': 'application/json', [form.dataset.header]: form.elements._csrf.value}});
            if (res.redirected || res.status === 403) notify('Phiên đã hết hạn hoặc bạn không có quyền. Hãy tải lại trang.', true);
            else if (!res.ok) notify(res.headers.get('content-type')?.includes('text/plain')
                ? await res.text() : 'Chưa thể lưu. Hãy kiểm tra lại cấu hình.', true);
            else {
                sessionStorage.setItem('admin-saved', 'Đã lưu cấu hình.');
                location.reload();
                return;
            }
        } catch { notify('Mất kết nối. Hãy tải lại để kiểm tra cấu hình trước khi thử lại.', true); }
        submit.disabled = false;
    };
})();
