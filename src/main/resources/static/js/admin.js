//admin.js
async function requireAdmin() {
    const user = await requireUser();

    if (!user) {
        return null;
    }

    renderUserBadge(user);
    setupSidebarRoleLinks(user);

    if (!(user.roles || []).includes('ADMIN')) {
        document.body.innerHTML =
            '<div class="empty m-5">Admin access is required.</div>';
        return null;
    }

    return user;
}


function adminNav(active) {
    const links = [
        ['admin.html', 'grid', 'Dashboard', 'dashboard'],
        ['admin-users.html', 'people', 'Users', 'users'],
        ['admin-jobs.html', 'briefcase', 'Jobs', 'jobs'],
        ['admin-applications.html', 'file-earmark-text', 'Applications', 'applications'],
        ['admin-audit.html', 'journal-text', 'Audit Log', 'audit']
    ];

    return links.map(x => `
        <a class="${active === x[3] ? 'active' : ''}"
           href="/${x[0]}"
           data-role-link="ADMIN">
            <i class="bi bi-${x[1]}"></i>
            <span>${x[2]}</span>
        </a>
    `).join('');
}


function adminSidebar(active) {
    return `
    <aside class="sidebar">
        <a class="brand" href="/">
            <img src="/logo.png"
                 alt="HireStack"
                 class="brand-logo">
        </a>

        <nav>
            ${adminNav(active)}
        </nav>

        <div class="sidebar-bottom">
            <button type="button" onclick="logout()">
                <i class="bi bi-box-arrow-right"></i>
                <span>Sign out</span>
            </button>
        </div>
    </aside>
    `;
}


function parseJsonArray(value) {
    if (Array.isArray(value)) return value;
    try {
        const parsed = JSON.parse(value || '[]');
        return Array.isArray(parsed)
                ? parsed
                : [];
    } catch {
        return [];
    }
}


function ensureProfileModalStyles() {
    if (document.getElementById('hsProfileModalStyles')) return;
    const style = document.createElement('style');
    style.id = 'hsProfileModalStyles';
    style.textContent = `
        .hs-pm-header {
            display:flex; align-items:center; gap:14px;
            padding:16px 18px; border-radius:14px;
            background:linear-gradient(135deg,#0f172a 0%,#1e293b 100%);
            color:#fff; margin-bottom:16px;
        }
        .hs-pm-avatar {
            width:54px; height:54px; border-radius:14px; flex:0 0 auto;
            background:rgba(255,255,255,.14); border:1px solid rgba(255,255,255,.22);
            display:flex; align-items:center; justify-content:center;
            font-weight:700; font-size:19px; letter-spacing:.03em;
        }
        .hs-pm-kpis {
            display:grid; grid-template-columns:repeat(3,minmax(0,1fr));
            gap:10px; margin-bottom:16px;
        }
        @media (max-width:576px) { .hs-pm-kpis { grid-template-columns:1fr; } }
        .hs-pm-kpi {
            border:1px solid #e5e7eb; border-radius:12px; padding:12px 14px; background:#f8fafc;
        }
        .hs-pm-kpi-label { font-size:11px; text-transform:uppercase; letter-spacing:.05em; color:#64748b; font-weight:600; }
        .hs-pm-kpi-val { font-size:16px; font-weight:700; color:#0f172a; margin-top:2px; }
        .hs-pm-grid {
            display:grid; grid-template-columns:repeat(2,minmax(0,1fr));
            gap:10px 18px; margin-bottom:16px;
        }
        @media (max-width:576px) { .hs-pm-grid { grid-template-columns:1fr; } }
        .hs-pm-item-label { font-size:12px; color:#64748b; }
        .hs-pm-item-val { font-size:14px; font-weight:600; color:#111827; }
        .hs-pm-section { border-top:1px solid #eef2f6; padding-top:14px; margin-top:14px; }
        .hs-pm-section-title { font-size:12px; font-weight:700; text-transform:uppercase; letter-spacing:.05em; color:#475569; margin-bottom:8px; }
        .hs-pm-chip {
            display:inline-flex; align-items:center; padding:4px 10px;
            border-radius:999px; font-size:12px; font-weight:500;
            background:#eff6ff; color:#1d4ed8; border:1px solid #dbeafe; margin:0 6px 6px 0;
        }
    `;
    document.head.appendChild(style);
}


