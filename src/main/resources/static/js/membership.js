{
    const endpoint = '/api/memberships';
    const header = document.querySelector('meta[name="_csrf_header"]').content;
    const token = document.querySelector('meta[name="_csrf"]').content;
    const $ = selector => document.querySelector(selector);
    const money = value => value.toLocaleString('ko-KR') + '원';
    const statuses = {
        ACTIVE: '사용 가능', EXHAUSTED: '소진',
        EXPIRED: '만료', REFUNDED: '환불'
    };
    const methods = { CASH: '현금', CARD: '카드', TRANSFER: '계좌이체' };

    // 공통 API 요청 및 오류 코드 보존
    async function request(url, options = {}) {
        const response = await fetch(url, options);
        if (response.status === 401) {
            location.href = '/login';
            throw new Error('로그인이 필요합니다.');
        }
        if (!response.ok) {
            const error = await response.json();
            const details = error.field_errors?.map(field => field.message).join(' ');
            const failure = new Error(details || error.message || '요청 처리에 실패했습니다.');
            failure.code = error.code;
            throw failure;
        }
        return response.json();
    }

    function post(url, body) {
        return request(url, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                [header]: token
            },
            body: JSON.stringify(body)
        });
    }

    // URL의 고객 선택 조건 및 이력 페이지 유지
    const params = new URLSearchParams(location.search);
    const customerId = params.get('customer_id');
    const page = params.get('page') ?? '1';

    function goToPage(target, id = customerId) {
        const query = new URLSearchParams({ page: String(target) });
        if (id !== null) {
            query.set('customer_id', id);
        }
        location.href = '/memberships?' + query;
    }

    // 고객 검색 및 20건 단위 선택 목록
    const search = $('#customer-search-form');
    const customerMessage = $('#customer-message');
    const customerResults = $('#customer-results');
    let keyword = '';

    async function searchCustomers(target) {
        customerMessage.textContent = '조회 중입니다.';
        const query = new URLSearchParams({ q: keyword, page: String(target) });
        const data = await request('/api/customers?' + query);

        customerResults.replaceChildren();
        for (const customer of data.items) {
            const item = document.createElement('li');
            const button = document.createElement('button');
            button.type = 'button';
            button.textContent = customer.name + ' / ' + customer.phone;
            button.addEventListener('click', () => goToPage(1, customer.id));
            item.append(button);
            customerResults.append(item);
        }

        customerMessage.textContent = data.total_count === 0
            ? '검색 결과가 없습니다.' : '전체 ' + data.total_count + '건';
        $('#customer-page').textContent = data.total_pages === 0
            ? '0건' : data.page + ' / ' + data.total_pages;
        $('#customer-prev').disabled = data.page <= 1;
        $('#customer-next').disabled = data.page >= data.total_pages;
        $('#customer-prev').onclick = () => runSearch(data.page - 1);
        $('#customer-next').onclick = () => runSearch(data.page + 1);
    }

    function runSearch(target) {
        searchCustomers(target).catch(error => {
            customerMessage.textContent = error.message;
        });
    }

    search.addEventListener('submit', event => {
        event.preventDefault();
        keyword = search.elements.q.value.trim();
        runSearch(1);
    });

    // 구매 및 충전 이력 조회
    const tbody = $('#purchase-list');
    const listMessage = $('#purchase-list-message');
    const detail = $('#purchase-detail');
    const refundForm = $('#refund-form');
    const refundMessage = $('#refund-message');
    const refundButton = refundForm.querySelector('[type="submit"]');
    let selectedPurchase = null;

    async function loadPurchases() {
        listMessage.textContent = '조회 중입니다.';
        const query = new URLSearchParams({ page });
        if (customerId !== null) {
            query.set('customer_id', customerId);
        }

        const data = await request(endpoint + '?' + query);
        tbody.replaceChildren();

        for (const item of data.items) {
            const row = tbody.insertRow();

            // 사용자 입력값은 HTML이 아닌 텍스트로 표시
            for (const value of [
                item.customer_name, item.product_name, money(item.paid_amount),
                money(item.bonus_amount), money(item.available_amount),
                item.expires_at.slice(0, 10), statuses[item.status]
            ]) {
                row.insertCell().textContent = value;
            }

            const button = document.createElement('button');
            button.type = 'button';
            button.textContent = '상세';
            button.setAttribute('aria-label', item.customer_name + ' ' + item.product_name + ' 상세');
            button.addEventListener('click', () => {
                refundMessage.textContent = '';
                showPurchase(item);
            });
            row.insertCell().append(button);
        }

        // 결과 없음과 페이지 범위 초과 구분
        listMessage.textContent = data.total_count === 0
            ? '구매 이력이 없습니다.'
            : data.page > data.total_pages
                ? '페이지 범위를 벗어났습니다.'
                : '전체 ' + data.total_count + '건';

        $('#purchase-page').textContent = data.total_pages === 0
            ? '0건' : data.page + ' / ' + data.total_pages;
        $('#purchase-prev').disabled = data.total_pages === 0 || data.page <= 1;
        $('#purchase-next').disabled = data.page >= data.total_pages;
        $('#purchase-prev').onclick = () => goToPage(
            Math.min(data.page - 1, data.total_pages));
        $('#purchase-next').onclick = () => goToPage(data.page + 1);
    }

    let usageSequence = 0;

    // 선택 구매 건과 페이지에 해당하는 실제 차감 이력 조회
    async function loadUsages(id, page) {
        const sequence = ++usageSequence;
        const message = $('#usage-message');
        message.textContent = '조회 중입니다.';
        const data = await request(endpoint + '/' + id + '/usages?page=' + page);

        // 이전에 선택한 구매 건의 늦은 응답 무시
        if (sequence !== usageSequence || selectedPurchase?.id !== id) return;

        const list = $('#usage-list');
        list.replaceChildren();

        for (const item of data.items) {
            const row = list.insertRow();
            row.insertCell().textContent = item.used_at.replace('T', ' ').slice(0, 16);
            row.insertCell().textContent = money(item.amount);

            const link = document.createElement('a');
            link.href = '/reservations/' + item.reservation_id;
            link.textContent = '예약 상세';
            row.insertCell().append(link);
        }

        message.textContent = data.total_count === 0
            ? '차감 이력이 없습니다.'
            : data.page > data.total_pages ? '페이지 범위를 벗어났습니다.'
                : '전체 ' + data.total_count + '건';

        $('#usage-page').textContent = data.total_pages === 0
            ? '0건' : data.page + ' / ' + data.total_pages;

        const previous = $('#usage-prev');
        const next = $('#usage-next');
        previous.disabled = data.total_pages === 0 || data.page <= 1;
        next.disabled = data.page >= data.total_pages;

        previous.onclick = () => refreshUsages(id,
            Math.min(data.page - 1, data.total_pages));
        next.onclick = () => refreshUsages(id, data.page + 1);
    }

    function refreshUsages(id, page) {
        loadUsages(id, page).catch(error => {
            if (selectedPurchase?.id === id) {
                $('#usage-message').textContent = error.message;
            }
        });
    }

    // 선택 구매 건의 원본 잔액 및 환불 이력 표시
    function showPurchase(item) {
        selectedPurchase = item;
        const info = $('#purchase-info');
        info.replaceChildren();

        for (const [label, value] of [
            ['구매 번호', item.id],
            ['고객', item.customer_name],
            ['상품', item.product_name],
            ['최초 실결제액', money(item.paid_amount)],
            ['추가 적립액', money(item.bonus_amount)],
            ['원본 잔액', money(item.remaining_amount)],
            ['사용 가능액', money(item.available_amount)],
            ['수납 수단', methods[item.payment_method]],
            ['구매 시각', item.purchased_at],
            ['만료 기준', item.expires_at],
            ['상태', statuses[item.status]],
            ['만료 시각', item.expired_at ?? '-'],
            ['환불액', item.refund_amount === null ? '-' : money(item.refund_amount)],
            ['환불 수단', methods[item.refund_method] ?? '-'],
            ['환불 사유', item.refund_reason ?? '-'],
            ['환불 시각', item.refunded_at ?? '-'],
            ['환불 담당자 ID', item.refunded_by ?? '-']
        ]) {
            const dt = document.createElement('dt');
            const dd = document.createElement('dd');
            dt.textContent = label;
            dd.textContent = value;
            info.append(dt, dd);
        }

        const limit = Math.min(item.paid_amount, item.remaining_amount);
        $('#refund-limit').textContent = '환불 상한: ' + money(limit);
        refundForm.reset();
        refundForm.elements.refund_amount.max = Math.min(limit, Number.MAX_SAFE_INTEGER);
        refundForm.hidden = item.status !== 'ACTIVE' || item.available_amount <= 0;
        detail.hidden = false;
		$('#usage-list').replaceChildren();
		$('#usage-page').textContent = '';
		$('#usage-prev').disabled = true;
		$('#usage-next').disabled = true;
		refreshUsages(item.id, 1);
    }

    // 회원권 자체 환불 (서버에서 상태와 환불 상한 재검증)
    refundForm.addEventListener('submit', async event => {
        event.preventDefault();
        if (!selectedPurchase) return;

        const fields = refundForm.elements;
        const body = {
            refund_amount: Number(fields.refund_amount.value),
            refund_method: fields.refund_method.value,
            refund_reason: fields.refund_reason.value.trim()
        };

        if (!confirm('환불 기록을 저장하면 해당 구매 건의 남은 잔액을 사용할 수 없습니다. 계속하시겠습니까?')) {
            return;
        }

        refundButton.disabled = true;
        refundMessage.textContent = '';

        try {
            const item = await post(endpoint + '/' + selectedPurchase.id + '/refund', body);
            showPurchase(item);

            try {
                await loadPurchases();
                refundMessage.textContent = '환불 기록이 저장되었습니다.';
            } catch (error) {
                refundMessage.textContent = '환불은 저장되었으나 목록 조회에 실패했습니다. 새로고침해 주세요.';
            }
        } catch (error) {
            refundMessage.textContent = error.message;
        } finally {
            refundButton.disabled = false;
        }
    });

    // 고객 및 상품 선택, 직원 확정 적립액 계산
    const form = $('#purchase-form');
    const fields = form.elements;
    const fieldset = $('#purchase-fields');
    const productSelect = $('#product');
    const message = $('#purchase-message');
    const saveButton = form.querySelector('[type="submit"]');
    let products = [];
    let selectedProduct = null;
    let pending = null;

    async function loadProducts() {
        products = await request('/api/membership-products');
        productSelect.replaceChildren(new Option('선택', ''));
        for (const product of products) {
            productSelect.add(new Option(product.name, product.id));
        }
    }

    function updateInitialAmount() {
        const bonus = Number(fields.bonus_amount.value);
        const total = selectedProduct ? selectedProduct.price + bonus : NaN;
        $('#initial-amount').textContent = selectedProduct
            && fields.bonus_amount.value !== ''
            && Number.isSafeInteger(bonus) && bonus >= 0
            && Number.isSafeInteger(total)
            ? money(total) : '-';
    }

    function selectProduct() {
        selectedProduct = products.find(product => String(product.id) === productSelect.value) ?? null;

        // 상품 기본 적립액을 설정하되 직원이 수정 가능
        fields.bonus_amount.value = selectedProduct ? selectedProduct.bonus_amount : '';
        $('#paid-amount').textContent = selectedProduct ? money(selectedProduct.price) : '-';
        updateInitialAmount();
    }

    productSelect.addEventListener('change', selectProduct);
    fields.bonus_amount.addEventListener('input', updateInitialAmount);

    // 동일 입력값으로 재시도하는 동안 동일 요청 키 유지
    form.addEventListener('submit', async event => {
        event.preventDefault();
        if (!selectedProduct || customerId === null) return;

        const bonus = Number(fields.bonus_amount.value);
        if (!Number.isSafeInteger(selectedProduct.price)
            || !Number.isSafeInteger(bonus) || bonus < 0
            || !Number.isSafeInteger(selectedProduct.price + bonus)) {
            message.textContent = '적립 금액을 확인해 주세요.';
            return;
        }

        const body = {
            customer_id: Number(customerId),
            product_id: selectedProduct.id,
            expected_price: selectedProduct.price,
            bonus_amount: bonus,
            payment_method: fields.payment_method.value
        };

        // 응답 유실 후 동일 요청을 재전송해도 이중 구매 방지
        const signature = JSON.stringify(body);
        if (!pending || pending.signature !== signature) {
            pending = { signature, key: crypto.randomUUID() };
        }
        body.request_key = pending.key;

        saveButton.disabled = true;
        message.textContent = '';

        try {
            const item = await post(endpoint, body);
            pending = null;
            form.reset();
            selectProduct();
            showPurchase(item);
            refundMessage.textContent = '';

            try {
                await loadPurchases();
                message.textContent = '구매 기록이 저장되었습니다.';
            } catch (error) {
                message.textContent = '구매는 저장되었으나 목록 조회에 실패했습니다. 새로고침해 주세요.';
            }
        } catch (error) {
            if (error.code === 'PAYMENT_DATA_CHANGED') {
                // 가격 변경 시 최신 상품 정보 재조회, 자동 재결제 금지
                try {
                    const productId = productSelect.value;
                    await loadProducts();
                    productSelect.value = productId;
                    selectProduct();
                    pending = null;
                    message.textContent = '상품 가격이 변경되었습니다. 판매 금액과 적립액을 다시 확인해 주세요.';
                } catch (refreshError) {
                    message.textContent = '상품 정보를 불러오지 못했습니다. 새로고침해 주세요.';
                }
            } else if (error.code === 'DUPLICATE_REQUEST') {
                message.textContent = '이미 처리된 요청입니다. 구매 이력을 확인해 주세요.';
                try {
                    await loadPurchases();
                } catch (refreshError) {
                    message.textContent += ' 목록 조회에 실패했습니다. 새로고침해 주세요.';
                }
            } else {
                message.textContent = error.message + ' 저장 결과가 불확실하면 구매 이력을 먼저 확인해 주세요.';
            }
        } finally {
            saveButton.disabled = false;
        }
    });

    // 선택 고객 확인 후 구매 폼 활성화, 전체 이력 조회는 고객 선택 없이 가능
    async function initialize() {
        if (customerId !== null) {
            const customer = await request('/api/customers/' + encodeURIComponent(customerId));
            $('#selected-customer').textContent =
                customer.name + ' / ' + customer.phone;
        }

        await loadPurchases();

        if (customerId !== null) {
            try {
                await loadProducts();
                fieldset.disabled = false;
            } catch (error) {
                message.textContent = error.message;
            }
        }
    }

    initialize().catch(error => {
        listMessage.textContent = error.message;
    });
}