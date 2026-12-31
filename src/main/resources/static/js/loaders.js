(() => {
  if (window.HireStackLoaders) return;

  const buttonStates = new WeakMap();
  let recentIntent = null;
  let activeRequests = 0;
  let progressTimer = 0;
  let progressHideTimer = 0;
  let navigationTimer = 0;
  let progressHost;
  let progressBar;

  function getProgress() {
    if (progressHost) return;
    progressHost = document.createElement('div');
    progressHost.className = 'hs-page-progress';
    progressHost.setAttribute('role', 'progressbar');
    progressHost.setAttribute('aria-label', 'Page loading');
    progressHost.setAttribute('aria-valuemin', '0');
    progressHost.setAttribute('aria-valuemax', '100');
    progressHost.setAttribute('aria-valuenow', '0');
    progressHost.setAttribute('aria-live', 'polite');
    progressBar = document.createElement('span');
    progressBar.className = 'hs-page-progress-bar';
    progressHost.appendChild(progressBar);
    document.body.appendChild(progressHost);
  }

  function showProgress() {
    getProgress();
    progressHost.classList.add('is-visible');
    progressHost.setAttribute('aria-busy', 'true');
    progressHost.setAttribute('aria-valuenow', '70');
    progressBar.classList.remove('is-complete');
    requestAnimationFrame(() => progressBar.classList.add('is-loading'));
  }

  function startRequest() {
    activeRequests += 1;
    clearTimeout(progressHideTimer);
    if (activeRequests === 1) {
      clearTimeout(progressTimer);
      progressTimer = window.setTimeout(showProgress, 300);
    }
    let finished = false;
    return () => {
      if (finished) return;
      finished = true;
      activeRequests = Math.max(0, activeRequests - 1);
      if (activeRequests !== 0) return;
      clearTimeout(progressTimer);
      if (!progressHost || !progressHost.classList.contains('is-visible')) return;
      progressHost.setAttribute('aria-valuenow', '100');
      progressBar.classList.remove('is-loading');
      progressBar.classList.add('is-complete');
      progressHideTimer = window.setTimeout(() => {
        progressHost.classList.remove('is-visible');
        progressHost.removeAttribute('aria-busy');
        progressBar.classList.remove('is-complete');
        progressHost.setAttribute('aria-valuenow', '0');
      }, 180);
    };
  }

  function inferText(button) {
    const text = (button.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
    if (/sign in|log in/.test(text)) return 'Signing in…';
    if (/sign out|log out/.test(text)) return 'Signing out…';
    if (/register|create account|create admin/.test(text)) return 'Creating account…';
    if (/create job|save job/.test(text)) return 'Saving job…';
    if (/reset password/.test(text)) return 'Resetting password…';
    if (/forgot|send.*link/.test(text)) return 'Sending link…';
    if (/resend|send.*code/.test(text)) return 'Sending code…';
    if (/verify|verification/.test(text)) return 'Verifying…';
    if (/upload/.test(text)) return 'Uploading…';
    if (/apply|application/.test(text)) return 'Applying…';
    if (/delete|remove/.test(text)) return 'Deleting…';
    if (/close/.test(text)) return 'Closing…';
    if (/schedule|interview/.test(text)) return 'Scheduling…';
    if (/save|update|edit|role|status|submit/.test(text)) return 'Saving…';
    if (/refresh|load|view profile/.test(text)) return 'Loading…';
    return 'Working…';
  }

  function beginButton(button, label, baseline) {
    if (!(button instanceof HTMLElement)) return () => {};
    let state = buttonStates.get(button);
    if (!state) {
      const rect = button.getBoundingClientRect();
      state = {
        count: 0,
        originalHtml: baseline?.html ?? button.innerHTML,
        originalDisabled: baseline?.disabled ?? button.disabled,
        originalWidth: baseline?.width ?? rect.width,
        originalMinWidth: button.style.minWidth,
        originalInlineWidth: button.style.width,
        timer: 0,
        restoreTimer: 0,
        shown: false
      };
      buttonStates.set(button, state);
    }
    state.count += 1;
    clearTimeout(state.restoreTimer);
    button.disabled = true;
    button.setAttribute('aria-busy', 'true');
    button.setAttribute('aria-live', 'polite');
    if (!state.shown && !state.timer) {
      state.timer = window.setTimeout(() => {
        state.timer = 0;
        if (state.count <= 0 || !button.isConnected) return;
        state.shown = true;
        button.style.width = `${Math.ceil(state.originalWidth)}px`;
        const filledButton = ['btn-primary', 'btn-dark', 'btn-danger', 'btn-success'].some(name => button.classList.contains(name));
        button.classList.toggle('hs-loading-dark', filledButton);
        button.classList.toggle('hs-loading-light', !filledButton);
        button.setAttribute('aria-busy', 'true');
        button.setAttribute('aria-live', 'polite');
        button.disabled = true;
        button.innerHTML = `<span class="hs-button-spinner" aria-hidden="true"></span><span class="hs-button-label">${label || inferText(button)}</span>`;
      }, 300);
    }
    let finished = false;
    return () => {
      if (finished) return;
      finished = true;
      state.count = Math.max(0, state.count - 1);
      if (state.count !== 0) return;
      clearTimeout(state.timer);
      state.timer = 0;
      state.restoreTimer = window.setTimeout(() => {
        state.restoreTimer = 0;
        if (button.isConnected) {
          if (state.shown) {
            button.innerHTML = state.originalHtml;
            button.style.width = state.originalInlineWidth;
            button.style.minWidth = state.originalMinWidth;
          }
          button.disabled = state.originalDisabled;
          button.removeAttribute('aria-busy');
          button.removeAttribute('aria-live');
          button.classList.remove('hs-loading-dark', 'hs-loading-light');
        }
        state.shown = false;
        buttonStates.delete(button);
      }, 120);
    };
  }

  function beginDots(host, label) {
    if (!(host instanceof HTMLElement)) return () => {};
    let node;
    const timer = window.setTimeout(() => {
      if (!host.isConnected) return;
      node = document.createElement('span');
      node.className = 'hs-inline-analysis';
      node.setAttribute('role', 'status');
      node.setAttribute('aria-live', 'polite');
      node.innerHTML = `<span class="hs-analysis-dots" aria-hidden="true"><i></i><i></i><i></i></span><span>${label}</span>`;
      host.appendChild(node);
    }, 300);
    let finished = false;
    return () => {
      if (finished) return;
      finished = true;
      clearTimeout(timer);
      node?.remove();
    };
  }

  function isRoadmapStatusRequest(args) {
    const requestUrl = String(args[0]?.url || args[0] || '');
    if (!/\/api\/(?:admin\/)?applications\/\d+\/status(?:\?|$)/.test(requestUrl)) return false;
    try {
      return JSON.parse(args[1]?.body || '{}').status === 'REJECTED';
    } catch {
      return false;
    }
  }

  document.addEventListener('click', event => {
    if (event.button !== 0 || event.defaultPrevented) return;
    const button = event.target.closest?.('button, input[type="submit"]');
    if (!button || button.disabled) return;
    recentIntent = {
      button,
      html: button.innerHTML,
      disabled: button.disabled,
      width: button.getBoundingClientRect().width,
      at: Date.now()
    };
  }, true);

  document.addEventListener('submit', event => {
    const form = event.target;
    const button = event.submitter || form.querySelector('button[type="submit"], button:not([type]), input[type="submit"]');
    if (!button) return;
    recentIntent = {
      button,
      html: button.innerHTML || button.value,
      disabled: button.disabled,
      width: button.getBoundingClientRect().width,
      at: Date.now()
    };
  }, true);

  const originalFetch = window.fetch.bind(window);
  window.fetch = function (...args) {
    const stopRequest = startRequest();
    const intent = recentIntent && Date.now() - recentIntent.at < 2000 ? recentIntent : null;
    const stopButton = intent && !intent.button.matches('.js-apply-btn')
      ? beginButton(intent.button, null, intent)
      : () => {};
    const host = intent?.button.closest('.action-row, .app-card, .list-row') || intent?.button.parentElement;
    const stopDots = isRoadmapStatusRequest(args) ? beginDots(host, 'Building your roadmap…') : () => {};
    const request = args[0];
    const requestOptions = args[1] || {};
    const method = String(requestOptions.method || request?.method || 'GET').toUpperCase();
    let requestTimeout = 0;
    try {
      if (method === 'GET' || method === 'HEAD') {
        const controller = new AbortController();
        requestTimeout = window.setTimeout(() => controller.abort(), 45000);
        args[1] = {...requestOptions, signal: controller.signal};
      }
      return originalFetch(...args).finally(() => {
        clearTimeout(requestTimeout);
        stopButton();
        stopDots();
        stopRequest();
      });
    } catch (error) {
      clearTimeout(requestTimeout);
      stopButton();
      stopDots();
      stopRequest();
      throw error;
    }
  };

  document.addEventListener('click', event => {
    const link = event.target.closest?.('a[href]');
    if (!link || event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    if (link.target && link.target !== '_self' || link.hasAttribute('download')) return;
    const targetUrl = new URL(link.href, window.location.href);
    if (targetUrl.origin !== window.location.origin || targetUrl.pathname === window.location.pathname && targetUrl.search === window.location.search && targetUrl.hash) return;
    clearTimeout(navigationTimer);
    navigationTimer = window.setTimeout(showProgress, 300);
    window.setTimeout(() => {
      clearTimeout(navigationTimer);
      navigationTimer = 0;
      if (activeRequests || !progressHost?.classList.contains('is-visible')) return;
      progressHost.setAttribute('aria-valuenow', '100');
      progressBar.classList.remove('is-loading');
      progressBar.classList.add('is-complete');
      progressHideTimer = window.setTimeout(() => {
        progressHost.classList.remove('is-visible');
        progressHost.removeAttribute('aria-busy');
        progressBar.classList.remove('is-complete');
        progressHost.setAttribute('aria-valuenow', '0');
      }, 180);
    }, 15000);
  }, true);
  window.addEventListener('pagehide', () => {
    clearTimeout(navigationTimer);
    if (progressHost) progressHost.classList.add('is-navigating');
  });

  function skeletonMarkup(kind) {
    const lines = count => Array.from({length: count}, (_, i) => `<span class="hs-skeleton-line hs-skeleton-line-${i + 1}"></span>`).join('');
    if (kind === 'jobs') return `<div class="hs-skeleton-grid">${Array.from({length: 3}, () => `<div class="hs-skeleton-card hs-skeleton-job">${lines(4)}</div>`).join('')}</div>`;
    if (kind === 'dashboard') return `<div class="hs-skeleton-grid hs-skeleton-dashboard">${Array.from({length: 4}, () => `<div class="hs-skeleton-card">${lines(3)}</div>`).join('')}</div>`;
    if (kind === 'applications') return `<div class="hs-skeleton-stack">${Array.from({length: 3}, () => `<div class="hs-skeleton-card hs-skeleton-application">${lines(4)}</div>`).join('')}</div>`;
    return `<div class="hs-skeleton-stack">${Array.from({length: 4}, () => `<div class="hs-skeleton-row">${lines(3)}</div>`).join('')}</div>`;
  }

  function isPendingContent(target) {
    return !target.textContent.trim() || /\bloading\b|\bfetching\b/i.test(target.textContent);
  }

  function installSkeleton(target, kind) {
    target.setAttribute('aria-busy', 'true');
    target.setAttribute('aria-live', 'polite');
    let observer;
    let timeout;
    let rendering = false;
    const finish = () => {
      clearTimeout(timeout);
      observer?.disconnect();
      target.removeAttribute('aria-busy');
      target.removeAttribute('aria-live');
    };
    const draw = () => {
      rendering = true;
      target.innerHTML = skeletonMarkup(kind);
      rendering = false;
    };
    window.setTimeout(() => {
      if (!target.isConnected) return finish();
      if (!isPendingContent(target)) return finish();
      draw();
      observer = new MutationObserver(() => {
        if (rendering || target.querySelector('.hs-skeleton-card, .hs-skeleton-row')) return;
        if (isPendingContent(target)) {
          draw();
          return;
        }
        finish();
      });
      observer.observe(target, {childList: true, subtree: true, characterData: true});
      timeout = window.setTimeout(() => {
        if (!target.querySelector('.hs-skeleton-card, .hs-skeleton-row')) return finish();
        target.innerHTML = `<div class="hs-loader-error" role="alert">This content is taking longer than expected. <button type="button" data-hs-reload>Retry</button></div>`;
        finish();
      }, 45000);
    }, 300);
  }

  function installSkeletons() {
    const targets = [
      ['jobs', 'jobs'],
      ['applications', 'applications'],
      ['adminApplications', 'applications'],
      ['recruiterApplications', 'applications'],
      ['content', 'dashboard'],
      ['list', 'rows'],
      ['users', 'rows'],
      ['adminJobs', 'rows'],
      ['audit', 'rows']
    ];
    targets.forEach(([id, kind]) => {
      const target = document.getElementById(id);
      if (target) installSkeleton(target, kind);
    });
  }

  document.addEventListener('click', event => {
    if (event.target.closest?.('[data-hs-reload]')) window.location.reload();
  });

  function uploadProgress(container, button) {
    const finishButton = beginButton(button, 'Uploading…');
    let timer = 0;
    let shown = false;
    let status;
    let bar;
    let value;
    let latestPercent = 0;
    let hasProgress = false;
    let processingState = false;
    const renderCurrent = () => {
      if (!shown) return;
      if (hasProgress) {
        bar.style.width = `${latestPercent}%`;
        value.textContent = `${latestPercent}%`;
      }
      if (processingState) status.textContent = 'Processing…';
    };
    container.setAttribute('aria-live', 'polite');
    container.setAttribute('aria-busy', 'true');
    timer = window.setTimeout(() => {
      shown = true;
      container.innerHTML = `<div class="hs-upload-state"><div class="hs-upload-track"><span class="hs-upload-fill"></span></div><div class="hs-upload-caption"><span class="hs-upload-status">Uploading your CV…</span><span class="hs-upload-value" aria-live="polite"></span></div></div>`;
      status = container.querySelector('.hs-upload-status');
      bar = container.querySelector('.hs-upload-fill');
      value = container.querySelector('.hs-upload-value');
      renderCurrent();
    }, 300);
    return {
      set(percent) {
        if (!Number.isFinite(percent)) return;
        latestPercent = Math.max(0, Math.min(100, Math.round(percent)));
        hasProgress = true;
        renderCurrent();
      },
      processing() {
        processingState = true;
        renderCurrent();
      },
      finish(message, isError = false) {
        clearTimeout(timer);
        container.removeAttribute('aria-busy');
        container.removeAttribute('aria-live');
        finishButton();
        if (message) {
          container.textContent = message;
          container.style.color = isError ? 'var(--danger)' : 'var(--success)';
        }
      }
    };
  }

  window.HireStackLoaders = {beginButton, uploadProgress};
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', installSkeletons, {once: true});
  else installSkeletons();
})();