function renderModernProfileHtml(p) {
    const name = p.name || 'Candidate';
    const initials = name.split(/\s+/).slice(0, 2).map(s => s[0]?.toUpperCase() || '').join('') || 'HS';
    const skills = parseJsonArray(p.skillsJson);
    const prevOrgs = parseJsonArray(p.previousOrganisations);
    const edu = parseJsonArray(p.educationJson);
    const certs = parseJsonArray(p.certificationsJson);
    const fmtMoney = v => (v == null ? 'Not specified' : '₹' + Number(v).toLocaleString('en-IN'));

    return `
        <div class="hs-pm-header">
            <div class="hs-pm-avatar">${escapeHtml(initials)}</div>
            <div class="flex-grow-1 min-w-0">
                <div class="d-flex flex-wrap align-items-center gap-2">
                    <h4 class="mb-0 text-white fw-bold">${escapeHtml(name)}</h4>
                    ${p.status ? `<span class="badge bg-light text-dark">${escapeHtml(p.status)}</span>` : ''}
                </div>
                <div class="small text-white-50 mt-1">${escapeHtml(p.headline || 'No headline set')}</div>
                <div class="small text-white-50">${escapeHtml(p.email || '')} · ${escapeHtml((p.countryCode || '') + ' ' + (p.phoneNumber || '—'))}</div>
            </div>
        </div>

        <div class="hs-pm-kpis">
            <div class="hs-pm-kpi">
                <div class="hs-pm-kpi-label">Experience</div>
                <div class="hs-pm-kpi-val">${p.totalExperienceYears != null ? escapeHtml(p.totalExperienceYears) + ' yrs' : '—'}</div>
            </div>
            <div class="hs-pm-kpi">
                <div class="hs-pm-kpi-label">Current CTC</div>
                <div class="hs-pm-kpi-val">${fmtMoney(p.currentCtc)}</div>
            </div>
            <div class="hs-pm-kpi">
                <div class="hs-pm-kpi-label">Expected CTC</div>
                <div class="hs-pm-kpi-val">${fmtMoney(p.expectedSalary)}</div>
            </div>
        </div>

        <div class="hs-pm-grid">
            <div>
                <div class="hs-pm-item-label">Current Organisation</div>
                <div class="hs-pm-item-val">${escapeHtml(p.currentOrganisation || '—')}</div>
            </div>
            <div>
                <div class="hs-pm-item-label">Current Designation</div>
                <div class="hs-pm-item-val">${escapeHtml(p.currentDesignation || '—')}</div>
            </div>
            <div>
                <div class="hs-pm-item-label">Preferred Location</div>
                <div class="hs-pm-item-val">${escapeHtml(p.preferredLocation || '—')}</div>
            </div>
            <div>
                <div class="hs-pm-item-label">Notice Period</div>
                <div class="hs-pm-item-val">${p.noticePeriodDays != null ? escapeHtml(p.noticePeriodDays) + ' days' : '—'}</div>
            </div>
        </div>

        <div class="hs-pm-section">
            <div class="hs-pm-section-title">Skills</div>
            ${skills.length
                ? skills.map(s => `<span class="hs-pm-chip">${escapeHtml(s)}</span>`).join('')
                : '<span class="small text-muted">No skills added.</span>'}
        </div>

        <div class="hs-pm-section">
            <div class="hs-pm-section-title">Education</div>
            ${edu.length
                ? `<ul class="mb-0 ps-3 small">${edu.map(x => `<li class="mb-1">${escapeHtml(x)}</li>`).join('')}</ul>`
                : '<span class="small text-muted">No education records added.</span>'}
        </div>

        <div class="hs-pm-section">
            <div class="hs-pm-section-title">Previous Organisations</div>
            ${prevOrgs.length
                ? `<ul class="mb-0 ps-3 small">${prevOrgs.map(x => `<li class="mb-1">${escapeHtml(x)}</li>`).join('')}</ul>`
                : '<span class="small text-muted">No previous organisations listed.</span>'}
        </div>

        <div class="hs-pm-section">
            <div class="hs-pm-section-title">Certifications</div>
            ${certs.length
                ? `<ul class="mb-0 ps-3 small">${certs.map(x => `<li class="mb-1">${escapeHtml(x)}</li>`).join('')}</ul>`
                : '<span class="small text-muted">No certifications added.</span>'}
        </div>
    `;
}


