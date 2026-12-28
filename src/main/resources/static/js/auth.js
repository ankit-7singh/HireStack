function csrf() {
    const m = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/);
    return m ? decodeURIComponent(m[1]) : '';
}

async function ensure() {
    await fetch('/api/auth/csrf', { credentials: 'same-origin' });
}

const loginForm = document.getElementById('loginForm');

if (loginForm) {
    const passwordInput = document.getElementById('password');
    const toggle = document.getElementById('toggle');

    if (toggle && passwordInput) {
        toggle.addEventListener('click', () => {
            const showing = passwordInput.type === 'text';
            passwordInput.type = showing ? 'password' : 'text';
            const icon = toggle.querySelector('i');
            if (icon) icon.className = showing ? 'bi bi-eye' : 'bi bi-eye-slash';
        });
    }

    loginForm.addEventListener('submit', async e => {
        e.preventDefault();

        await ensure();

        const msg = document.getElementById('msg');
        const emailInput = document.getElementById('email');

        const r = await fetch('/api/auth/login', {
            method: 'POST',
            credentials: 'same-origin',
            headers: {
                'Content-Type': 'application/json',
                'X-XSRF-TOKEN': csrf()
            },
            body: JSON.stringify({
                email: emailInput.value.trim(),
                password: passwordInput.value
            })
        });

        if (r.ok) {
            location.href = '/dashboard.html';
            return;
        }

        const response = await r.json().catch(() => ({
            message: 'Unable to sign in'
        }));

        msg.textContent = response.message || 'Unable to sign in.';
    });
}

const reg = document.getElementById('registerForm');

if (reg) {
    const passwordInput = document.getElementById('password');
    const confirmInput = document.getElementById('confirm');
    const msg = document.getElementById('msg');

    reg.addEventListener('submit', async e => {
        e.preventDefault();

        if (passwordInput.value !== confirmInput.value) {
            msg.textContent = 'Passwords do not match.';
            return;
        }

        await ensure();

        const r = await fetch('/api/auth/register', {
            method: 'POST',
            credentials: 'same-origin',
            headers: {
                'Content-Type': 'application/json',
                'X-XSRF-TOKEN': csrf()
            },
            body: JSON.stringify({
                name: document.getElementById('name').value.trim(),
                email: document.getElementById('email').value.trim(),
                password: passwordInput.value,
                country: document.getElementById('country').value.trim(),
                countryCode: document.getElementById('countryCode').value,
                phoneNumber: document.getElementById('phone').value.trim()
            })
        });

        const j = await r.json().catch(() => ({}));

        if (r.ok) {
            msg.className = 'form-msg success';
            msg.textContent = 'Account created. Redirecting to sign in...';
            setTimeout(() => location.href = '/login.html', 700);
        } else {
            msg.className = 'form-msg';
            msg.textContent = j.message || 'Registration failed.';
        }
    });
}
