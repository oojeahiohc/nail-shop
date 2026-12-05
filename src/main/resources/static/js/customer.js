{
    const endpoint = '/api/customers';

    // 공통 CSRF 헤더 및 토큰 조회
    const header = document.querySelector('meta[name="_csrf_header"]').content;
    const token = document.querySelector('meta[name="_csrf"]').content;

    // API 요청 및 오류 응답 처리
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

    // 등록 및 수정 요청 본문 구성 (빈 특이사항은 null)
    function save(url, method, form) {
        const fields = form.elements;
        return request(url, {
            method,
            headers: {
                'Content-Type': 'application/json',
                [header]: token
            },
            body: JSON.stringify({
                name: fields.name.value.trim(),
                phone: fields.phone.value.trim(),
                notes: fields.notes.value.trim() || null
            })
        });
    }

    // 조회 결과 표시 형식
    function membershipText(customer) {
        return customer.has_membership ? '보유' : '미보유';
    }

    function balanceText(customer) {
        return customer.available_balance.toLocaleString('ko-KR') + '원';
    }

    function visitText(customer) {
        // 서버에서 전달한 매장 기준 날짜만 표시
        return customer.last_visit_at?.slice(0, 10) || '-';
    }

    const listPage = document.querySelector('#customer-list-page');
    const detailPage = document.querySelector('#customer-detail-page');

    // 고객 목록 화면 (SCR-06)
    if (listPage) {
        const search = document.querySelector('#customer-search');
        const tbody = document.querySelector('#customer-list');
        const message = document.querySelector('#list-message');
        const info = document.querySelector('#page-info');
        const previous = document.querySelector('#prev-page');
        const next = document.querySelector('#next-page');
        const registration = document.querySelector('#customer-registration');
        const form = document.querySelector('#customer-create-form');
        const createMessage = document.querySelector('#create-message');
        const saveButton = form.querySelector('[type="submit"]');

        // URL 검색 조건과 페이지를 유지 (새로고침 및 뒤로 가기 지원)
        const params = new URLSearchParams(location.search);
        const q = params.get('q') ?? '';
        const page = params.get('page') ?? '1';
        search.elements.q.value = q;

        function goToPage(target) {
            const query = new URLSearchParams({ q, page: String(target) });
            location.href = '/customers?' + query;
        }

        async function loadCustomers() {
            message.textContent = '조회 중입니다.';
            const query = new URLSearchParams({ q, page });
            const data = await request(endpoint + '?' + query);

            tbody.replaceChildren();

            for (const customer of data.items) {
                const row = tbody.insertRow();

                // 고객명 링크로 상세 화면 이동 (입력값은 텍스트로 표시)
                const link = document.createElement('a');
                link.href = '/customers/' + customer.id;
                link.textContent = customer.name;
                row.insertCell().append(link);

                for (const value of [
                    customer.phone, membershipText(customer),
                    balanceText(customer), visitText(customer)
                ]) {
                    row.insertCell().textContent = value;
                }
            }

            // 검색 결과 없음과 존재하지 않는 페이지 구분
            if (data.total_count === 0) {
                message.textContent = '검색 결과가 없습니다.';
                info.textContent = '0건';
            } else if (data.page > data.total_pages) {
                message.textContent = '페이지 범위를 벗어났습니다.';
                info.textContent = data.page + ' / ' + data.total_pages;
            } else {
                message.textContent = '전체 ' + data.total_count + '건';
                info.textContent = data.page + ' / ' + data.total_pages;
            }

            // 범위 초과 페이지에서도 마지막 유효 페이지로 이동 가능
            previous.disabled = data.total_pages === 0 || data.page <= 1;
            next.disabled = data.page >= data.total_pages;
            previous.onclick = () => goToPage(
                Math.min(data.page - 1, data.total_pages));
            next.onclick = () => goToPage(data.page + 1);
        }

        // 등록 폼 닫기 및 초기화
        document.querySelector('#customer-close').addEventListener('click', () => {
            form.reset();
            createMessage.textContent = '';
            registration.open = false;
            registration.querySelector('summary').focus();
        });

        // 신규 고객 등록
        form.addEventListener('submit', async event => {
            event.preventDefault();
            saveButton.disabled = true;
            createMessage.textContent = '';

            try {
                const customer = await save(endpoint, 'POST', form);

                // 등록 결과의 고객 ID를 이용해 상세 화면 이동
                location.href = '/customers/' + customer.id;
            } catch (error) {
                createMessage.textContent = error.message;
            } finally {
                saveButton.disabled = false;
            }
        });

        loadCustomers().catch(error => {
            message.textContent = error.message;
        });
    }

    // 고객 상세 화면 (SCR-07)
    if (detailPage) {
        const url = endpoint + '/' + detailPage.dataset.customerId;
        const form = document.querySelector('#customer-update-form');
        const fields = form.elements;
        const message = document.querySelector('#detail-message');
        const summary = document.querySelector('#customer-summary');
        const saveButton = form.querySelector('[type="submit"]');

        // 실제 서버 응답을 입력 폼과 고객 요약 정보에 표시
        function render(customer) {
            fields.name.value = customer.name;
            fields.phone.value = customer.phone;
            fields.notes.value = customer.notes ?? '';

            document.querySelector('#has-membership').textContent =
                membershipText(customer);
            document.querySelector('#available-balance').textContent =
                balanceText(customer);
            document.querySelector('#last-visit').textContent =
                visitText(customer);

            form.hidden = false;
            summary.hidden = false;
        }

        // 고객 상세 정보 최초 조회
        async function loadCustomer() {
            message.textContent = '조회 중입니다.';
            render(await request(url));
            message.textContent = '';
        }

        // 고객 정보 수정
        form.addEventListener('submit', async event => {
            event.preventDefault();
            saveButton.disabled = true;
            message.textContent = '';

            try {
                // PUT 응답의 실제 저장 결과로 화면 갱신
                render(await save(url, 'PUT', form));
                message.textContent = '저장되었습니다.';
            } catch (error) {
                message.textContent = error.message;
            } finally {
                saveButton.disabled = false;
            }
        });

        // 조회 실패 시 수정 폼은 숨긴 상태 유지
        loadCustomer().catch(error => {
            message.textContent = error.message;
        });
    }
}