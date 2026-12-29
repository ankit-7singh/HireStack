(async () => {
    const content = document.getElementById('content');

    try {
        const user = await requireUser();

        if (!user) {
            return;
        }

        renderUserBadge(user);
        setupSidebarRoleLinks(user);

        const roles = user.roles || [];
        const role =
            roles.includes('ADMIN') ? 'ADMIN' :
            roles.includes('RECRUITER') ? 'RECRUITER' :
            'EMPLOYEE';

        /*
         * Render the basic dashboard immediately.
         * API statistics are loaded separately so one failed API
         * does not make the entire dashboard blank.
         */

        if (role === 'ADMIN') {
            content.innerHTML = `
                <div class="col-12">
                    <div class="notice">
                        <div>
                            <i class="bi bi-shield-lock"></i>
                            <div>
                                <strong>Administrator workspace</strong>
                                <p>
                                    Manage users, roles, account status and
                                    audit activity.
                                </p>
                            </div>
                        </div>
                        <a href="/admin.html">Open Admin →</a>
                    </div>
                </div>

                <div class="col-md-4">
                    <div class="stat-card">
                        <div class="stat-icon">
                            <i class="bi bi-people"></i>
                        </div>
                        <span>Administration</span>
                        <strong>Users & roles</strong>
                        <small>
                            Manage application accounts and access.
                        </small>
                    </div>
                </div>

                <div class="col-md-4">
                    <div class="stat-card">
                        <div class="stat-icon">
                            <i class="bi bi-journal-text"></i>
                        </div>
                        <span>Audit</span>
                        <strong>Activity records</strong>
                        <small>
                            Review security and administrative actions.
                        </small>
                    </div>
                </div>

                <div class="col-md-4">
                    <div class="stat-card">
                        <div class="stat-icon">
                            <i class="bi bi-briefcase"></i>
                        </div>
                        <span>Recruitment</span>
                        <strong>Job workspace</strong>
                        <small>
                            Review the recruitment system from the admin area.
                        </small>
                    </div>
                </div>
            `;

            return;
        }

        if (role === 'RECRUITER') {
            content.innerHTML = `
                <div class="col-12">
                    <div class="notice">
                        <div>
                            <i class="bi bi-briefcase"></i>
                            <div>
                                <strong>Recruiter workspace</strong>
                                <p>
                                    Create roles, review applicants and manage
                                    the hiring pipeline.
                                </p>
                            </div>
                        </div>
                        <a href="/recruiter.html">Open Recruiter →</a>
                    </div>
                </div>

                <div class="col-md-4">
                    <div class="stat-card">
                        <div class="stat-icon">
                            <i class="bi bi-briefcase"></i>
                        </div>
                        <span>My jobs</span>
                        <strong id="myJobsCount">0</strong>
                        <small>
                            Roles owned by your recruiter account.
                        </small>
                    </div>
                </div>

                <div class="col-md-4">
                    <div class="stat-card">
                        <div class="stat-icon">
                            <i class="bi bi-search"></i>
                        </div>
                        <span>Open positions</span>
                        <strong id="openJobsCount">0</strong>
                        <small>
                            Currently available positions.
                        </small>
                    </div>
                </div>

                <div class="col-md-4">
                    <div class="stat-card">
                        <div class="stat-icon">
                            <i class="bi bi-people"></i>
                        </div>
                        <span>Recruitment</span>
                        <strong>Manage candidates</strong>
                        <small>
                            Review applications and ATS results.
                        </small>
                    </div>
                </div>
            `;

            /*
             * Load recruiter statistics independently.
             */
            try {
                const response = await api('/api/jobs/mine');

                if (response.ok) {
                    const jobs = await response.json();

                    const myJobsCount =
                        document.getElementById('myJobsCount');

                    if (myJobsCount) {
                        myJobsCount.textContent = jobs.length;
                    }
                }
            } catch (error) {
                console.error('Unable to load recruiter jobs:', error);
            }

            try {
                const response = await api('/api/jobs');

                if (response.ok) {
                    const jobs = await response.json();

                    const openJobsCount =
                        document.getElementById('openJobsCount');

                    if (openJobsCount) {
                        openJobsCount.textContent = jobs.length;
                    }
                }
            } catch (error) {
                console.error('Unable to load open jobs:', error);
            }

            return;
        }

        /*
         * EMPLOYEE DASHBOARD
         */

        content.innerHTML = `
            <div class="col-12">
                <div class="notice">
                    <div>
                        <i class="bi bi-person-check"></i>
                        <div>
                            <strong>Complete your professional profile</strong>
                            <p>
                                Add your skills, experience and preferences
                                to improve job matching.
                            </p>
                        </div>
                    </div>
                    <a href="/profile.html">
                        Complete profile →
                    </a>
                </div>
            </div>

            <div class="col-md-3 col-sm-6">
                <div class="stat-card">
                    <div class="stat-icon">
                        <i class="bi bi-person"></i>
                    </div>
                    <span>Profile</span>
                    <strong id="profileCompletion">0%</strong>
                    <small>
                        Professional profile completion
                    </small>
                </div>
            </div>

            <div class="col-md-3 col-sm-6">
                <div class="stat-card">
                    <div class="stat-icon">
                        <i class="bi bi-file-earmark-pdf"></i>
                    </div>
                    <span>CV versions</span>
                    <strong id="cvCount">0</strong>
                    <small>
                        Securely stored resume versions
                    </small>
                </div>
            </div>

            <div class="col-md-3 col-sm-6">
                <div class="stat-card">
                    <div class="stat-icon">
                        <i class="bi bi-send"></i>
                    </div>
                    <span>Applications</span>
                    <strong id="applicationCount">0</strong>
                    <small>
                        Your submitted applications
                    </small>
                </div>
            </div>

            <div class="col-md-3 col-sm-6">
                <div class="stat-card">
                    <div class="stat-icon">
                        <i class="bi bi-briefcase"></i>
                    </div>
                    <span>Open jobs</span>
                    <strong id="openJobCount">0</strong>
                    <small>
                        Current opportunities
                    </small>
                </div>
            </div>

            <div class="col-12">
                <div class="section-head">
                    <div>
                        <h2>Quick actions</h2>
                        <p>
                            Keep your profile and application data ready
                            for matching.
                        </p>
                    </div>
                </div>

                <div class="row g-3">

                    <div class="col-md-4">
                        <div class="quick-card">
                            <h3>Professional profile</h3>
                            <p>
                                Add skills, experience, education and
                                preferences.
                            </p>
                            <a href="/profile.html">
                                Update profile →
                            </a>
                        </div>
                    </div>

                    <div class="col-md-4">
                        <div class="quick-card">
                            <h3>CV versions</h3>
                            <p>
                                Upload a PDF resume for ATS screening
                                and applications.
                            </p>
                            <a href="/cv.html">
                                Manage CV →
                            </a>
                        </div>
                    </div>

                    <div class="col-md-4">
                        <div class="quick-card">
                            <h3>Find opportunities</h3>
                            <p>
                                Review open roles and submit applications.
                            </p>
                            <a href="/jobs.html">
                                Browse jobs →
                            </a>
                        </div>
                    </div>

                </div>
            </div>
        `;

        /*
         * Load employee data independently.
         */
        try {
            const response = await api('/api/profile');

            if (response.ok) {
                const profile = await response.json();

                const fields = [
                    profile.headline,
                    profile.totalExperienceYears,
                    profile.currentOrganisation,
                    profile.currentDesignation,
                    profile.preferredLocation,
                    profile.skillsJson &&
                        profile.skillsJson !== '[]'
                ];

                const completed =
                    fields.filter(Boolean).length;

                const completion =
                    Math.round((completed / fields.length) * 100);

                const element =
                    document.getElementById('profileCompletion');

                if (element) {
                    element.textContent = `${completion}%`;
                }
            }
        } catch (error) {
            console.error('Unable to load profile:', error);
        }

        try {
            const response = await api('/api/cvs');

            if (response.ok) {
                const cvs = await response.json();

                const element =
                    document.getElementById('cvCount');

                if (element) {
                    element.textContent = cvs.length;
                }
            }
        } catch (error) {
            console.error('Unable to load CVs:', error);
        }

        try {
            const response =
                await api('/api/applications/mine/count');

            if (response.ok) {
                const applicationCount = await response.json();

                const element =
                    document.getElementById('applicationCount');

                if (element) {
                    element.textContent = applicationCount;
                }
            }
        } catch (error) {
            console.error('Unable to load applications:', error);
        }

        try {
            const response = await api('/api/jobs');

            if (response.ok) {
                const jobs = await response.json();

                const element =
                    document.getElementById('openJobCount');

                if (element) {
                    element.textContent = jobs.length;
                }
            }
        } catch (error) {
            console.error('Unable to load jobs:', error);
        }

    } catch (error) {
        console.error('Dashboard initialization failed:', error);

        if (content) {
            content.innerHTML = `
                <div class="col-12">
                    <div class="panel">
                        <div class="empty">
                            <i class="bi bi-exclamation-triangle"></i>
                            <strong>Unable to load dashboard</strong>
                            <p>
                                Please refresh the page. If the problem
                                continues, check the application server logs.
                            </p>
                            <button
                                class="btn btn-primary mt-2"
                                onclick="location.reload()">
                                Refresh dashboard
                            </button>
                        </div>
                    </div>
                </div>
            `;
        }
    }
})();
