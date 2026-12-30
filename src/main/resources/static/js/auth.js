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
        const submitButton = loginForm.querySelector('[type="submit"]');
        if (submitButton.disabled) return;
        submitButton.disabled = true;

        const msg = document.getElementById('msg');
        const emailInput = document.getElementById('email');
        msg.textContent = '';
        try {
            await ensure();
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

            const response = await r.json().catch(() => ({}));
            msg.textContent = r.status >= 500
                ? 'HireStack is temporarily unavailable. Please try again shortly.'
                : response.message || 'Unable to sign in.';
        } catch {
            msg.textContent = 'Could not reach HireStack. Check your connection and try again.';
        } finally {
            submitButton.disabled = false;
        }
    });
}

const reg = document.getElementById('registerForm');

if (reg) {
    const passwordInput = document.getElementById('password');
    const confirmInput = document.getElementById('confirm');
    const msg = document.getElementById('msg');
    const submitButton = document.getElementById('registerSubmit');
    const otpStep = document.getElementById('registrationOtpStep');
    const otpBoxes = [...document.querySelectorAll('.registration-otp-digit')];
    const resendButton = document.getElementById('resendRegistrationOtp');
    let otpRequested = false;
    let otpCode = '';
    let redirecting = false;
    let resendTimer = null;

    function registrationPayload() {
        return {
            name: document.getElementById('name').value.trim(),
            email: document.getElementById('email').value.trim(),
            password: passwordInput.value,
            country: document.getElementById('country').value.trim(),
            countryCode: document.getElementById('countryCode').value,
            phoneNumber: document.getElementById('phone').value.trim()
        };
    }

    function syncOtpCode() {
        otpCode = otpBoxes.map(box => box.value).join('');
    }

    function fillOtpBoxes(value) {
        const digits = String(value || '').replace(/\D/g, '').slice(0, otpBoxes.length);
        otpBoxes.forEach((box, index) => box.value = digits[index] || '');
        syncOtpCode();
        const focusIndex = Math.min(digits.length, otpBoxes.length - 1);
        otpBoxes[focusIndex].focus();
    }

    otpBoxes.forEach((box, index) => {
        box.addEventListener('input', () => {
            const digits = box.value.replace(/\D/g, '');
            if (digits.length > 1) {
                fillOtpBoxes(digits);
                return;
            }
            box.value = digits;
            syncOtpCode();
            if (digits && otpBoxes[index + 1]) otpBoxes[index + 1].focus();
        });
        box.addEventListener('keydown', event => {
            if (event.key === 'Backspace' && !box.value && otpBoxes[index - 1]) {
                otpBoxes[index - 1].focus();
            } else if (event.key === 'ArrowLeft' && otpBoxes[index - 1]) {
                otpBoxes[index - 1].focus();
            } else if (event.key === 'ArrowRight' && otpBoxes[index + 1]) {
                otpBoxes[index + 1].focus();
            }
        });
        box.addEventListener('paste', event => {
            event.preventDefault();
            fillOtpBoxes(event.clipboardData.getData('text'));
        });
    });

    function startResendCountdown() {
        let secondsRemaining = 60;
        resendButton.disabled = true;
        resendButton.textContent = `Resend code (${secondsRemaining} seconds)`;
        clearInterval(resendTimer);
        resendTimer = setInterval(() => {
            secondsRemaining -= 1;
            if (secondsRemaining <= 0) {
                clearInterval(resendTimer);
                resendButton.disabled = false;
                resendButton.textContent = 'Resend code';
            } else {
                resendButton.textContent = `Resend code (${secondsRemaining} seconds)`;
            }
        }, 1000);
    }

    async function requestRegistrationCode() {
        return fetch('/api/auth/register', {
            method: 'POST',
            credentials: 'same-origin',
            headers: {'Content-Type':'application/json', 'X-XSRF-TOKEN':csrf()},
            body: JSON.stringify(registrationPayload())
        });
    }

    resendButton.addEventListener('click', async () => {
        if (resendButton.disabled) return;
        resendButton.disabled = true;
        msg.textContent = 'Sending a new code…';
        msg.className = 'form-msg';
        try {
            submitButton.disabled = true;
            const response = await requestRegistrationCode();
            const result = await response.json().catch(() => ({}));
            if (response.ok) {
                msg.className = 'form-msg success';
                msg.textContent = 'A new verification code was sent.';
                startResendCountdown();
            } else {
                msg.textContent = result.message || (response.status >= 500
                    ? 'HireStack could not send a code right now. Please try again shortly.'
                    : 'Unable to resend the verification code.');
                resendButton.disabled = false;
            }
        } catch {
            msg.textContent = 'Could not reach HireStack. Check your connection and try again.';
            resendButton.disabled = false;
        } finally {
            if (!redirecting) submitButton.disabled = false;
        }
    });

    reg.addEventListener('submit', async e => {
        e.preventDefault();

        if (!reg.reportValidity()) return;

        if (passwordInput.value !== confirmInput.value) {
            msg.textContent = 'Passwords do not match.';
            return;
        }

        if (submitButton.disabled) return;
        submitButton.disabled = true;
        msg.textContent = '';
        try {
            const r = otpRequested
                ? await fetch('/api/auth/verify-registration', {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: {'Content-Type':'application/json'},
                    body: JSON.stringify({email: document.getElementById('email').value.trim(), otp: otpCode})
                })
                : await requestRegistrationCode();

            const j = await r.json().catch(() => ({}));
            if (r.ok) {
                if (!otpRequested) {
                    otpRequested = true;
                    otpStep.classList.remove('hidden');
                    otpBoxes.forEach(box => box.required = true);
                    reg.querySelectorAll('input:not(.registration-otp-digit), select').forEach(field => field.disabled = true);
                    submitButton.innerHTML = 'Verify email &amp; create account <i class="bi bi-arrow-right"></i>';
                    msg.className = 'form-msg success';
                    msg.textContent = j.message || 'Enter the verification code sent to your email.';
                    startResendCountdown();
                    otpBoxes[0].focus();
                } else {
                    redirecting = true;
                    msg.className = 'form-msg success';
                    msg.textContent = 'Email verified. Account created. Redirecting to sign in…';
                    setTimeout(() => location.href = '/login.html', 700);
                }
            } else {
                msg.className = 'form-msg';
                msg.textContent = j.message || (r.status >= 500
                    ? 'HireStack is temporarily unavailable. Please try again shortly.'
                    : (otpRequested ? 'Verification failed.' : 'Unable to send a verification code.'));
            }
        } catch {
            msg.className = 'form-msg';
            msg.textContent = 'Could not reach HireStack. Check your connection and try again.';
        } finally {
            if (!redirecting) submitButton.disabled = false;
        }
    });
}