function ensureAdminProfileModal() {
    ensureProfileModalStyles();
    let el = document.getElementById('candidateProfileModal');
    if (el) return el;

    el = document.createElement('div');
    el.className = 'modal fade';
    el.id = 'candidateProfileModal';
    el.tabIndex = -1;
    el.setAttribute('aria-hidden', 'true');
    el.innerHTML = `
        <div class="modal-dialog modal-lg modal-dialog-centered modal-dialog-scrollable">
            <div class="modal-content border-0 shadow-lg">
                <div class="modal-header border-0 pb-0">
                    <h5 class="modal-title fw-semibold" id="cpName">Candidate Profile</h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body pt-2" id="cpBody">Loading…</div>
            </div>
        </div>
    `;
    document.body.appendChild(el);
    return el;
}


async function openAdminProfileModal(userId) {
    if (!userId) {
        showToast('User ID is missing for this record.', 'error');
        return;
    }

    const modalEl = ensureAdminProfileModal();
    const modal = bootstrap.Modal.getOrCreateInstance(modalEl);

    document.getElementById('cpName').textContent = 'Candidate Profile';
    document.getElementById('cpBody').innerHTML = '<div class="small text-muted py-3">Loading profile…</div>';
    modal.show();

    const r = await api('/api/admin/users/' + Number(userId) + '/profile');
    if (!r.ok) {
        const errText = await r.text().catch(() => '');
        document.getElementById('cpBody').innerHTML =
            `<div class="alert alert-danger mb-0">Unable to load user profile (HTTP ${r.status}). ${escapeHtml(errText)}</div>`;
        return;
    }

    const p = await r.json();
    document.getElementById('cpName').textContent = p.name || 'Candidate Profile';
    document.getElementById('cpBody').innerHTML = renderModernProfileHtml(p);
}


/* ---------------- USERS ---------------- */

async function loadAdminUsers() {

    const el =
        document.getElementById('users');

    if (!el) return;

    const r =
        await api('/api/admin/users');

    if (!r.ok) {
        el.innerHTML =
            '<div class="empty">Unable to load users.</div>';
        return;
    }

    const users =
        await r.json();

    el.innerHTML =
        users.map(u => `
            <div class="list-row">

                <div class="list-row-main">
                    <strong>
                        ${escapeHtml(u.name)}
                    </strong>

                    <small>
                        ${escapeHtml(u.email)}
                        ·
                        ${escapeHtml(u.phone || '')}
                    </small>
                </div>

                <div class="action-row">

                    <span class="badge-status info">
                        ${escapeHtml(u.roles)}
                    </span>

                    <span class="badge-status ${statusClass(u.status)}">
                        ${escapeHtml(u.status)}
                    </span>

                    <button
                        type="button"
                        class="btn btn-sm btn-outline-secondary"
                        onclick="openAdminProfileModal(${Number(u.id)})">
                        <i class="bi bi-person-lines-fill"></i>
                        View profile
                    </button>

                    ${
                        u.status !== 'DELETED'
                        ? `
                        <button
                            class="btn btn-sm btn-outline-primary"
                            onclick="changeAdminRole(${Number(u.id)})">
                            Role
                        </button>

                        ${
                            u.status === 'ACTIVE'
                            ? `
                            <button
                                class="btn btn-sm btn-outline-secondary"
                                onclick="changeAdminStatus(${Number(u.id)}, 'DISABLED')">
                                Disable
                            </button>
                            `
                            : `
                            <button
                                class="btn btn-sm btn-outline-secondary"
                                onclick="changeAdminStatus(${Number(u.id)}, 'ACTIVE')">
                                Enable
                            </button>
                            `
                        }

                        <button
                            class="btn btn-sm btn-outline-danger"
                            onclick="deleteAdminUser(${Number(u.id)}, '${escapeHtml(u.name)}')">
                            Delete
                        </button>
                        `
                        : ''
                    }

                </div>
            </div>
        `).join('')
        ||
        '<div class="empty">No users found.</div>';
}


