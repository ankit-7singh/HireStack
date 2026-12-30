async function ensureCsrf() {
    await fetch('/api/auth/csrf', {
        credentials: 'same-origin'
    });
}

function csrfToken() {
    const match = document.cookie.match(
        /(?:^|; )XSRF-TOKEN=([^;]+)/
    );

    return match ? decodeURIComponent(match[1]) : '';
}

async function api(url, options = {}) {
    const method = (options.method || 'GET').toUpperCase();

    if (['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
        await ensureCsrf();
    }

    const headers = new Headers(options.headers || {});

    headers.set('Accept', 'application/json');

    /*
     * Do not set Content-Type manually for FormData.
     * The browser must create:
     *
     * multipart/form-data; boundary=...
     */
    if (
        options.body &&
        !(options.body instanceof FormData) &&
        !headers.has('Content-Type')
    ) {
        headers.set('Content-Type', 'application/json');
    }

    if (['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
        const token = csrfToken();

        if (token) {
            headers.set('X-XSRF-TOKEN', token);
        }
    }

    return fetch(url, {
        ...options,
        method,
        headers,
        credentials: 'same-origin'
    });
}


async function requireUser() {
    try {
        const response = await api('/api/auth/me', { cache: 'no-store' });

        if (response.status === 401) {
            window.location.href = '/login.html';
            return null;
        }

        if (response.status === 403) {
            showToast('Your account does not have access to this page.', 'error');
            return null;
        }

        if (!response.ok) {
            showToast(`HireStack is temporarily unavailable (HTTP ${response.status}). Please try again.`, 'error');
            return null;
        }

        const user = await response.json();
        renderUserBadge(user);
        setupSidebarRoleLinks(user);
        startSessionRefresh();
        return user;
    } catch (error) {
        showToast('Could not reach HireStack. Check your connection and try again.', 'error');
        return null;
    }
}


function startSessionRefresh() {
    if (window.hireStackSessionRefresh) {
        return;
    }

    window.hireStackSessionRefresh = window.setInterval(() => {
        if (document.visibilityState !== 'visible') {
            return;
        }

        // Keep an actively used page alive without interrupting the user if
        // the network is temporarily unavailable. Normal API requests will
        // still report an expired session when the user next takes action.
        api('/api/auth/me', { cache: 'no-store' }).catch(error => {
            console.debug('Session refresh request failed:', error);
        });
    }, 10 * 60 * 1000);
}


function renderUserBadge(user) {
    const badge = document.getElementById('userBadge');

    if (!badge) {
        return;
    }

    const name = user.name || user.email || 'User';

    const roles = Array.isArray(user.roles)
        ? user.roles
        : [];

    const role = roles.length > 0
        ? roles.join(' · ')
        : 'USER';

    badge.textContent = `${name} · ${role}`;
}


function setupSidebarRoleLinks(user) {
    const roles = Array.isArray(user.roles)
        ? user.roles
        : [];

    document.querySelectorAll('[data-role-link]').forEach(link => {
        const requiredRole = link.dataset.roleLink;

        if (roles.includes(requiredRole)) {
            link.hidden = false;
            link.style.display = '';
        } else {
            link.hidden = true;
            link.style.display = 'none';
        }
    });
}


function escapeHtml(value) {
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}


async function logout() {
    try {
        await api('/api/auth/logout', {
            method: 'POST'
        });
    } catch (error) {
        console.error('Logout request failed:', error);
    } finally {
        window.location.href = '/login.html';
    }
}

document.addEventListener('DOMContentLoaded', async () => {
    if (window.location.pathname !== '/login.html') {
        return;
    }

    try {
        const response = await api('/api/auth/me', { cache: 'no-store' });

        if (!response.ok) {
            return;
        }

        if (window.location.pathname === '/login.html') {
            window.location.replace('/');
            return;
        }

        const user = await response.json();

        renderUserBadge(user);
        setupSidebarRoleLinks(user);

    } catch (error) {
        console.error('Unable to initialize navigation:', error);
    }
});
function statusClass(status) {
    const s = String(status || '').toUpperCase();
    if (['OPEN', 'ACTIVE', 'SELECTED'].includes(s)) return 'success';
    if (['REJECTED', 'CLOSED', 'DISABLED', 'DELETED', 'WITHDRAWN'].includes(s)) return 'danger';
    if (['SHORTLISTED', 'INTERVIEW', 'UNDER_REVIEW', 'ATS_SCREENING', 'DRAFT'].includes(s)) return 'info';
    return 'info';
}

function showToast(message, type = 'info') {
    let container = document.getElementById('toastContainer');
    if (!container) {
        container = document.createElement('div');
        container.id = 'toastContainer';
        container.style.cssText = 'position:fixed;right:24px;bottom:24px;z-index:9999;display:flex;flex-direction:column;gap:10px;max-width:380px;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = 'panel';
    toast.style.cssText = 'padding:14px 18px;margin:0;box-shadow:0 10px 30px rgba(0,0,0,.12);';
    toast.innerHTML = `<strong>${escapeHtml(message)}</strong>`;
    if (type === 'success') toast.style.borderLeft = '4px solid #198754';
    if (type === 'error') toast.style.borderLeft = '4px solid #dc3545';
    container.appendChild(toast);
    setTimeout(() => toast.remove(), 3500);
}

document.addEventListener('DOMContentLoaded', () => {
    const host = document.querySelector('main.main') || document.querySelector('.auth-card');
    if (!host || document.querySelector('.site-footer')) return;
    const footer = document.createElement('footer');
    footer.className = 'site-footer';
    footer.textContent = '© HireStack 2027. All rights reserved | Built by Ankit Singh';
    host.appendChild(footer);
});
