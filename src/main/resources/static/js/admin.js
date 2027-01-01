(() => {
    const notice = document.querySelector('.admin .notice');
    function message(element, text, error = false) {
        element.textContent = text;
        element.classList.toggle('error', error);
        element.hidden = false;
    }

    const saved = sessionStorage.getItem('admin-saved');
    if (saved) {
        message(notice, saved);
        sessionStorage.removeItem('admin-saved');
    }

    document.querySelectorAll('[data-open]').forEach(button => {
        button.addEventListener('click', () => {
            const dialog = document.getElementById(button.dataset.open);
            const form = dialog.querySelector('form');
            form.reset();
            if (dialog.id === 'duty') form.elements.id.value = '';
            dialog.querySelector('h2').textContent = button.dataset.title;
            for (const field of form.elements) {
                if (field.name && Object.hasOwn(button.dataset, field.name)) {
                    field.value = button.dataset[field.name];
                }
            }
            if (form.elements.create) {
                form.elements.create.value = String(!button.dataset.id);
                form.elements.id.readOnly = !!button.dataset.id;
            }
            if (form.elements.initialStock) {
                form.elements.initialStock.disabled = !!button.dataset.id;
                form.querySelector('[data-initial]').hidden = !!button.dataset.id;
            }
            if (dialog.id === 'duty') form.dataset.fixedRoom = button.dataset.room && !button.dataset.id ? 'yes' : '';
            dialog.showModal();
        });
    });

    document.querySelectorAll('[data-close]').forEach(button =>
        button.addEventListener('click', () => button.closest('dialog').close()));
    const doctor = document.querySelector('#duty select[name="doctor"]');
    doctor?.addEventListener('change', () => {
        if (!doctor.form.dataset.fixedRoom) doctor.form.elements.room.value = doctor.selectedOptions[0]?.dataset.room || '';
    });
    function normalize(text) {
        return text.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd').trim();
    }
    document.querySelectorAll('[data-search]').forEach(search => {
        const section = search.closest('section');
        const filters = Array.from(section.querySelectorAll('[data-filter]'));
        const rows = Array.from(section.querySelectorAll('[data-row]'));
        function filter() {
            const needle = normalize(search.value);
            let count = 0;
            for (const row of rows) {
                row.hidden = !normalize(row.dataset.text).includes(needle)
                    || filters.some(f => f.value && f.value !== row.dataset[f.dataset.filter]);
                if (!row.hidden) count++;
            }
            section.querySelector('[data-empty]').hidden = count > 0;
        }
        search.addEventListener('input', filter);
        filters.forEach(f => f.addEventListener('change', filter));
        filter();
    });

    document.querySelectorAll('form[data-save]').forEach(form => {
        let feedback = notice;
        if (form.closest('dialog')) {
            feedback = document.createElement('p');
            feedback.className = 'notice wide';
            feedback.setAttribute('role', 'alert');
            feedback.hidden = true;
            form.querySelector('.buttons').before(feedback);
            form.addEventListener('reset', () => { feedback.hidden = true; });
        }
        form.addEventListener('submit', async event => {
            event.preventDefault();
            if (form.dataset.busy || (form.dataset.confirm && !confirm(form.dataset.confirm))) return;
            form.dataset.busy = 'true';
            const submit = event.submitter;
            if (submit) submit.disabled = true;
            try {
                const response = await fetch(form.action, {
                    method: 'POST',
                    body: new URLSearchParams(new FormData(form))
                });
                if (response.redirected || response.status === 403) {
                    message(feedback, 'Phiên đã hết hạn hoặc bạn không có quyền. Hãy tải lại trang.', true);
                } else if (!response.ok) {
                    const plain = response.headers.get('content-type')?.includes('text/plain');
                    message(feedback, plain ? await response.text() : 'Chưa lưu được. Kiểm tra dữ liệu rồi thử lại.', true);
                } else {
                    const url = new URL(location.href);
                    if (form.elements.day) url.searchParams.set('day', form.elements.day.value);
                    sessionStorage.setItem('admin-saved', 'Đã lưu thay đổi.');
                    location.assign(url);
                    return;
                }
            } catch {
                message(feedback, 'Mất kết nối. Tải lại trang để kiểm tra trước khi gửi lại.', true);
            }
            feedback.scrollIntoView({ block: 'nearest' });
            delete form.dataset.busy;
            if (submit) submit.disabled = false;
        });
    });
})();