async function changeAdminStatus(
    id,
    value) {

    const r =
        await api(
            '/api/admin/users/'
            + id
            + '/status?value='
            + encodeURIComponent(value),
            {
                method: 'POST'
            }
        );

    if (r.ok) {

        showToast(
            'Account status updated.',
            'success'
        );

        await loadAdminUsers();
        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    showToast(
        j.message ||
        'Unable to update status.',
        'error'
    );
}


async function changeAdminRole(id) {

    const value =
        prompt(
            'Enter role: EMPLOYEE, RECRUITER or ADMIN'
        );

    if (!value) return;

    const role =
        value.trim().toUpperCase();

    if (![
        'EMPLOYEE',
        'RECRUITER',
        'ADMIN'
    ].includes(role)) {

        showToast(
            'Invalid role.',
            'error'
        );

        return;
    }

    const r =
        await api(
            '/api/admin/users/'
            + id
            + '/role?value='
            + encodeURIComponent(role),
            {
                method: 'POST'
            }
        );

    if (r.ok) {

        showToast(
            'Role updated.',
            'success'
        );

        await loadAdminUsers();
        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    showToast(
        j.message ||
        'Unable to update role.',
        'error'
    );
}


async function deleteAdminUser(
    id,
    name) {

    if (!confirm(
        'Delete the account "' +
        name +
        '"?\n\nThe account will be deactivated and its recruitment history will be preserved.'
    )) {
        return;
    }

    const r =
        await api(
            '/api/admin/users/' + id,
            {
                method: 'DELETE'
            }
        );

    if (r.ok) {

        showToast(
            'Account deleted.',
            'success'
        );

        await loadAdminUsers();
        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    showToast(
        j.message ||
        'Unable to delete account.',
        'error'
    );
}


async function createAdminUser(
    event) {

    event.preventDefault();

    const form =
        event.target;

    const r =
        await api(
            '/api/admin/users',
            {
                method: 'POST',
                headers: {
                    'Content-Type':
                        'application/json'
                },
                body: JSON.stringify({
                    name:
                        document.getElementById(
                            'adminName'
                        ).value.trim(),

                    email:
                        document.getElementById(
                            'adminEmail'
                        ).value.trim(),

                    password:
                        document.getElementById(
                            'adminPassword'
                        ).value,

                    countryCode:
                        document.getElementById(
                            'adminCountryCode'
                        ).value,

                    phoneNumber:
                        document.getElementById(
                            'adminPhone'
                        ).value.trim(),

                    role:
                        document.getElementById(
                            'adminRole'
                        ).value
                })
            }
        );

    const msg =
        document.getElementById(
            'adminMsg'
        );

    if (r.ok) {

        msg.textContent =
            'Account created successfully.';

        msg.style.color =
            'var(--success)';

        form.reset();

        await loadAdminUsers();

        if (typeof loadAdminAudit === 'function') {
            await loadAdminAudit();
        }

        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    msg.textContent =
        j.message ||
        'Unable to create account.';

    msg.style.color =
        'var(--danger)';
}


/* ---------------- JOBS ---------------- */

async function loadAdminJobs() {

    const el =
        document.getElementById(
            'adminJobs'
        );

    if (!el) return;

    const r =
        await api('/api/admin/jobs');

    if (!r.ok) {

        el.innerHTML =
            '<div class="empty">Unable to load jobs.</div>';

        return;
    }

    const items =
        await r.json();

    el.innerHTML =
        items.map(j => `
            <div class="list-row">

                <div class="list-row-main">

                    <strong>
                        ${escapeHtml(j.title)}
                    </strong>

                    <small>
                        ${escapeHtml(
                            j.department || 'General'
                        )}
                        ·
                        ${escapeHtml(
                            j.location || ''
                        )}
                        · Recruiter #${escapeHtml(
                            j.recruiterId
                        )}
                    </small>

                </div>

                <div class="action-row">

                    <span class="badge-status ${statusClass(j.status)}">
                        ${escapeHtml(j.status)}
                    </span>

                    ${
                        j.status === 'OPEN'
                        ? `
                        <button
                            class="btn btn-sm btn-outline-secondary"
                            onclick="adminCloseJob(${Number(j.id)})">
                            Close
                        </button>
                        `
                        : ''
                    }

                </div>

            </div>
        `).join('')
        ||
        '<div class="empty">No jobs found.</div>';
}


async function adminCloseJob(id) {

    if (!confirm(
        'Close this job?'
    )) {
        return;
    }

    const r =
        await api(
            '/api/admin/jobs/'
            + id
            + '/close',
            {
                method: 'POST'
            }
        );

    if (r.ok) {

        showToast(
            'Job closed.',
            'success'
        );

        await loadAdminJobs();

        if (typeof loadAdminAudit === 'function') {
            await loadAdminAudit();
        }

        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    showToast(
        j.message ||
        'Unable to close job.',
        'error'
    );
}


/* ---------------- APPLICATIONS ---------------- */

async function loadAdminApplications() {
    const el = document.getElementById('adminApplications');
    if (!el) return;

    const r = await api('/api/admin/applications');
    if (!r.ok) {
        el.innerHTML = '<div class="empty">Unable to load applications.</div>';
        return;
    }

    const items = await r.json();

    el.innerHTML = items.map(a => {
        const matched = parseJsonArray(a.atsMatchedSkills);
        const missing = parseJsonArray(a.atsMissingSkills);
        const rejections = a.rejectionCount || 0;
        const rejectedDate = a.rejectedAt
            ? new Date(a.rejectedAt).toLocaleDateString()
            : '—';
        const candidateUserId =
            a.employeeId ?? a.userId ?? a.candidateId ?? a.applicantId ?? null;

        let cooldownBadge = '<span class="badge-status success">Eligible</span>';
        if (a.inCooldown && (a.nextEligibleAt || a.cooldownUntil)) {
            const rawUntil = a.nextEligibleAt || a.cooldownUntil;
            const untilDate = new Date(rawUntil);
            const daysLeft = Math.max(1, Math.ceil((untilDate - new Date()) / 86400000));
            const untilText = Number.isNaN(untilDate.getTime()) ? rawUntil : new Intl.DateTimeFormat('en-IN', {day:'2-digit', month:'short', year:'numeric', hour:'2-digit', minute:'2-digit', hour12:true, timeZone:'Asia/Kolkata', timeZoneName:'short'}).format(untilDate);
            cooldownBadge = `<span class="badge-status danger">Cooldown until ${escapeHtml(untilText)} (${daysLeft}d left)</span>`;
        } else if (a.cooldownClearedByAdmin) {
            cooldownBadge = '<span class="badge-status success">Admin cleared</span>';
        } else if (a.cooldownUntil) {
            const untilDate = new Date(a.nextEligibleAt || a.cooldownUntil);
            const untilText = Number.isNaN(untilDate.getTime()) ? a.nextEligibleAt || a.cooldownUntil : new Intl.DateTimeFormat('en-IN', {day:'2-digit', month:'short', year:'numeric', hour:'2-digit', minute:'2-digit', hour12:true, timeZone:'Asia/Kolkata', timeZoneName:'short'}).format(untilDate);
            cooldownBadge = `<span class="badge-status warning">Cooldown ended (${escapeHtml(untilText)})</span>`;
        }

        return `
        <div class="app-card">
            <div class="app-card-header">
                <div>
                    <h3>${escapeHtml(a.employeeName || 'Candidate')}</h3>
                    <p>${escapeHtml(a.employeeEmail || '')} · ${escapeHtml(a.jobTitle || '')} · Application #${escapeHtml(a.id)}</p>
                </div>
                <div class="text-end">
                    <div class="ats-score">${a.atsScore != null ? Number(a.atsScore).toFixed(2) + '%' : '—'}</div>
                    <span class="badge-status ${statusClass(a.status)}">${escapeHtml(a.status)}</span>
                </div>
            </div>

            <div class="small-muted">
                CV: ${escapeHtml(a.cvFilename || 'Resume')}
                · Applied ${a.appliedAt ? new Date(a.appliedAt).toLocaleString() : ''}
            </div>

            <div class="d-flex flex-wrap align-items-center gap-2 mt-2 small">
                <span><strong>Rejections:</strong> <span class="badge-status ${rejections >= 3 ? 'danger' : 'warning'}">${rejections}x</span></span>
                <span><strong>Rejected On:</strong> ${escapeHtml(rejectedDate)}</span>
                <span><strong>Cooldown:</strong> ${cooldownBadge}</span>
            </div>

            ${matched.length || missing.length ? `
            <div class="ats-reasons mt-2">
                ${matched.map(x => `<span><i class="bi bi-check2"></i> ${escapeHtml(x)}</span>`).join('')}
                ${missing.map(x => `<span><i class="bi bi-dash"></i> ${escapeHtml(x)}</span>`).join('')}
            </div>` : ''}

            <div class="action-row mt-3">
                <button type="button" class="btn btn-sm btn-outline-secondary" onclick="openAdminProfileModal(${candidateUserId ? Number(candidateUserId) : 'null'})">
                    <i class="bi bi-person-lines-fill"></i> View profile
                </button>
                ${a.cvId != null ? `<a class="btn btn-sm btn-outline-primary" target="_blank" rel="noopener noreferrer" href="/api/admin/applications/${Number(a.id)}/cv"><i class="bi bi-file-earmark-pdf"></i> View CV</a>` : '<span class="small-muted">CV was removed by candidate</span>'}
                <select class="form-select form-select-sm" style="max-width:180px" id="admin-status-${a.id}">
                    ${['UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW', 'SELECTED', 'REJECTED'].map(s =>
                        `<option ${s === a.status ? 'selected' : ''}>${s}</option>`).join('')}
                </select>
                <button class="btn btn-sm btn-primary" onclick="adminUpdateApplication(${Number(a.id)})">Update</button>
                ${a.inCooldown ? `<button class="btn btn-sm btn-outline-warning" onclick="adminClearCooldown(${Number(a.id)})"><i class="bi bi-unlock"></i> Clear Cooldown</button>` : ''}
                <button class="btn btn-sm btn-outline-danger" onclick="adminDeleteApplication(${Number(a.id)})">Delete</button>
            </div>
        </div>`;
    }).join('') || '<div class="empty">No applications found.</div>';
}

async function adminClearCooldown(id) {
    if (!confirm('Lift the active cooldown period for this candidate so they can re-apply immediately?')) {
        return;
    }
    const r = await api('/api/admin/applications/' + id + '/clear-cooldown', { method: 'POST' });
    if (r.ok) {
        showToast('Candidate cooldown cleared.', 'success');
        await loadAdminApplications();
        if (typeof loadAdminAudit === 'function') await loadAdminAudit();
    } else {
        const j = await r.json().catch(() => ({}));
        showToast(j.message || 'Unable to clear cooldown.', 'error');
    }
}


async function adminUpdateApplication(id) {

    const status =
        document.getElementById(
            'admin-status-' + id
        ).value;

    const r =
        await api(
            '/api/admin/applications/'
            + id
            + '/status',
            {
                method: 'POST',
                headers: {
                    'Content-Type':
                        'application/json'
                },
                body: JSON.stringify({
                    status,
                    note:
                        'Updated from admin console'
                })
            }
        );

    if (r.ok) {

        showToast(
            'Application status updated.',
            'success'
        );

        await loadAdminApplications();

        if (typeof loadAdminAudit === 'function') {
            await loadAdminAudit();
        }

        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    showToast(
        j.message ||
        'Unable to update application.',
        'error'
    );
}


async function adminDeleteApplication(id) {

    if (!confirm(
        'Delete this application and its interview/status history? This cannot be undone.'
    )) {
        return;
    }

    const r =
        await api(
            '/api/admin/applications/'
            + id,
            {
                method: 'DELETE'
            }
        );

    if (r.ok) {

        showToast(
            'Application deleted.',
            'success'
        );

        await loadAdminApplications();

        if (typeof loadAdminAudit === 'function') {
            await loadAdminAudit();
        }

        return;
    }

    const j =
        await r.json()
            .catch(() => ({}));

    showToast(
        j.message ||
        'Unable to delete application.',
        'error'
    );
}


/* ---------------- AUDIT ---------------- */

function auditQuery() {

    const params =
        new URLSearchParams();

    const action =
        document.getElementById(
            'auditAction'
        )?.value;

    const entity =
        document.getElementById(
            'auditEntity'
        )?.value;

    const accountEmail =
        document.getElementById(
            'auditAccountEmail'
        )?.value;

    const accountMatch =
        document.getElementById(
            'auditAccountMatch'
        )?.value;

    const from =
        document.getElementById(
            'auditFrom'
        )?.value;

    const to =
        document.getElementById(
            'auditTo'
        )?.value;

    if (action) {
        params.set('action', action);
    }

    if (entity) {
        params.set('entityType', entity);
    }

    if (accountEmail?.trim()) {
        params.set('accountEmail', accountEmail.trim());
        params.set('accountMatch', accountMatch || 'EQUALS');
    }

    if (from) {
        params.set('from', from);
    }

    if (to) {
        params.set('to', to);
    }

    return params;
}


let auditPage = 0;
let auditHasMore = false;
let auditLoading = false;
let auditRequestId = 0;
let legacyAuditItems = null;

async function loadAdminAudit(append = false) {
    const el = document.getElementById('audit');
    if (!el) return;

    if (append && (auditLoading || !auditHasMore)) return;
    const requestId = ++auditRequestId;
    const requestedPage = append ? auditPage + 1 : 0;
    if (!append) {
        auditPage = 0;
        auditHasMore = false;
        legacyAuditItems = null;
        el.innerHTML = '<div class="empty">Loading audit activity...</div>';
    }

    const query = auditQuery();
    query.set('page', String(requestedPage));
    const url = '/api/admin/audit?' + query.toString();
    auditLoading = true;

    try {
        let result;
        if (append && legacyAuditItems) {
            result = legacyAuditItems;
        } else {
            const response = await api(url);
            if (!response.ok) {
                const errorBody = await response.json().catch(() => null);
                throw new Error(errorBody?.message || `Audit activity could not be loaded (HTTP ${response.status}).`);
            }
            result = await response.json();
        }

        if (requestId !== auditRequestId) return;
        let items;
        if (Array.isArray(result)) {
            legacyAuditItems = result;
            const offset = requestedPage * 12;
            items = result.slice(offset, offset + 12);
            auditHasMore = offset + items.length < result.length;
        } else if (result && Array.isArray(result.items) && typeof result.hasMore === 'boolean') {
            items = result.items;
            auditHasMore = result.hasMore;
        } else {
            throw new Error('The audit response was not a valid page.');
        }
        auditPage = requestedPage;

        const rows = items.map(item => `
            <div class="list-row">
                <div class="list-row-main">
                    <strong>${escapeHtml(item.action || 'Activity')}</strong>
                    <small>
                        ${escapeHtml(item.actorName || item.actorEmail || 'System')}
                        ${item.actorEmail ? ' · ' + escapeHtml(item.actorEmail) : ''}
                        ·
                        ${item.affectedAccountName ? 'Affected: ' + escapeHtml(item.affectedAccountName) : ''}
                        ${item.affectedAccountEmail ? ' (' + escapeHtml(item.affectedAccountEmail) + ')' : ''}
                        · ${escapeHtml(item.description || '')}
                        · ${item.createdAt ? new Date(item.createdAt).toLocaleString() : ''}
                    </small>
                </div>
                <span class="badge-status info">${escapeHtml(item.entityType || 'SYSTEM')}</span>
            </div>
        `).join('');
        if (!append && items.length === 0) {
            el.innerHTML = '<div class="empty">No audit records found.</div>';
            return;
        }
        if (!append) el.innerHTML = '';
        el.querySelector('.audit-load-more-wrap')?.remove();
        el.insertAdjacentHTML('beforeend', rows);
        if (auditHasMore) {
            el.insertAdjacentHTML('beforeend', '<div class="audit-load-more-wrap text-center py-3"><button class="btn btn-soft btn-sm" onclick="loadAdminAudit(true)">Load more</button></div>');
        }
    } catch (error) {
        if (requestId !== auditRequestId) return;
        console.error('Unable to load audit activity:', error);
        const message = escapeHtml(error.message || 'Unable to load audit activity. Please try again.');
        if (append) {
            el.querySelector('.audit-load-more-wrap')?.remove();
            el.insertAdjacentHTML('beforeend', `<div class="empty">${message}</div>`);
        } else {
            el.innerHTML = `<div class="empty">${message}</div>`;
        }
    } finally {
        if (requestId === auditRequestId) auditLoading = false;
    }
}

function exportAuditCsv() {

    const query =
        auditQuery();

    const url =
        '/api/admin/audit/export'
        + (
            query.toString()
            ? '?' + query.toString()
            : ''
        );

    window.location.href = url;
}
