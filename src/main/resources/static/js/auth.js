const loginForm = document.querySelector('#login-form');
const logoutForm = document.querySelector('#logout-form');
const message = document.querySelector('#auth-message');

// 	Fetch API를 이용한 로그인 로그아웃 요청, 응답 처리 및 화면 이동
async function submitAuth(event) {
    event.preventDefault();

    const form = event.currentTarget;
    const button = form.querySelector('button[type="submit"]');
    const token = document.querySelector('meta[name="_csrf"]').content;
    const header = document.querySelector('meta[name="_csrf_header"]').content;

    button.disabled = true;
    message.textContent = '';

    try {
        const response = await fetch(form.action, {
            method: 'POST',
            headers: { [header]: token },
            body: form === loginForm
                ? new URLSearchParams(new FormData(form))
                : undefined
        });

        if (response.ok) {
            // 화면 이동 시 서버에서 갱신된 CSRF 토큰 제공
            location.href = form === loginForm ? '/dashboard' : '/login';
            return;
        }

        if (form === logoutForm
                && (response.status === 401 || response.status === 403)) {
            location.href = '/login';
            return;
        }

        const error = await response.json();
        message.textContent = response.status === 403
            ? '보안 토큰이 만료되었거나 올바르지 않습니다. 새로고침 후 다시 시도해 주세요.'
            : error.message || '요청 처리에 실패했습니다.';
    } catch {
        message.textContent = '서버 연결 상태를 확인해 주세요.';
    } finally {
        button.disabled = false;
    }
}

loginForm?.addEventListener('submit', submitAuth);
logoutForm?.addEventListener('submit', submitAuth);