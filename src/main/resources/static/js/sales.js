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

    // 기간 재조회 시 기존 차트 제거 후 같은 canvas에 재생성
    function drawChart(id, labels, datasets, horizontal = false) {
        const canvas = $('#' + id);
        Chart.getChart(canvas)?.destroy();

        canvas.parentElement.hidden = labels.length === 0;
        if (!labels.length) return;

        new Chart(canvas, {
            type: 'bar',
            data: { labels, datasets },
            options: {
                locale: 'ko-KR',
                indexAxis: horizontal ? 'y' : 'x',
                responsive: true,
                animation: false,
                scales: {
                    // 취소 및 환불에 의한 음수 실적도 그대로 표시
                    [horizontal ? 'x' : 'y']: {
                        beginAtZero: true,
                        ticks: {
                            callback: value => money(value)
                        }
                    }
                },
                plugins: {
                    tooltip: {
                        callbacks: {
                            label: context => context.dataset.label + ': ' + money(context.raw)
                        }
                    }
                }
            }
        });
    }

    // 서버 집계값 그대로 사용, 브라우저에서 매출 재계산 없음
    function renderCharts(data) {
        const receipts = '#1d4ed8';
        const treatment = '#166534';

        drawChart('sales-trend-chart',
            data.trends.map(item => data.period === 'MONTH'
                ? item.period_start.slice(0, 7) : item.period_start),
            [
                {
                    label: '실제 수납 매출',
                    data: data.trends.map(item => item.totals.net_receipts),
                    backgroundColor: receipts
                },
                {
                    label: '시술 실적',
                    data: data.trends.map(item => item.totals.treatment_amount),
                    backgroundColor: treatment
                }
            ]);

        drawChart('sales-service-chart',
            data.by_service.map(item => item.service_name),
            [
                {
                    label: '시술 실적',
                    data: data.by_service.map(item => item.treatment_amount),
                    backgroundColor: treatment
                }
            ], true);

        drawChart('sales-method-chart',
            data.by_method.map(item => methodNames[item.method]),
            [
                {
                    label: '실제 수납 매출',
                    data: data.by_method.map(item => item.net_receipts),
                    backgroundColor: receipts
                },
                {
                    label: '시술 실적',
                    data: data.by_method.map(item => item.treatment_amount),
                    backgroundColor: treatment
                }
            ]);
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

        const chartMessage = $('#sales-chart-message');
        chartMessage.textContent = '';

        // 차트 로드 실패 시에도 기존 집계 표 사용 가능
        if (!window.Chart) {
            chartMessage.textContent = '차트를 불러오지 못했습니다. 아래 집계 표를 확인해 주세요.';
            return;
        }

        try {
            renderCharts(data);
        } catch (error) {
            for (const id of ['sales-trend-chart', 'sales-service-chart', 'sales-method-chart']) {
                Chart.getChart($('#' + id))?.destroy();
                $('#' + id).parentElement.hidden = true;
            }

            chartMessage.textContent = '차트 표시 오류. 아래 집계 표를 확인해 주세요.';
        }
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