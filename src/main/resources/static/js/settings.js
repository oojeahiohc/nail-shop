// 사용자 계정 관리
{
    // 화면 요소 및 CSRF 토큰 조회
    const form = document.querySelector('#user-form');
    const fields = form.elements;
    const list = document.querySelector('#user-list');
    const title = document.querySelector('#user-form-title');
    const message = document.querySelector('#user-message');
    const saveButton = form.querySelector('[type="submit"]');
    const header = document.querySelector('meta[name="_csrf_header"]').content;
    const token = document.querySelector('meta[name="_csrf"]').content;

    // API 요청 및 응답 처리
    async function request(url, options = {}) {
        const response = await fetch(url, options);

        // 로그인 세션 만료 시 로그인 화면으로 이동
        if (response.status === 401) {
            location.href = '/login';
            throw new Error('로그인이 필요합니다.');
        }

        // API 오류 응답 및 입력값 검증 메시지 처리
        if (!response.ok) {
            const error = await response.json();
            const details = error.field_errors?.map(field => field.message).join(' ');
            throw new Error(details || error.message || '요청 처리에 실패했습니다.');
        }

        return response.json();
    }

    // 입력 폼을 신규 등록 상태로 초기화
    function resetForm() {
        form.reset();
        fields.id.value = '';
        fields.password.required = true;
        title.textContent = '신규 등록';
    }

    // 전체 사용자 계정 목록 조회 및 화면 표시
    async function loadUsers() {
        const users = await request('/api/users');

        // 기존 목록 제거
        list.replaceChildren();

        // 사용자별 테이블 행 생성
        for (const user of users) {
            const row = list.insertRow();

            // 사용자 입력값을 HTML이 아닌 텍스트로 표시
            for (const value of [user.username, user.name,
            user.role === 'ADMIN' ? '관리자' : '직원']) {
                row.insertCell().textContent = value;
            }

            // 수정 버튼 생성
            const button = document.createElement('button');
            button.type = 'button';
            button.textContent = '수정';
            button.setAttribute('aria-label', user.username + ' 수정');

            // 수정 버튼 클릭 시 기존 계정 정보를 입력 폼에 설정
            button.addEventListener('click', () => {
                fields.id.value = user.id;
                fields.username.value = user.username;
                fields.name.value = user.name;
                fields.role.value = user.role;

                // 계정 수정 시 비밀번호 입력은 선택 사항
                fields.password.value = '';
                fields.password.required = false;

                title.textContent = '수정';
                message.textContent = '';
                fields.username.focus();
            });

            row.insertCell().append(button);
        }
    }

    // 초기화 버튼 클릭 시 신규 등록 상태로 전환
    document.querySelector('#user-reset').addEventListener('click', () => {
        resetForm();
        message.textContent = '';
        fields.username.focus();
    });

    // 사용자 계정 등록 및 수정
    form.addEventListener('submit', async event => {
        // 기본 폼 제출 및 페이지 이동 방지
        event.preventDefault();

        // 수정 대상 ID 및 요청 데이터 구성
        const id = fields.id.value;
        const body = {
            username: fields.username.value.trim(),
            name: fields.name.value.trim(),
            role: fields.role.value,
            password: fields.password.value
        };

        // 중복 제출 방지 및 기존 메시지 초기화
        saveButton.disabled = true;
        message.textContent = '';

        try {
            // ID가 있으면 PUT 수정, 없으면 POST 등록
            await request(id ? '/api/users/' + id : '/api/users', {
                method: id ? 'PUT' : 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    [header]: token
                },
                body: JSON.stringify(body)
            });

            // 저장 성공 후 입력 폼 초기화
            resetForm();

            // 저장된 계정 목록 재조회
            // 본인의 권한이 변경된 경우 401 수신 후 로그인 이동
            try {
                await loadUsers();
                message.textContent = '저장되었습니다.';
            } catch (error) {
                message.textContent = '저장되었으나 목록을 불러오지 못했습니다.';
            }

        } catch (error) {
            // 등록 및 수정 실패 메시지 표시
            message.textContent = error.message;

        } finally {
            // 요청 종료 후 저장 버튼 활성화
            saveButton.disabled = false;
        }
    });

    // 페이지 진입 시 사용자 계정 목록 조회
    loadUsers().catch(error => {
        message.textContent = error.message;
    });
}


