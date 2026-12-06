{
    const message = document.querySelector('#dashboard-message');
    const labels = {
        BOOKED: '예약', COMPLETED: '완료', CANCELLED: '취소',
        NO_SHOW: '노쇼', REFUNDED: '환불'
    };

    // 당일 일정과 상태별 집계 조회
    async function loadDashboard() {
        const response = await fetch('/api/dashboard');

        if (response.status === 401) {
            location.href = '/login';
            return;
        }

        if (!response.ok) {
            const error = await response.json();
            throw new Error(error.message || '조회에 실패했습니다.');
        }

        const data = await response.json();
        document.querySelector('#dashboard-date').textContent = data.date;
        const counts = document.querySelector('#dashboard-counts');
        counts.replaceChildren();

        for (const item of data.counts) {
            const li = document.createElement('li');
            li.textContent = labels[item.status] + ' ' + item.count + '건';
            counts.append(li);
        }

        const tbody = document.querySelector('#dashboard-list');
        tbody.replaceChildren();

        for (const item of data.reservations) {
            const row = tbody.insertRow();
            const link = document.createElement('a');
            link.href = '/reservations/' + item.id;
            link.textContent = item.start_at.replace('T', ' ').slice(0, 16)
                    + ' ~ ' + item.end_at.replace('T', ' ').slice(0, 16);
            row.insertCell().append(link);

            const status = item.status === 'COMPLETED'
                    && item.payment_status === 'REFUNDED' ? 'REFUNDED' : item.status;

            for (const value of [item.customer_name, item.staff_name,
                    item.service_names.join(', '), labels[status]]) {
                row.insertCell().textContent = value;
            }
        }

        message.textContent = data.reservations.length
                ? '' : '당일 예약이 없습니다.';
    }

    loadDashboard().catch(error => {
        message.textContent = error.message;
    });
}