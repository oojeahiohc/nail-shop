{
    const form = document.querySelector('#user-form');
    const fields = form.elements;
    const list = document.querySelector('#user-list');
    const title = document.querySelector('#user-form-title');
    const message = document.querySelector('#user-message');
    const saveButton = form.querySelector('[type="submit"]');
    const header = document.querySelector('meta[name="_csrf_header"]').content;
    const token = document.querySelector('meta[name="_csrf"]').content;

    async function request(url, options = {}) {
        const response = await fetch(url, options);

        if (response.status === 401) {
            location.href = '/login';
            throw new Error('로그인이 필요합니다.');
        }
        if (!response.ok) {
            const error = await response.json();
            const details = error.field_errors?.map(field => field.message).join(' ');
            throw new Error(details || error.message || '요청 처리에 실패했습니다.');
        }
        return response.json();
    }

    function resetForm() {
        form.reset();
        fields.id.value = '';
        fields.password.required = true;
        title.textContent = '신규 등록';
    }

    async function loadUsers() {
        const users = await request('/api/users');
        list.replaceChildren();

        for (const user of users) {
            const row = list.insertRow();

            for (const value of [user.username, user.name,
                    user.role === 'ADMIN' ? '관리자' : '직원']) {
                row.insertCell().textContent = value;
            }

            const button = document.createElement('button');
            button.type = 'button';
            button.textContent = '수정';
            button.setAttribute('aria-label', user.username + ' 수정');
            button.addEventListener('click', () => {
                fields.id.value = user.id;
                fields.username.value = user.username;
                fields.name.value = user.name;
                fields.role.value = user.role;
                fields.password.value = '';
                fields.password.required = false;
                title.textContent = '수정';
                message.textContent = '';
                fields.username.focus();
            });
            row.insertCell().append(button);
        }
    }

    document.querySelector('#user-reset').addEventListener('click', () => {
        resetForm();
        message.textContent = '';
        fields.username.focus();
    });

    form.addEventListener('submit', async event => {
        event.preventDefault();

        const id = fields.id.value;
        const body = {
            username: fields.username.value.trim(),
            name: fields.name.value.trim(),
            role: fields.role.value,
            password: fields.password.value
        };

        saveButton.disabled = true;
        message.textContent = '';

        try {
            await request(id ? '/api/users/' + id : '/api/users', {
                method: id ? 'PUT' : 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    [header]: token
                },
                body: JSON.stringify(body)
            });

            resetForm();

            // 본인의 권한이 변경된 경우 목록 재조회에서 401 수신 후 로그인 이동
            try {
                await loadUsers();
                message.textContent = '저장되었습니다.';
            } catch (error) {
                message.textContent = '저장되었으나 목록을 불러오지 못했습니다.';
            }
        } catch (error) {
            message.textContent = error.message;
        } finally {
            saveButton.disabled = false;
        }
    });

    loadUsers().catch(error => {
        message.textContent = error.message;
    });
}