// 시술 항목 및 회원권 상품 관리
// data-catalog 속성이 있는 두 영역에 동일한 관리 로직 적용
document.querySelectorAll('[data-catalog]').forEach(section => {
    // 영역별 API 주소 및 추가 입력 필드명 조회
    const endpoint = section.dataset.catalog;
    const extra = section.dataset.extra;

    // 현재 영역의 화면 요소 조회
    const form = section.querySelector('form');
    const tbody = section.querySelector('tbody');
    const message = section.querySelector('[role="status"]');
    const legend = form.querySelector('legend');
    const saveButton = form.querySelector('[type="submit"]');
    const resetButton = form.querySelector('[data-reset]');
    const fields = form.elements;

    // CSRF 헤더명 및 토큰 조회
    const header = document.querySelector('meta[name="_csrf_header"]').content;
    const token = document.querySelector('meta[name="_csrf"]').content;

    // 입력 폼을 신규 등록 상태로 초기화
    function resetForm() {
        form.reset();
        fields.id.value = '';
        legend.textContent = '신규 등록';
    }

    // API 요청 및 응답 처리
    async function request(url, options = {}) {
        const response = await fetch(url, options);

        // 로그인 세션 만료 시 로그인 화면으로 이동
        if (response.status === 401) {
            location.href = '/login';
            throw new Error('로그인이 필요합니다.');
        }

        // API 오류 응답 및 입력값 검증 메시지 처리
        if (!response.ok) {
            const error = await response.json();
            const details = error.field_errors?.map(field => field.message).join(' ');
            throw new Error(details || error.message || '요청 처리에 실패했습니다.');
        }

        return response.json();
    }

    // 시술 항목 또는 회원권 상품 목록 조회 및 화면 표시
    async function load() {
        const items = await request(endpoint);

        // 기존 목록 제거
        tbody.replaceChildren();

        // 등록된 항목이 없는 경우 안내 메시지 표시
        if (items.length === 0) {
            const cell = tbody.insertRow().insertCell();
            cell.colSpan = 4;
            cell.textContent = '등록된 항목이 없습니다.';
            return;
        }

        // 항목별 테이블 행 생성
        for (const item of items) {
            const row = tbody.insertRow();

            // 이름, 가격, 소요 시간 또는 추가 적립액을 텍스트로 표시
            for (const value of [item.name, item.price, item[extra]]) {
                row.insertCell().textContent = value;
            }

            // 수정 버튼 생성
            const button = document.createElement('button');
            button.type = 'button';
            button.textContent = '수정';
            button.setAttribute('aria-label', item.name + ' 수정');

            // 수정 버튼 클릭 시 기존 항목 정보를 입력 폼에 설정
            button.addEventListener('click', () => {
                fields.id.value = item.id;
                fields.name.value = item.name;
                fields.price.value = item.price;

                // 소요 시간 또는 추가 적립액 설정
                fields[extra].value = item[extra];

                legend.textContent = '수정';
                message.textContent = '';
                fields.name.focus();
            });

            row.insertCell().append(button);
        }
    }

    // 초기화 버튼 클릭 시 신규 등록 상태로 전환
    resetButton.addEventListener('click', () => {
        resetForm();
        message.textContent = '';
        fields.name.focus();
    });

    // 시술 항목 또는 회원권 상품 등록 및 수정
    form.addEventListener('submit', async event => {
        // 기본 폼 제출 및 페이지 이동 방지
        event.preventDefault();

        // 수정 대상 ID 조회
        const id = fields.id.value;

        // 요청 데이터 구성 및 숫자 입력값 변환
        const body = {
            name: fields.name.value.trim(),
            price: Number(fields.price.value),

            // 영역에 따라 duration_minutes 또는 bonus_amount 설정
            [extra]: Number(fields[extra].value)
        };

        // 중복 제출 방지 및 기존 메시지 초기화
        saveButton.disabled = true;
        message.textContent = '';

        try {
            // ID가 있으면 PUT 수정, 없으면 POST 등록
            await request(id ? endpoint + '/' + id : endpoint, {
                method: id ? 'PUT' : 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    [header]: token
                },
                body: JSON.stringify(body)
            });

            // 저장 성공 후 입력 폼 초기화
            resetForm();

            // 저장된 목록 재조회
            try {
                await load();
                message.textContent = '저장되었습니다.';
            } catch (error) {
                // 저장은 성공했으나 목록 재조회에 실패한 경우
                message.textContent = '저장되었으나 목록을 불러오지 못했습니다. 새로고침해 주세요.';
            }

        } catch (error) {
            // 등록 및 수정 실패 메시지 표시
            message.textContent = error.message;

        } finally {
            // 요청 종료 후 저장 버튼 활성화
            saveButton.disabled = false;
        }
    });

    // 페이지 진입 시 시술 항목 및 회원권 상품 목록 조회
    load().catch(error => {
        message.textContent = error.message;
    });
});