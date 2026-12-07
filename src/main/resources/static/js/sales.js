{
    const $ = selector => document.querySelector(selector);
    const form = $('#sales-form');
    const fields = form.elements;
    const message = $('#sales-message');
    const report = $('#sales-report');
    const button = form.querySelector('[type="submit"]');
    const money = value => value.toLocaleString('ko-KR') + '원';
    const methodNames = {
        CASH: '현금', CARD: '카드', TRANSFER: '계좌이체', MEMBERSHIP: '회원권'
    };

    // 매장 날짜 기준 이번 달 1일부터 오늘까지 기본 조회
    const today = new Intl.DateTimeFormat('sv-SE', {
        timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit'
    }).format(new Date());

    fields.start.value = today.slice(0, 7) + '-01';
    fields.end.value = today;

    // 화면의 포함 종료일을 API의 미포함 종료일로 변환
    function nextDate(value) {
        const date = new Date(value + 'T00:00:00Z');
        date.setUTCDate(date.getUTCDate() + 1);
        return date.toISOString().split('T')[0];
    }

    // 서버 응답 문자열을 HTML로 해석하지 않고 텍스트로 표시
    function renderRows(selector, rows) {
        const tbody = $(selector);
        tbody.replaceChildren();

        for (const values of rows) {
            const row = tbody.insertRow();

            for (const value of values) {
                row.insertCell().textContent = value;
            }
        }
    }

    function render(data) {
        for (const [key, value] of Object.entries(data.totals)) {
            $('#' + key.replaceAll('_', '-')).textContent = money(value);
        }

        renderRows('#sales-trends', data.trends.map(item => [
            data.period === 'MONTH' ? item.period_start.slice(0, 7) : item.period_start,
            money(item.totals.service_receipts),
            money(item.totals.membership_receipts),
            money(item.totals.service_cancellations),
            money(item.totals.membership_refunds),
            money(item.totals.net_receipts),
            money(item.totals.treatment_amount)
        ]));

        renderRows('#sales-services', data.by_service.map(item => [
            item.service_name, money(item.treatment_amount)
        ]));

        renderRows('#sales-methods', data.by_method.map(item => [
            methodNames[item.method], money(item.net_receipts), money(item.treatment_amount)
        ]));

        $('#sales-trends-empty').hidden = data.trends.length > 0;
        $('#sales-services-empty').hidden = data.by_service.length > 0;
        report.hidden = false;
    }

    async function loadSales() {
        report.hidden = true;
        const start = fields.start.value;
        const end = fields.end.value;
        const period = fields.period.value;

        if (!start || !end || start > end
                || start < '1000-01-01' || end > '9999-12-30'
                || start.length !== 10 || end.length !== 10) {
            message.textContent = '조회 기간을 확인해 주세요.';
            return;
        }

        const query = new URLSearchParams({ start, end: nextDate(end), period });
        button.disabled = true;
        message.textContent = '조회 중입니다.';

        try {
            const response = await fetch('/api/sales?' + query);

            if (response.status === 401) {
                location.href = '/login';
                return;
            }

            if (!response.ok) {
                const error = await response.json().catch(() => ({}));
                throw new Error(error.message || '매출 조회에 실패했습니다.');
            }

            const data = await response.json();
            render(data);
            message.textContent = start + ' ~ ' + end + ' 조회 완료';
        } catch (error) {
            message.textContent = error.message;
        } finally {
            button.disabled = false;
        }
    }

    form.addEventListener('submit', event => {
        event.preventDefault();
        if (!button.disabled) loadSales();
    });

    loadSales();
}