{
    const $ = selector => document.querySelector(selector);
    const history = $('#payment-history');

    if (history) {
        const listPage = $('#payment-list-page');
        const customerPage = $('#customer-detail-page');
        const reservationPage = $('#reservation-detail-page');
        const params = new URLSearchParams(location.search);

        const customerId = customerPage?.dataset.customerId
            ?? (listPage ? params.get('customer_id') : null);
        const reservationId = reservationPage?.dataset.reservationId ?? null;

        const money = value => value.toLocaleString('ko-KR') + '원';
        const time = value => value ? value.replace('T', ' ').slice(0, 16) : '-';
        const statuses = { PAID: '결제 완료', REFUNDED: '환불' };
        const methods = {
            CASH: '현금', CARD: '카드', TRANSFER: '계좌이체', MEMBERSHIP: '회원권'
        };

        async function request(url) {
            const response = await fetch(url);

            if (response.status === 401) {
                location.href = '/login';
                throw new Error('로그인이 필요합니다.');
            }
            if (!response.ok) {
                const error = await response.json().catch(() => ({}));
                throw new Error(error.message || '조회에 실패했습니다.');
            }
            return response.json();
        }

        // 조회 목록의 서버 페이지 정보로 이전 및 다음 버튼 갱신
        function pagination(prefix, data, refresh) {
            $('#' + prefix + '-page').textContent = data.total_pages === 0
                ? '0건' : data.page + ' / ' + data.total_pages;
            const prev = $('#' + prefix + '-prev');
            const next = $('#' + prefix + '-next');
            prev.disabled = data.total_pages === 0 || data.page <= 1;
            next.disabled = data.page >= data.total_pages;
            prev.onclick = () => refresh(Math.min(data.page - 1, data.total_pages));
            next.onclick = () => refresh(data.page + 1);
        }

        function pageMessage(data) {
            return data.total_count === 0 ? '조회 결과가 없습니다.'
                : data.page > data.total_pages ? '페이지 범위를 벗어났습니다.'
                    : '전체 ' + data.total_count + '건';
        }

        // 결제 당시 원본 정보는 현재 설정 및 실제 시술 변경과 무관
        function showPayment(item) {
            const info = $('#payment-info');
            info.replaceChildren();

            for (const [label, value] of [
                ['결제 번호', item.id],
                ['고객', item.customer_name],
                ['결제 시각', time(item.paid_at)],
                ['결제 회차', item.attempt_no],
                ['상태', statuses[item.status]],
                ['시술 합계', money(item.subtotal_amount)],
                ['할인액', money(item.discount_amount)],
                ['최종 결제액', money(item.total_amount)],
                ['기존 회원권 차감 유지액', money(item.retained_membership_amount)],
                ['실제 수납 취소액', money(item.cancelled_amount)],
                ['현재 유효 금액', money(item.effective_amount)],
                ['결제 담당자 ID', item.paid_by],
                ['취소 사유', item.cancel_reason ?? '-'],
                ['취소 시각', time(item.cancelled_at)],
                ['취소 담당자 ID', item.cancelled_by ?? '-']
            ]) {
                const dt = document.createElement('dt');
                const dd = document.createElement('dd');
                dt.textContent = label;
                dd.textContent = value;
                info.append(dt, dd);
            }

            $('#payment-reservation-link').href = '/reservations/' + item.reservation_id;

            const methodList = $('#payment-method-list');
            methodList.replaceChildren();

            if (!item.methods.length) {
                const li = document.createElement('li');
                li.textContent = '신규 수납 및 차감 없음';
                methodList.append(li);
            }

            for (const method of item.methods) {
                const li = document.createElement('li');
                li.textContent = methods[method.method] + ' ' + money(method.amount);
                methodList.append(li);
            }

            const itemList = $('#payment-item-list');
            itemList.replaceChildren();

            for (const service of item.items) {
                const row = itemList.insertRow();
                for (const value of [
                    service.service_name, money(service.price),
                    money(service.discount_amount), money(service.membership_share),
                    money(service.price - service.discount_amount)
                ]) {
                    row.insertCell().textContent = value;
                }
            }

            $('#payment-detail').hidden = false;
        }

        let historySequence = 0;

        async function loadPayments(page) {
            const sequence = ++historySequence;
            const message = $('#payment-history-message');
            message.textContent = '조회 중입니다.';

            const query = new URLSearchParams({ page: String(page) });
            if (customerId) query.set('customer_id', customerId);
            if (reservationId) query.set('reservation_id', reservationId);

            const data = await request('/api/payments?' + query);
            if (sequence !== historySequence) return;

            const tbody = $('#payment-history-list');
            tbody.replaceChildren();
            $('#payment-detail').hidden = true;

            for (const item of data.items) {
                const row = tbody.insertRow();

                for (const value of [
                    time(item.paid_at), item.customer_name, item.attempt_no,
                    money(item.total_amount), statuses[item.status],
                    money(item.cancelled_amount)
                ]) {
                    row.insertCell().textContent = value;
                }

                const button = document.createElement('button');
                button.type = 'button';
                button.textContent = '상세';
                button.setAttribute('aria-label', item.customer_name + ' 결제 ' + item.id + ' 상세');
                button.addEventListener('click', () => showPayment(item));
                row.insertCell().append(button);
            }

            message.textContent = pageMessage(data);
            pagination('payment-history', data, refreshPayments);

            if (reservationId && data.items.length) showPayment(data.items[0]);
        }

        function refreshPayments(page) {
            loadPayments(page).catch(error => {
                $('#payment-history-message').textContent = error.message;
            });
        }

        // 결제 관리 화면에만 고객 검색 및 선택 기능 연결
        if (listPage) {
            const search = $('#payment-customer-search');
            let keyword = '';
            let searchSequence = 0;

            async function loadCustomers(page) {
                const sequence = ++searchSequence;
                const query = new URLSearchParams({ q: keyword, page: String(page) });
                const data = await request('/api/customers?' + query);
                if (sequence !== searchSequence) return;

                const list = $('#payment-customer-results');
                list.replaceChildren();

                for (const item of data.items) {
                    const li = document.createElement('li');
                    const link = document.createElement('a');
                    link.href = '/payments?' + new URLSearchParams({
                        customer_id: String(item.id)
                    });
                    link.textContent = item.name + ' / ' + item.phone;
                    li.append(link);
                    list.append(li);
                }

                $('#payment-customer-message').textContent = pageMessage(data);
                pagination('payment-customer', data, refreshCustomers);
            }

            function refreshCustomers(page) {
                loadCustomers(page).catch(error => {
                    $('#payment-customer-message').textContent = error.message;
                });
            }

            search.addEventListener('submit', event => {
                event.preventDefault();
                keyword = search.elements.q.value.trim();
                refreshCustomers(1);
            });

            if (customerId) {
                request('/api/customers/' + customerId).then(item => {
                    $('#payment-selected-customer').textContent = item.name + ' / ' + item.phone;
                }).catch(error => {
                    $('#payment-customer-message').textContent = error.message;
                });
            }
        }

        history.hidden = false;
        refreshPayments(1);
    }
}