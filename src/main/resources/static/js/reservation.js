{
    const $ = selector => document.querySelector(selector);
    const endpoint = '/api/reservations';
    const header = $('meta[name="_csrf_header"]').content;
    const token = $('meta[name="_csrf"]').content;
    const labels = {
        BOOKED: '예약', COMPLETED: '완료', CANCELLED: '취소',
        NO_SHOW: '노쇼', REFUNDED: '환불', UNPAID: '미결제', PAID: '결제 완료'
    };

    // 공통 API 요청 및 오류 처리
    async function request(url, options = {}) {
        const response = await fetch(url, options);
        if (response.status === 401) {
            location.href = '/login';
            throw new Error('로그인이 필요합니다.');
        }
        if (!response.ok) {
            const error = await response.json().catch(() => ({}));
            const details = error.field_errors?.map(field => field.message).join(' ');
            const failure = new Error(details || error.message || '요청 처리에 실패했습니다.');
            failure.code = error.code;
            throw failure;
        }
        return response.json();
    }

    function send(url, method, body) {
        return request(url, {
            method,
            headers: { 'Content-Type': 'application/json', [header]: token },
            body: JSON.stringify(body)
        });
    }

    // 매장 기준 날짜 및 날짜 이동 (브라우저 시간대에 의존하지 않음)
    function shopDateTime() {
        const parts = new Intl.DateTimeFormat('sv-SE', {
            timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit',
            day: '2-digit', hour: '2-digit', minute: '2-digit',
            hourCycle: 'h23'
        }).format(new Date());
        return parts.replace(' ', 'T');
    }

    function shiftDate(value, days) {
        const date = new Date(value + 'T00:00:00Z');
        date.setUTCDate(date.getUTCDate() + days);
        return date.toISOString().slice(0, 10);
    }

    function time(value) {
        return value ? value.replace('T', ' ').slice(0, 16) : '-';
    }

    function money(value) {
        return value.toLocaleString('ko-KR') + '원';
    }

    function status(item) {
        return labels[item.status === 'COMPLETED' && item.payment_status === 'REFUNDED'
            ? 'REFUNDED' : item.status];
    }

    function customerText(item) {
        return item.name + ' / ' + item.phone
            + ' / 회원권 ' + (item.has_membership ? '보유' : '미보유')
            + ' / 사용 가능 ' + money(item.available_balance)
            + ' / 최근 방문 ' + (item.last_visit_at?.slice(0, 10) || '-');
    }

    // 예약 목록 행 생성, 고객 입력값은 textContent로 표시
    function renderRows(tbody, items) {
        tbody.replaceChildren();
        for (const item of items) {
            const row = tbody.insertRow();
            const link = document.createElement('a');
            link.href = '/reservations/' + item.id;
            link.textContent = time(item.start_at) + ' ~ ' + time(item.end_at);
            row.insertCell().append(link);

            for (const value of [
                item.customer_name + ' / ' + item.customer_phone,
                item.staff_name, item.service_names.join(', '),
                status(item), time(item.completed_at)
            ]) {
                row.insertCell().textContent = value;
            }
        }
    }

    // 목록 조회 결과와 페이지 이동 버튼 갱신
    function pagination(prefix, data, load) {
        const previous = $('#' + prefix + '-prev');
        const next = $('#' + prefix + '-next');
        $('#' + prefix + '-page').textContent = data.total_pages === 0
            ? '0건' : data.page + ' / ' + data.total_pages;
        previous.disabled = data.total_pages === 0 || data.page <= 1;
        next.disabled = data.page >= data.total_pages;
        previous.onclick = () => load(Math.min(data.page - 1, data.total_pages));
        next.onclick = () => load(data.page + 1);
    }

    function pageMessage(data) {
        if (data.total_count === 0) return '검색 결과가 없습니다.';
        if (data.page > data.total_pages) return '페이지 범위를 벗어났습니다.';
        return '전체 ' + data.total_count + '건';
    }

    async function loadStaff(select) {
        const staff = await request('/api/users/assignees');
        for (const item of staff) {
            select.add(new Option(item.name, item.id));
        }
    }

    // 예약 관리 화면
    if ($('#reservation-list-page')) {
        const calendarForm = $('#calendar-form');
        const message = $('#calendar-message');
        const search = $('#reservation-search');
        const historyMessage = $('#reservation-history-message');
        const staffSelect = $('#calendar-staff');
        const dateInput = calendarForm.elements.date;
        let keyword = '';
        let calendarSequence = 0;

        dateInput.value = shopDateTime().slice(0, 10);

        const colors = {
            '예약': '#1d4ed8',
            '완료': '#166534',
            '취소': '#475569',
            '노쇼': '#991b1b',
            '환불': '#92400e'
        };

        // 캘린더에 표시되는 기간 및 담당자 기준으로 실제 예약 조회
        async function loadEvents(info) {
            const sequence = ++calendarSequence;

            // 서버는 매장 현지 시각을 시간대 없는 문자열로 처리
            const query = new URLSearchParams({
                start: info.startStr.slice(0, 19),
                end: info.endStr.slice(0, 19)
            });

            if (staffSelect.value) query.set('staff_id', staffSelect.value);

            $('#calendar-list').replaceChildren();
            message.textContent = '일정 조회 중입니다.';

            try {
                const items = await request(endpoint + '/calendar?' + query);

                // 이전 기간의 늦은 응답으로 현재 표와 메시지가 바뀌는 현상 방지
                if (sequence !== calendarSequence) return [];

                renderRows($('#calendar-list'), items);
                message.textContent = items.length
                    ? '조회 범위 내 예약 ' + items.length + '건'
                    : '해당 기간에 예약이 없습니다.';

                return items.map(item => {
                    const state = status(item);

                    return {
                        id: String(item.id),
                        title: '[' + state + '] ' + item.customer_name
                            + ' / ' + item.staff_name
                            + ' / ' + item.service_names.join(', '),
                        start: item.start_at,
                        end: item.end_at,
                        allDay: false,
                        url: '/reservations/' + item.id,
                        backgroundColor: colors[state],
                        borderColor: colors[state],
                        textColor: '#ffffff'
                    };
                });
            } catch (error) {
                if (sequence === calendarSequence) {
                    message.textContent = error.message;
                }

                // 조회 실패 시 이전 일정을 현재 조회 결과로 표시하지 않음
                return [];
            }
        }

        if (window.FullCalendar) {
            const calendar = new FullCalendar.Calendar($('#reservation-calendar'), {
                initialView: 'dayGridMonth',
                initialDate: dateInput.value,
                locale: 'ko',
                firstDay: 1,

                // DB의 매장 현지 시각을 UTC 달력 값으로 표현하여 시각 이동 방지
                // 실제 UTC 시각으로 변환하지 않고 날짜와 시각 숫자만 사용
                timeZone: 'UTC',
                now: () => shopDateTime() + ':00Z',

                headerToolbar: {
                    left: 'prev,next today',
                    center: 'title',
                    right: 'dayGridMonth,timeGridWeek,timeGridDay'
                },

                buttonText: {
                    today: '오늘',
                    month: '월',
                    week: '주',
                    day: '일'
                },

                eventTimeFormat: {
                    hour: '2-digit', minute: '2-digit', hour12: false
                },

                // 일정 변경은 기존 예약 상세 화면에서만 처리
                editable: false,
                selectable: false,
                nowIndicator: true,
                dayMaxEvents: true,
                allDaySlot: false,
                eventDisplay: 'block',
                lazyFetching: false,
                events: loadEvents,

                // 달력 이동 시 날짜 입력값 동기화
                datesSet() {
                    dateInput.value = calendar.getDate().toISOString().slice(0, 10);
                }
            });

            calendar.render();

            calendarForm.addEventListener('submit', event => {
                event.preventDefault();

                if (!dateInput.value) return;

                if (dateInput.value === calendar.getDate().toISOString().slice(0, 10)) {
                    calendar.refetchEvents();
                } else {
                    calendar.gotoDate(dateInput.value);
                }
            });

            staffSelect.addEventListener('change', () => {
                calendar.refetchEvents();
            });

            loadStaff(staffSelect).catch(error => {
                $('#calendar-staff-message').textContent = error.message;
            });
        } else {
            message.textContent = '캘린더 파일을 불러오지 못했습니다.';
            dateInput.disabled = true;
            staffSelect.disabled = true;
            calendarForm.querySelector('[type="submit"]').disabled = true;
        }

        async function loadHistory(page) {
            const query = new URLSearchParams({ q: keyword, page: String(page) });
            const data = await request(endpoint + '?' + query);
            renderRows($('#reservation-history-list'), data.items);
            historyMessage.textContent = pageMessage(data);
            pagination('reservation-history', data, refreshHistory);
        }

        function refreshHistory(page) {
            loadHistory(page).catch(error => historyMessage.textContent = error.message);
        }

        search.addEventListener('submit', event => {
            event.preventDefault();
            keyword = search.elements.q.value.trim();
            refreshHistory(1);
        });

        refreshHistory(1);
    }

    // 예약 등록 및 상세 화면 공통 예정 시술 편집
    const form = $('#reservation-form');
    if (form) {
        const fields = form.elements;
        const fieldset = $('#reservation-fields');
        const serviceSelect = $('#service-select');
        const message = $('#reservation-message');
        const detailPage = $('#reservation-detail-page');
        let services = [];
        let items = [];
        let customerId = null;
        let current = null;
        let ready = false;
        let busy = false;

        // 기존 항목은 스냅샷 유지, 신규 항목만 최신 시술 정보 사용
        function renderItems() {
            const tbody = $('#planned-edit-list');
            tbody.replaceChildren();

            for (const [index, item] of items.entries()) {
                const row = tbody.insertRow();
                for (const value of [item.service_name, money(item.price),
                item.duration_minutes + '분']) {
                    row.insertCell().textContent = value;
                }

                const button = document.createElement('button');
                button.type = 'button';
                button.textContent = '제거';
                button.setAttribute('aria-label', item.service_name + ' 제거');
                button.addEventListener('click', () => {
                    items.splice(index, 1);
                    renderItems();
                });
                row.insertCell().append(button);
            }

            // 시간대 없는 입력값을 UTC 달력 값으로 계산 (매장 시각 그대로 표시)
            const minutes = items.reduce((sum, item) => sum + item.duration_minutes, 0);
            const start = fields.start_at.value;
            const end = new Date(start + 'Z');
            end.setUTCMinutes(end.getUTCMinutes() + minutes);
            $('#expected-end').textContent = start && minutes > 0
                && Number.isFinite(end.getTime())
                ? end.toISOString().slice(0, 16).replace('T', ' ') : '-';
        }

        fields.start_at.addEventListener('input', renderItems);

        $('#add-service').addEventListener('click', () => {
            const item = services.find(value => String(value.id) === serviceSelect.value);
            if (!item) {
                message.textContent = '시술 항목을 선택해 주세요.';
                return;
            }

            items.push({
                id: null, service_id: item.id, service_name: item.name,
                price: item.price, duration_minutes: item.duration_minutes
            });
            message.textContent = '';
            renderItems();
        });

        async function loadOptions() {
            await loadStaff($('#staff-id'));
            services = await request('/api/services');

            for (const item of services) {
                serviceSelect.add(new Option(item.name + ' / ' + money(item.price)
                    + ' / ' + item.duration_minutes + '분', item.id));
            }
            ready = true;
        }

        // 신규 예약: 고객 검색, 신규 고객 등록 및 선택
        if (!detailPage) {
            const search = $('#customer-search-form');
            const searchMessage = $('#customer-search-message');
            const createForm = $('#customer-create-form');
            const createMessage = $('#customer-create-message');
            let keyword = '';

            fields.start_at.value = shopDateTime();

            async function chooseCustomer(id) {
                const customer = await request('/api/customers/' + id);
                customerId = customer.id;
                $('#selected-customer').textContent = customerText(customer);
                fieldset.disabled = !ready || busy;
            }

            async function searchCustomers(page) {
                const query = new URLSearchParams({ q: keyword, page: String(page) });
                const data = await request('/api/customers?' + query);
                const list = $('#customer-results');
                list.replaceChildren();

                for (const customer of data.items) {
                    const li = document.createElement('li');
                    const button = document.createElement('button');
                    button.type = 'button';
                    button.textContent = customer.name + ' / ' + customer.phone;
                    button.addEventListener('click', () => {
                        chooseCustomer(customer.id).catch(error => {
                            searchMessage.textContent = error.message;
                        });
                    });
                    li.append(button);
                    list.append(li);
                }

                searchMessage.textContent = pageMessage(data);
                pagination('customer-search', data, refreshCustomers);
            }

            function refreshCustomers(page) {
                searchCustomers(page).catch(error => searchMessage.textContent = error.message);
            }

            search.addEventListener('submit', event => {
                event.preventDefault();
                keyword = search.elements.q.value.trim();
                refreshCustomers(1);
            });

            createForm.addEventListener('submit', async event => {
                event.preventDefault();
                const button = createForm.querySelector('[type="submit"]');
                const values = createForm.elements;
                button.disabled = true;
                createMessage.textContent = '';

                try {
                    // 기존 고객 등록 API로 등록 후 반환된 고객 ID 선택
                    const customer = await send('/api/customers', 'POST', {
                        name: values.name.value.trim(),
                        phone: values.phone.value.trim(),
                        notes: values.notes.value.trim() || null
                    });
                    customerId = customer.id;
                    $('#selected-customer').textContent = customerText(customer);
                    fieldset.disabled = !ready || busy;
                    createForm.reset();
                    $('#new-customer').open = false;
                } catch (error) {
                    createMessage.textContent = error.message;
                } finally {
                    button.disabled = false;
                }
            });

            // 예약 등록
            form.addEventListener('submit', async event => {
                event.preventDefault();
                if (busy || !customerId || !ready) return;
                if (!items.length) {
                    message.textContent = '예정 시술을 선택해 주세요.';
                    return;
                }

                const body = {
                    customer_id: customerId,
                    staff_id: Number(fields.staff_id.value),
                    visit_type: fields.visit_type.value,
                    start_at: fields.start_at.value,
                    service_ids: items.map(item => item.service_id)
                };

                busy = true;
                fieldset.disabled = true;
                message.textContent = '';

                try {
                    const result = await send(endpoint, 'POST', body);
                    location.href = '/reservations/' + result.id;
                } catch (error) {
                    message.textContent = error.message;
                } finally {
                    busy = false;
                    fieldset.disabled = !customerId || !ready;
                }
            });

            loadOptions().then(() => {
                fieldset.disabled = !customerId;
            }).catch(error => message.textContent = error.message);
        }

        // 예약 상세: 조회, 일정 변경, 취소 및 노쇼
        if (detailPage) {
            const url = endpoint + '/' + detailPage.dataset.reservationId;
            const actions = $('#reservation-actions');
            const actionButtons = actions.querySelectorAll('button');

            function renderDetail(item) {
                current = item;
                $('#reservation-customer').textContent = customerText(item.customer);
                const link = $('#reservation-customer-link');
                link.href = '/customers/' + item.customer_id;
                link.hidden = false;

                const summary = $('#reservation-summary');
                summary.replaceChildren();

                for (const [label, value] of [
                    ['예약 상태', status(item)],
                    ['결제 상태', labels[item.payment_status]],
                    ['방문 유형', item.visit_type === 'ADVANCE' ? '사전 예약' : '현장 방문'],
                    ['담당자', item.staff_name],
                    ['시작 시각', time(item.start_at)],
                    ['종료 시각', time(item.end_at)],
                    ['실제 방문일', time(item.completed_at)]
                ]) {
                    const dt = document.createElement('dt');
                    const dd = document.createElement('dd');
                    dt.textContent = label;
                    dd.textContent = value;
                    summary.append(dt, dd);
                }

                const tbody = $('#planned-list');
                tbody.replaceChildren();

                for (const planned of item.planned_items) {
                    const row = tbody.insertRow();
                    for (const value of [planned.service_name, money(planned.price),
                    planned.duration_minutes + '분']) {
                        row.insertCell().textContent = value;
                    }
                }

                actions.hidden = item.status !== 'BOOKED';
                form.hidden = true;
                fieldset.disabled = true;
                $('#reservation-info').hidden = false;
            }

            // 예약 변경 중 실제 시술 및 결제 입력 제한
            function setBusy(value) {
                busy = value;
                for (const button of actionButtons) button.disabled = value;
                fieldset.disabled = value || !ready || form.hidden;
                setActualState();
                renderPaymentTotal();
            }

            // 조회 시 기존 예정 시술 ID, 가격, 소요 시간 그대로 유지
            $('#edit-reservation').addEventListener('click', () => {
                if (!current || !ready || busy || current.status !== 'BOOKED') return;
                items = current.planned_items.map(item => ({ ...item }));
                fields.staff_id.value = String(current.staff_id);
                fields.visit_type.value = current.visit_type;
                fields.start_at.value = current.start_at;
                form.hidden = false;
                fieldset.disabled = false;
                renderItems();
                fields.start_at.focus();
            });

            $('#close-edit').addEventListener('click', () => {
                form.hidden = true;
                fieldset.disabled = true;
                $('#edit-reservation').focus();
            });

            // 변경 요청 시 유지 항목 ID와 신규 항목의 service_id 전달
            form.addEventListener('submit', async event => {
                event.preventDefault();
                if (busy || actualBusy || paymentBusy || !current) return;
                if (!items.length) {
                    message.textContent = '예정 시술을 선택해 주세요.';
                    return;
                }

                const body = {
                    staff_id: Number(fields.staff_id.value),
                    visit_type: fields.visit_type.value,
                    start_at: fields.start_at.value,
                    planned_items: items.map(item => ({
                        id: item.id, service_id: item.service_id
                    }))
                };

                setBusy(true);
                message.textContent = '';

                try {
                    renderDetail(await send(url, 'PUT', body));
                    renderPayment(false);
                    message.textContent = '변경되었습니다.';
                } catch (error) {
                    message.textContent = error.message;
                } finally {
                    setBusy(false);
                }
            });

            async function changeStatus(value) {
                if (busy || actualBusy || paymentBusy || !current) return;
                if (!confirm(value === 'CANCELLED' ? '예약을 취소하시겠습니까?'
                    : '노쇼로 처리하시겠습니까?')) return;

                setBusy(true);
                message.textContent = '';

                try {
                    await send(url + '/status', 'PATCH', { status: value });

                    // 상태 변경 성공 후 최신 화면 재조회
                    location.reload();
                } catch (error) {
                    message.textContent = error.message;
                    setBusy(false);
                }
            }

            $('#cancel-reservation').addEventListener('click', () => changeStatus('CANCELLED'));
            $('#no-show-reservation').addEventListener('click', () => changeStatus('NO_SHOW'));

            const actualForm = $('#actual-form');
            const actualFields = $('#actual-fields');
            const actualMessage = $('#actual-message');
            const notesForm = $('#notes-form');
            const notesMessage = $('#notes-message');
            const photoForm = $('#photo-form');
            const photoMessage = $('#photo-message');

            let actualItems = [];
            let actualEditable = false;
            let actualReady = false;
            let actualBusy = false;
            let photoBusy = false;

            // 최초 결제 전 또는 결제 취소 후 실제 시술 수정 허용
            function canEditActual(item) {
                return (item.status === 'BOOKED' && item.payment_status === 'UNPAID')
                    || (item.status === 'COMPLETED' && item.payment_status === 'REFUNDED');
            }

            // 원 단위 금액과 브라우저 안전 정수 범위 검증
            function subtotalActual() {
                let total = 0;

                for (const item of actualItems) {
                    if (!Number.isSafeInteger(item.price) || item.price < 0) return null;

                    total += item.price;
                    if (!Number.isSafeInteger(total)) return null;
                }

                return total;
            }

            function renderActualTotal() {
                const total = subtotalActual();
                $('#actual-subtotal').textContent = total === null
                    ? '금액을 확인해 주세요.' : money(total);
                renderPaymentTotal();
            }

            function setActualState() {
                actualFields.disabled = !actualEditable || !actualReady
                    || actualBusy || paymentBusy || busy;
            }

            // 실제 시술 항목별 확정 가격 및 제거 버튼 생성
            function renderActualRows() {
                const tbody = $('#actual-list');
                tbody.replaceChildren();

                for (const [index, item] of actualItems.entries()) {
                    const row = tbody.insertRow();
                    row.insertCell().textContent = item.service_name;

                    const input = document.createElement('input');
                    input.type = 'number';
                    input.min = '0';
                    input.step = '1';
                    input.required = true;
                    input.value = item.price ?? '';
                    input.setAttribute('aria-label', item.service_name + ' 금액');

                    input.addEventListener('input', () => {
                        item.price = input.value === '' ? null : Number(input.value);
                        renderActualTotal();
                    });

                    row.insertCell().append(input);

                    const remove = document.createElement('button');
                    remove.type = 'button';
                    remove.textContent = '제거';
                    remove.setAttribute('aria-label', item.service_name + ' 제거');
                    remove.addEventListener('click', () => {
                        actualItems.splice(index, 1);
                        renderActualRows();
                    });
                    row.insertCell().append(remove);
                }

                renderActualTotal();
                setActualState();
            }

            // 예정 시술 가격을 실제 시술의 기본값으로 가져오기
            $('#copy-planned').addEventListener('click', () => {
                if (!actualEditable || actualBusy || paymentBusy || busy) return;
                if (actualItems.length && !confirm('현재 실제 시술 입력을 예정 시술로 바꾸시겠습니까?')) {
                    return;
                }

                actualItems = current.planned_items.map(item => ({
                    id: null,
                    service_id: item.service_id,
                    service_name: item.service_name,
                    price: item.price
                }));

                renderActualRows();
            });

            // 환경 설정의 시술 항목 선택 및 기본 가격 입력
            $('#add-actual').addEventListener('click', () => {
                const service = services.find(item =>
                    String(item.id) === $('#actual-service').value);

                if (!service) {
                    actualMessage.textContent = '시술 항목을 선택해 주세요.';
                    return;
                }

                actualItems.push({
                    id: null,
                    service_id: service.id,
                    service_name: service.name,
                    price: service.price
                });

                actualMessage.textContent = '';
                renderActualRows();
            });

            // 저장 응답의 실제 시술 ID, 가격 및 합계 반영
            actualForm.addEventListener('submit', async event => {
                event.preventDefault();

                if (!actualEditable || actualBusy || paymentBusy || busy) return;

                if (!actualItems.length || subtotalActual() === null) {
                    actualMessage.textContent = '실제 시술과 금액을 확인해 주세요.';
                    return;
                }

                const body = {
                    items: actualItems.map(item => ({
                        id: item.id,
                        service_id: item.service_id,
                        price: item.price
                    }))
                };

                actualBusy = true;
                renderPaymentTotal();
                setActualState();
                actualMessage.textContent = '';

                try {
                    const saved = await send(url + '/actual-items', 'PUT', body);
                    current = saved;
                    actualItems = saved.actual_items.map(item => ({ ...item }));
                    actualEditable = canEditActual(saved);
                    renderActualRows();
                    pendingPayment = null;
                    renderPayment(true);
                    actualMessage.textContent = '실제 시술이 저장되었습니다.';
                } catch (error) {
                    actualMessage.textContent = error.message;
                } finally {
                    actualBusy = false;
                    setActualState();
                    renderPaymentTotal();
                }
            });

            // 메모 변경은 실제 시술 입력값에 영향 없이 저장
            notesForm.addEventListener('submit', async event => {
                event.preventDefault();
                const button = notesForm.querySelector('[type="submit"]');
                button.disabled = true;
                notesMessage.textContent = '';

                try {
                    const saved = await send(url + '/notes', 'PATCH', {
                        notes: notesForm.elements.notes.value.trim() || null
                    });
                    notesForm.elements.notes.value = saved.notes ?? '';
                    notesMessage.textContent = '메모가 저장되었습니다.';
                } catch (error) {
                    notesMessage.textContent = error.message;
                } finally {
                    button.disabled = false;
                }
            });

            // Multipart 업로드 및 삭제 응답 204 처리
            async function photoRequest(path, method, body) {
                const response = await fetch(path, {
                    method,
                    headers: { [header]: token },
                    body
                });

                if (response.status === 401) {
                    location.href = '/login';
                    throw new Error('로그인이 필요합니다.');
                }

                if (!response.ok) {
                    const error = await response.json().catch(() => ({}));
                    throw new Error(error.message || '사진 처리에 실패했습니다.');
                }
                return response.status === 204 ? null : response.json();
            }

            // 서버의 인증 조회 경로를 이미지에 사용
            function renderPhotos(photos) {
                const list = $('#photo-list');
                list.replaceChildren();
                $('#photo-count').textContent = photos.length;

                for (const [index, photo] of photos.entries()) {
                    const li = document.createElement('li');
                    const link = document.createElement('a');
                    link.href = photo.url;
                    link.target = '_blank';
                    link.rel = 'noopener';

                    const image = document.createElement('img');
                    image.src = photo.url;
                    image.alt = '시술 사진 ' + (index + 1);
                    image.width = 160;
                    image.loading = 'lazy';

                    image.addEventListener('error', () => {
                        photoMessage.textContent = '일부 사진을 조회할 수 없습니다.';
                    });
                    link.append(image);
                    li.append(link);

                    const button = document.createElement('button');
                    button.type = 'button';
                    button.textContent = '삭제';
                    button.setAttribute('aria-label', image.alt + ' 삭제');
                    button.addEventListener('click', () => deletePhoto(photo));
                    li.append(button);
                    list.append(li);
                }
            }

            async function refreshPhotos() {
                const latest = await request(url);
                renderPhotos(latest.photos);
            }

            function setPhotoBusy(value) {
                photoBusy = value;
                photoForm.querySelector('[type="submit"]').disabled = value;
                for (const button of $('#photo-list').querySelectorAll('button')) {
                    button.disabled = value;
                }
            }

            // 파일 하나씩 업로드, Multipart 경계는 브라우저에서 설정
            photoForm.addEventListener('submit', async event => {
                event.preventDefault();
                if (photoBusy) return;

                const file = photoForm.elements.file.files[0];
                if (!file) return;

                if (file.size > 5 * 1024 * 1024) {
                    photoMessage.textContent = '사진은 파일당 5MB 이하여야 합니다.';
                    return;
                }

                const body = new FormData();
                body.append('file', file);

                setPhotoBusy(true);
                photoMessage.textContent = '';

                try {
                    await photoRequest(url + '/photos', 'POST', body);
                    photoForm.reset();
                    await refreshPhotos();
                    photoMessage.textContent = '사진이 등록되었습니다.';
                } catch (error) {
                    photoMessage.textContent = error.message;
                } finally {
                    setPhotoBusy(false);
                }
            });

            // 삭제 실패 시에도 재조회하여 삭제 요청된 사진 숨김
            async function deletePhoto(photo) {
                if (photoBusy || !confirm('사진을 삭제하시겠습니까?')) return;

                setPhotoBusy(true);
                photoMessage.textContent = '';

                try {
                    await photoRequest(photo.url, 'DELETE');
                    await refreshPhotos();
                    photoMessage.textContent = '사진이 삭제되었습니다.';
                } catch (error) {
                    try {
                        await refreshPhotos();
                    } catch {
                        // 최초 삭제 오류 메시지 유지
                    }
                    photoMessage.textContent = error.message
                        + ' 삭제 요청이 기록된 경우 서버가 재처리합니다.';
                } finally {
                    setPhotoBusy(false);
                }
            }

            // 최초 상세 응답을 실제 시술, 메모, 사진 영역에 표시
            function initializeTreatment(item) {
                actualItems = item.actual_items.map(value => ({ ...value }));
                actualEditable = canEditActual(item);
                renderActualRows();

                notesForm.elements.notes.value = item.notes ?? '';
                renderPhotos(item.photos);

                $('#treatment-section').hidden = false;
                $('#notes-section').hidden = false;
                $('#photos-section').hidden = false;

                if (!actualEditable) {
                    actualMessage.textContent = '현재 상태에서는 실제 시술을 수정할 수 없습니다.';
                }
            }

            // 최초 결제 및 재결제
            const paymentForm = $('#payment-form');
            const paymentFields = $('#payment-fields');
            const paymentMessage = $('#payment-message');
            const paymentCodes = ['CASH', 'CARD', 'TRANSFER', 'MEMBERSHIP'];

            let paymentBusy = false;
            let paymentNeedsReload = false;
            let pendingPayment = null;

            // 최초 결제 또는 최신 결제가 취소된 예약의 재결제만 허용
            function canRegisterPayment() {
                if (!current || !current.actual_items.length) return false;

                return (current.status === 'BOOKED'
                    && current.payment_status === 'UNPAID'
                    && !current.latest_payment)
                    || (current.status === 'COMPLETED'
                        && current.payment_status === 'REFUNDED'
                        && current.latest_payment?.status === 'REFUNDED');
            }

            // 화면에서 수정한 실제 시술이 서버에 저장되었는지 비교
            function actualSaved() {
                const stored = current.actual_items;

                return actualItems.length === stored.length
                    && actualItems.every((item, index) => {
                        const saved = stored[index];
                        return item.id === saved.id
                            && item.service_id === saved.service_id
                            && item.price === saved.price;
                    });
            }

            // 할인액 및 기존 회원권 차감액을 반영한 신규 결제액 검증
            function readPayment() {
                const values = paymentForm.elements;
                const discount = values.discount_amount.value === ''
                    ? NaN : Number(values.discount_amount.value);

                const methods = paymentCodes.map(method => ({
                    method,
                    amount: values[method].value === '' ? NaN : Number(values[method].value)
                }));

                const subtotal = current.subtotal_amount;
                const retained = current.retained_membership_amount;
                const total = subtotal - discount;
                const newAmount = total - retained;
                const methodTotal = methods.reduce((sum, item) => sum + item.amount, 0);

                let error = '';

                if (!Number.isSafeInteger(subtotal) || subtotal < 0
                    || !Number.isSafeInteger(retained) || retained < 0
                    || !Number.isSafeInteger(discount) || discount < 0 || discount > subtotal) {
                    error = '시술 합계와 할인액을 확인해 주세요.';
                } else if (newAmount < 0) {
                    error = '최종 결제액은 기존 회원권 차감 유지액보다 작을 수 없습니다.';
                } else if (!methods.every(item => Number.isSafeInteger(item.amount)
                    && item.amount >= 0) || !Number.isSafeInteger(methodTotal)) {
                    error = '결제 수단별 금액은 0원 이상의 정수로 입력해 주세요.';
                } else if (methodTotal !== newAmount) {
                    error = '수단별 금액 합계가 이번에 결제할 금액과 일치해야 합니다.';
                } else if (methods.find(item => item.method === 'MEMBERSHIP').amount
                    > current.customer.available_balance) {
                    error = '조회한 회원권 잔액을 초과했습니다. 최신 잔액을 확인해 주세요.';
                }

                return { discount, methods, total, newAmount, methodTotal, error };
            }

            // 기존 회원권 차감액을 제외한 신규 결제액 및 버튼 상태 갱신
            function renderPaymentTotal() {
                if (!current) return;

                const data = readPayment();
                const allowed = canRegisterPayment();
                const saved = actualSaved();

                $('#payment-subtotal').textContent = money(current.subtotal_amount);
                $('#payment-balance').textContent = money(current.customer.available_balance);
                $('#payment-retained').textContent = money(current.retained_membership_amount);

                $('#payment-total').textContent = Number.isSafeInteger(data.total)
                    && data.total >= 0 ? money(data.total) : '-';

                $('#payment-new-amount').textContent = Number.isSafeInteger(data.newAmount)
                    && data.newAmount >= 0 ? money(data.newAmount) : '-';

                $('#payment-method-total').textContent = Number.isSafeInteger(data.methodTotal)
                    ? money(data.methodTotal) : '-';

                let validationMessage = '';
                if (allowed && !paymentNeedsReload) {
                    validationMessage = saved ? data.error : '변경한 실제 시술을 먼저 저장해 주세요.';
                }
                $('#payment-validation').textContent = validationMessage;

                paymentFields.disabled = !allowed || actualBusy || paymentBusy
                    || busy || paymentNeedsReload;

                $('#register-payment').disabled = paymentFields.disabled
                    || !saved || Boolean(data.error);

                $('#register-payment').textContent = current.payment_status === 'REFUNDED'
                    ? '재결제 등록' : '결제 등록';
            }

            // 실제 시술 저장 여부와 결제 상태에 따른 입력 영역 갱신
            function renderPayment(reset = false) {
                if (reset) paymentForm.reset();

                $('#payment-entry').hidden = false;

                if (paymentNeedsReload) {
                    renderPaymentTotal();
                    return;
                }

                if (canRegisterPayment()) {
                    paymentMessage.textContent = '';
                } else {
                    const editable = current.status === 'BOOKED'
                        || (current.status === 'COMPLETED'
                            && current.payment_status === 'REFUNDED');

                    paymentMessage.textContent = editable && !current.actual_items.length
                        ? '실제 시술을 먼저 저장해 주세요.'
                        : '현재 상태에서는 결제를 등록할 수 없습니다.';
                }

                renderPaymentTotal();
            }

            paymentForm.addEventListener('input', renderPaymentTotal);

            // 최신 시술, 결제 및 회원권 잔액 재조회
            $('#reload-payment').addEventListener('click', () => {
                if (confirm('저장하지 않은 입력값은 사라집니다. 최신 정보를 조회하시겠습니까?')) {
                    location.reload();
                }
            });

            // 최초 결제 또는 재결제 기록 저장
            paymentForm.addEventListener('submit', async event => {
                event.preventDefault();

                if (paymentBusy || actualBusy || busy || paymentNeedsReload
                    || !canRegisterPayment()) return;

                if (!actualSaved()) {
                    paymentMessage.textContent = '변경한 실제 시술을 먼저 저장해 주세요.';
                    return;
                }

                const data = readPayment();

                if (data.error) {
                    paymentMessage.textContent = data.error;
                    return;
                }

                const body = {
                    expected_treatment_token: current.treatment_token,
                    discount_amount: data.discount,
                    methods: data.methods.filter(item => item.amount > 0)
                };

                const repayment = current.payment_status === 'REFUNDED';

                if (!confirm('최종 결제액 ' + money(data.total)
                    + ', 이번 결제액 ' + money(data.newAmount)
                    + '의 ' + (repayment ? '재결제' : '결제')
                    + ' 기록을 저장하시겠습니까?')) return;

                // 동일한 입력의 요청에는 같은 요청 식별자 사용
                const signature = JSON.stringify(body);

                if (!pendingPayment || pendingPayment.signature !== signature) {
                    pendingPayment = { signature, key: crypto.randomUUID() };
                }

                body.request_key = pendingPayment.key;

                paymentBusy = true;
                setBusy(true);
                paymentMessage.textContent = '';

                try {
                    await send(url + '/payments', 'POST', body);

                    // 결제 성공 후 예약 상태, 결제 이력 및 고객 잔액 갱신
                    location.reload();
                } catch (error) {
                    // 처리 결과 확인 전 중복 수납 및 결제 등록 방지
                    paymentNeedsReload = error.code !== 'INVALID_INPUT';
                    paymentBusy = false;

                    paymentMessage.textContent = error.message
                        + ' 실제 수납을 다시 처리하기 전에 결제 기록을 확인해 주세요.';

                    $('#reload-payment').hidden = false;
                    setBusy(false);
                }
            });

            // 예약 상세 화면 초기화
            async function initialize() {
                const item = await request(url);
                renderDetail(item);
                initializeTreatment(item);
                renderPayment(true);

                if (item.status === 'BOOKED' || actualEditable) {
                    await loadOptions();

                    for (const service of services) {
                        $('#actual-service').add(new Option(
                            service.name + ' / ' + money(service.price), service.id));
                    }

                    actualReady = true;
                    setActualState();
                }
            }

            initialize().catch(error => message.textContent = error.message);
        }
    }
}