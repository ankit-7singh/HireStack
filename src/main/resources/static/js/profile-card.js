(() => {
  if (window.HireStackProfileCard) return;

  const list = (title, values, emptyText) => `
    <section class="candidate-profile-section">
      <h3>${escapeHtml(title)}</h3>
      ${values.length
        ? `<ul>${values.map(value => `<li>${escapeHtml(value)}</li>`).join('')}</ul>`
        : `<p class="candidate-profile-empty">${escapeHtml(emptyText)}</p>`}
    </section>`;

  function parseArray(value) {
    if (Array.isArray(value)) return value;
    try {
      const parsed = JSON.parse(value || '[]');
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  }

  function render(profile = {}) {
    const name = profile.name || 'Candidate';
    const initials = name.split(/\s+/).slice(0, 2)
      .map(part => part[0]?.toUpperCase() || '').join('') || 'HS';
    const skills = parseArray(profile.skillsJson);
    const education = parseArray(profile.educationJson);
    const previousOrganisations = parseArray(profile.previousOrganisations);
    const certifications = parseArray(profile.certificationsJson);
    const money = value => value == null
      ? 'Not specified'
      : String.fromCodePoint(0x20b9) + Number(value).toLocaleString('en-IN');
    const phone = [profile.countryCode, profile.phoneNumber].filter(Boolean).join(' ') || 'Phone unavailable';

    return `
      <div class="candidate-profile-card">
        <div class="candidate-profile-hero">
          <div class="candidate-profile-avatar" aria-hidden="true">${escapeHtml(initials)}</div>
          <div class="candidate-profile-hero-copy">
            <div class="candidate-profile-name-row"><h3>${escapeHtml(name)}</h3>${profile.status ? `<span>${escapeHtml(profile.status)}</span>` : ''}</div>
            <p>${escapeHtml(profile.headline || 'No professional headline added')}</p>
            <div class="candidate-profile-contact">
              <span><i class="bi bi-envelope" aria-hidden="true"></i> ${escapeHtml(profile.email || 'Email unavailable')}</span>
              <span><i class="bi bi-telephone" aria-hidden="true"></i> ${escapeHtml(phone)}</span>
            </div>
          </div>
        </div>
        <div class="candidate-profile-metrics">
          <div><span>Experience</span><strong>${profile.totalExperienceYears != null ? `${escapeHtml(profile.totalExperienceYears)} years` : 'Not specified'}</strong></div>
          <div><span>Current CTC</span><strong>${escapeHtml(money(profile.currentCtc))}</strong></div>
          <div><span>Expected salary</span><strong>${escapeHtml(money(profile.expectedSalary))}</strong></div>
        </div>
        <section class="candidate-profile-section">
          <h3>Work preferences</h3>
          <div class="candidate-profile-facts">
            <div><span>Current organisation</span><strong>${escapeHtml(profile.currentOrganisation || 'Not specified')}</strong></div>
            <div><span>Current designation</span><strong>${escapeHtml(profile.currentDesignation || 'Not specified')}</strong></div>
            <div><span>Preferred location</span><strong>${escapeHtml(profile.preferredLocation || 'Not specified')}</strong></div>
            <div><span>Notice period</span><strong>${profile.noticePeriodDays != null ? `${escapeHtml(profile.noticePeriodDays)} days` : 'Not specified'}</strong></div>
          </div>
        </section>
        <section class="candidate-profile-section">
          <h3>Skills</h3>
          ${skills.length
            ? `<div class="candidate-profile-skills">${skills.map(skill => `<span>${escapeHtml(skill)}</span>`).join('')}</div>`
            : '<p class="candidate-profile-empty">No skills added.</p>'}
        </section>
        ${list('Education', education, 'No education details added.')}
        ${list('Previous organisations', previousOrganisations, 'No previous organisations listed.')}
        ${list('Certifications', certifications, 'No certifications added.')}
      </div>`;
  }

  window.HireStackProfileCard = {render};
})();
