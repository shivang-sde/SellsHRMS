// Employee dashboard cards use the employee-scoped consolidated dashboard API.
$(function () {
  const root = document.querySelector('.emp-dashboard-page');
  if (!root || root.dataset.dashboardInitialized === 'true') return;
  root.dataset.dashboardInitialized = 'true';

  const app = window.APP || {};
  const contextPath = root.dataset.contextPath || app.CONTEXT_PATH || '';
  const employeeId = app.EMPLOYEE_ID || $('#loggedEmployeeId').val();
  let dashboardRequest = null;

  const cardSections = [
    { id: 'attendanceMonthBody', key: 'attendanceMonth', loading: 'Loading attendance…', render: renderAttendance },
    { id: 'leaveCardBody', key: 'leaveBalances', loading: 'Loading leave…', render: renderLeave },
    { id: 'payslipCardBody', key: 'latestPayslip', loading: 'Loading payslip…', render: renderPayslip },
    { id: 'tasksCardBody', key: 'tasks', loading: 'Loading tasks…', render: renderTasks },
    { id: 'holidaysCardBody', key: 'holidays', loading: 'Loading holidays…', render: renderHolidays },
    {
      id: 'birthdaysCardBody',
      key: 'birthdays',
      loading: 'Loading birthdays…',
      render: function (container, section) {
        renderPeople(container, section, 'No upcoming birthdays.');
      }
    },
    {
      id: 'anniversariesCardBody',
      key: 'anniversaries',
      loading: 'Loading anniversaries…',
      render: function (container, section) {
        renderPeople(container, section, 'No upcoming work anniversaries.');
      }
    },
    { id: 'announcementsCardBody', key: 'announcements', loading: 'Loading announcements…', render: renderAnnouncements },
    { id: 'eventsCardBody', key: 'events', loading: 'Loading events…', render: renderEvents }
  ];

  initializeEmailComposer();
  loadEmployeeProfile(employeeId);
  setDashboardDate();

  root.addEventListener('click', function (event) {
    if (event.target.closest('[data-dashboard-retry]')) {
      loadDashboard();
    }
  });

  loadDashboard();

  async function loadDashboard() {
    if (dashboardRequest) return dashboardRequest;
    setCardsLoading();

    dashboardRequest = (async function () {
      try {
        const response = await fetch(`${contextPath}/api/dashboard/me`, {
          method: 'GET',
          credentials: 'same-origin',
          headers: { Accept: 'application/json' }
        });
        const payload = await readResponse(response);
        const dashboard = payload && payload.data;
        if (!dashboard || typeof dashboard !== 'object') {
          throw new Error('The dashboard response did not contain dashboard data.');
        }

        cardSections.forEach(function (card) {
          try {
            const section = dashboard[card.key];
            if (!section || typeof section !== 'object') {
              throw new Error('Dashboard data is missing for this card.');
            }
            card.render(document.getElementById(card.id), section, dashboard);
          } catch (error) {
            renderCardError(document.getElementById(card.id), error.message);
          }
        });
      } catch (error) {
        cardSections.forEach(function (card) {
          renderCardError(document.getElementById(card.id), error.message, true);
        });
      } finally {
        dashboardRequest = null;
      }
    })();

    return dashboardRequest;
  }

  async function readResponse(response) {
    let payload = null;
    try {
      payload = await response.json();
    } catch (error) {
      if (response.ok) {
        throw new Error('The dashboard returned an unreadable response.');
      }
    }

    if (!response.ok) {
      const message = payload && payload.message;
      if (response.status === 401) {
        throw new Error(message || 'Your session has expired. Sign in again to load the dashboard.');
      }
      if (response.status === 403) {
        throw new Error(message || 'You do not have permission to view this employee dashboard.');
      }
      throw new Error(message || `Dashboard could not be loaded (HTTP ${response.status}).`);
    }
    if (payload && payload.success === false) {
      throw new Error(payload.message || 'The dashboard request failed.');
    }
    return payload;
  }

  function setCardsLoading() {
    cardSections.forEach(function (card) {
      const container = document.getElementById(card.id);
      if (!container) return;
      container.setAttribute('aria-busy', 'true');
      container.replaceChildren();
      const loading = element('div', 'dash-loading');
      loading.setAttribute('role', 'status');
      const spinner = element('span', 'spinner-border spinner-border-sm');
      spinner.setAttribute('aria-hidden', 'true');
      loading.append(spinner, element('span', '', card.loading));
      container.appendChild(loading);
    });
  }

  function renderSection(container, section, emptyMessage, renderItems) {
    if (!container) return;
    container.replaceChildren();
    container.setAttribute('aria-busy', 'false');

    if (section.status === 'error') {
      renderMessage(container, 'dash-error', section.message || 'Unable to load this section.');
      return;
    }

    const items = Array.isArray(section.items) ? section.items : [];
    if (section.status === 'empty' || items.length === 0) {
      renderMessage(container, 'dash-empty', section.message || emptyMessage);
      return;
    }
    renderItems(container, items);
  }

  function renderAttendance(container, section) {
    renderSection(container, section, 'No attendance data.', function (target, items) {
      const summary = items[0];
      if (!summary || typeof summary !== 'object') {
        renderMessage(target, 'dash-empty', section.message || 'No attendance data.');
        return;
      }
      setText(document.getElementById('monthLabel'), summary.monthLabel || 'This month');

      const metrics = [
        ['Present', summary.present, 'green'],
        ['Half day', summary.halfDay, 'blue'],
        ['Short day', summary.shortDay, 'blue'],
        ['Absent', summary.absent, 'red'],
        ['Leave', summary.leave, 'cyan'],
        ['Holiday', summary.holiday, 'cyan'],
        ['Week off', summary.weekOff, 'cyan'],
        ['Late', summary.lateCount, 'amber'],
        ['Early out', summary.earlyOutCount, 'amber'],
        ['Hours', summary.totalHours, 'blue']
      ];
      const grid = element('div', 'dash-metrics');
      metrics.forEach(function (metric) {
        if (!isPresent(metric[1])) return;
        const card = element('div', `dash-metric dash-metric--${metric[2]}`);
        card.append(
          element('span', 'dash-metric__value', formatNumber(metric[1])),
          element('span', 'dash-metric__label', metric[0])
        );
        grid.appendChild(card);
      });
      target.appendChild(grid);
    });
  }

  function renderLeave(container, balances, dashboard) {
    if (!container) return;
    container.replaceChildren();

    renderLeaveSections(container, balances, dashboard && dashboard.pendingLeaves);
    container.setAttribute('aria-busy', 'false');
  }

  function renderLeaveSections(container, balances, pending) {
    renderLeavePart(container, balances, 'Available balance', 'No leave balances available.',
      function (target, items) {
        const chips = element('div', 'dash-chips');
        items.forEach(function (item) {
          if (!item || typeof item !== 'object') return;
          const chip = element('span', 'dash-chip');
          chip.append(
            element('span', 'dash-chip__label', item.leaveType || 'Leave'),
            element('span', 'dash-chip__value',
              isPresent(item.available) ? formatNumber(item.available) : '—')
          );
          chips.appendChild(chip);
        });
        if (chips.childElementCount) target.appendChild(chips);
      });

    renderLeavePart(container, pending, 'Pending requests', 'No pending leave requests.',
      function (target, items) {
        const list = element('ul', 'dash-list');
        items.forEach(function (item) {
          if (!item || typeof item !== 'object') return;
          const dates = [formatDate(item.startDate), formatDate(item.endDate)]
            .filter(Boolean).join(' – ');
          const meta = [item.leaveType, dates, isPresent(item.days) ? `${formatNumber(item.days)} days` : null]
            .filter(Boolean).join(' · ');
          list.appendChild(listItem(item.leaveType || 'Leave request', meta));
        });
        if (list.childElementCount) target.appendChild(list);
      });
  }

  function renderLeavePart(container, section, title, emptyMessage, renderItems) {
    const heading = element('h4', 'dash-subhead', title);
    container.appendChild(heading);
    if (!section || typeof section !== 'object') {
      renderMessage(container, 'dash-error', 'This leave information is unavailable.');
      return;
    }
    if (section.status === 'error') {
      renderMessage(container, 'dash-error', section.message || 'Unable to load this leave information.');
      return;
    }
    const items = Array.isArray(section.items) ? section.items : [];
    if (section.status === 'empty' || items.length === 0) {
      renderMessage(container, 'dash-empty', section.message || emptyMessage);
      return;
    }
    renderItems(container, items);
  }

  function renderPayslip(container, section) {
    renderSection(container, section, 'No payslip available yet.', function (target, items) {
      const slip = items[0];
      if (!slip || typeof slip !== 'object') {
        renderMessage(target, 'dash-empty', section.message || 'No payslip available yet.');
        return;
      }
      const pay = element('div', 'dash-pay');
      pay.append(
        element('p', 'dash-pay__period', slip.period || 'Latest pay period'),
        element('p', 'dash-pay__label', 'Net pay'),
        element('p', 'dash-pay__amount',
          isPresent(slip.netPay) ? formatNumber(slip.netPay) : 'Not available')
      );
      const badges = element('div', 'dash-inline-badges');
      if (isPresent(slip.status)) badges.appendChild(statusBadge(slip.status));
      if (typeof slip.credited === 'boolean') {
        badges.appendChild(statusBadge(slip.credited ? 'Credited' : 'Not credited'));
      }
      if (badges.childElementCount) pay.appendChild(badges);
      target.appendChild(pay);
    });
  }

  function renderTasks(container, section, dashboard) {
    renderSection(container, section, 'No pending tasks.', function (target, items) {
      const list = element('ul', 'dash-list');
      items.forEach(function (item) {
        if (!item || typeof item !== 'object') return;
        const row = listItem(item.title || 'Task', formatDateTime(item.reminderAt));
        if (isPresent(item.status)) {
          const badge = statusBadge(item.status);
          row.querySelector('.dash-row').appendChild(badge);
        }
        list.appendChild(row);
      });
      if (list.childElementCount) target.appendChild(list);
    });

    const reminders = dashboard && dashboard.reminders;
    if (reminders && reminders.status === 'error') {
      renderMessage(container, 'dash-error', reminders.message || 'Unable to load reminders.');
      return;
    }

    const reminderItems = reminders && Array.isArray(reminders.items) ? reminders.items : [];
    if (reminderItems.length === 0) return;

    container.appendChild(element('h4', 'dash-subhead', 'Upcoming reminders'));
    const reminderList = element('ul', 'dash-list');
    reminderItems.forEach(function (item) {
      if (!item || typeof item !== 'object') return;
      const row = listItem(item.title || 'Reminder', formatDateTime(item.reminderAt));
      if (isPresent(item.description)) {
        row.querySelector('.dash-row__copy')
          .appendChild(element('div', 'dash-row__meta', item.description));
      }
      reminderList.appendChild(row);
    });
    if (reminderList.childElementCount) container.appendChild(reminderList);
  }

  function renderHolidays(container, section) {
    renderNamedList(container, section, 'No upcoming holidays.', function (item) {
      return { title: item.name, meta: item.dateLabel };
    });
  }

  function renderPeople(container, section, emptyMessage) {
    renderNamedList(container, section, emptyMessage, function (item) {
      return { title: item.name, meta: item.dateLabel };
    });
  }

  function renderEvents(container, section) {
    renderNamedList(container, section, 'No upcoming events.', function (item) {
      return { title: item.title, meta: item.dateLabel };
    });
  }

  function renderAnnouncements(container, section) {
    renderSection(container, section, 'No active announcements.', function (target, items) {
      const list = element('ul', 'dash-list');
      items.forEach(function (item) {
        if (!item || typeof item !== 'object') return;
        const li = element('li', 'dash-list__item');
        li.appendChild(element('div', 'dash-row__title', item.title || 'Announcement'));
        if (isPresent(item.message)) {
          li.appendChild(element('p', 'dash-row__message', item.message));
        }
        list.appendChild(li);
      });
      if (list.childElementCount) target.appendChild(list);
    });
  }

  function renderNamedList(container, section, emptyMessage, getValues) {
    renderSection(container, section, emptyMessage, function (target, items) {
      const list = element('ul', 'dash-list');
      items.forEach(function (item) {
        if (!item || typeof item !== 'object') return;
        const values = getValues(item);
        list.appendChild(listItem(values.title || '—', values.meta));
      });
      if (list.childElementCount) target.appendChild(list);
    });
  }

  function listItem(title, meta) {
    const item = element('li', 'dash-list__item');
    const row = element('div', 'dash-row');
    const copy = element('div', 'dash-row__copy');
    copy.appendChild(element('div', 'dash-row__title', title));
    if (isPresent(meta)) copy.appendChild(element('div', 'dash-row__meta', meta));
    row.appendChild(copy);
    item.appendChild(row);
    return item;
  }

  function renderCardError(container, message, retryable) {
    if (!container) return;
    container.replaceChildren();
    container.setAttribute('aria-busy', 'false');
    renderMessage(container, 'dash-error', message || 'Unable to load this card.');
    if (retryable) {
      const button = element('button', 'btn btn-sm btn-outline-primary dash-retry',
        'Retry loading dashboard');
      button.type = 'button';
      button.dataset.dashboardRetry = 'true';
      container.appendChild(button);
    }
  }

  function renderMessage(container, className, message) {
    container.appendChild(element('p', className, message));
  }

  function statusBadge(status) {
    const text = String(status);
    const normalized = text.toLowerCase();
    let color = 'slate';
    if (['done', 'completed', 'credited', 'approved'].includes(normalized)) color = 'green';
    else if (['pending', 'in progress', 'processing', 'not credited'].includes(normalized)) color = 'amber';
    else if (['overdue', 'rejected', 'failed', 'cancelled'].includes(normalized)) color = 'red';
    else if (['open', 'todo', 'to do'].includes(normalized)) color = 'blue';
    return element('span', `dash-badge dash-badge--${color}`, text);
  }

  function element(tagName, className, text) {
    const node = document.createElement(tagName);
    if (className) node.className = className;
    if (isPresent(text)) node.textContent = String(text);
    return node;
  }

  function setText(node, value) {
    if (node) node.textContent = value == null ? '' : String(value);
  }

  function isPresent(value) {
    return value !== null && value !== undefined && value !== '';
  }

  function formatNumber(value) {
    const number = Number(value);
    return Number.isFinite(number) ? new Intl.NumberFormat().format(number) : '—';
  }

  function formatDate(value) {
    if (!isPresent(value)) return '';
    const date = new Date(`${value}T00:00:00`);
    return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleDateString();
  }

  function formatDateTime(value) {
    if (!isPresent(value)) return '';
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
  }

  function setDashboardDate() {
    setText(document.getElementById('dashboardToday'), new Date().toLocaleDateString(undefined, {
      weekday: 'long',
      year: 'numeric',
      month: 'long',
      day: 'numeric'
    }));
  }

  async function loadEmployeeProfile(id) {
    const container = document.getElementById('employeeProfileContainer');
    if (!container || !id) return;

    try {
      const response = await fetch(`${contextPath}/api/employees/${encodeURIComponent(id)}`, {
        credentials: 'same-origin',
        headers: { Accept: 'application/json' }
      });
      if (!response.ok) throw new Error('Failed to load employee details.');
      const employee = await response.json();
      container.replaceChildren();

      const row = element('div', 'row');
      const profile = element('div', 'col-md-4');
      const profileCard = element('div', 'card p-3 shadow-sm');
      profileCard.appendChild(element('h5', 'mb-2', 'Profile'));
      [
        ['Name', employee.fullName],
        ['Email', employee.email],
        ['Phone', employee.phone],
        ['Status', employee.status]
      ].forEach(function (field) {
        const paragraph = element('p');
        paragraph.appendChild(element('strong', '', `${field[0]}: `));
        paragraph.appendChild(document.createTextNode(isPresent(field[1]) ? String(field[1]) : '—'));
        profileCard.appendChild(paragraph);
      });
      profile.appendChild(profileCard);

      const organisation = element('div', 'col-md-8');
      const organisationCard = element('div', 'card p-3 shadow-sm');
      organisationCard.appendChild(element('h5', 'mb-3', 'Organisation Info'));
      [
        ['Organisation', employee.organisation],
        ['Department', employee.department],
        ['Designation', employee.designation]
      ].forEach(function (field) {
        const paragraph = element('p');
        paragraph.appendChild(element('strong', '', `${field[0]}: `));
        paragraph.appendChild(document.createTextNode(isPresent(field[1]) ? String(field[1]) : '—'));
        organisationCard.appendChild(paragraph);
      });
      organisationCard.appendChild(element('hr'));
      const profileLink = element('a', 'btn btn-primary', 'View Detailed Profile');
      profileLink.href = `${contextPath}/employee/profile`;
      organisationCard.appendChild(profileLink);
      organisation.appendChild(organisationCard);
      row.append(profile, organisation);
      container.appendChild(row);
    } catch (error) {
      container.replaceChildren(element('div', 'alert alert-danger', error.message));
    }
  }

  function initializeEmailComposer() {
    const $composer = $('#employeeEmailComposer');
    if (!$composer.length) return;

    function emailDraft() {
      const recipientInput = $('#emailComposerRecipient')[0];
      const recipient = recipientInput.value.trim();
      recipientInput.setCustomValidity('');
      if (!recipient) recipientInput.setCustomValidity('Enter a recipient email address.');
      if (!$composer[0].reportValidity()) return null;
      return {
        recipient,
        subject: $('#emailComposerSubject').val() || '',
        message: $('#emailComposerMessage').val() || ''
      };
    }

    function encodedDraft(draft) {
      return {
        recipient: encodeURIComponent(draft.recipient),
        subject: encodeURIComponent(draft.subject),
        message: encodeURIComponent(draft.message)
      };
    }

    $('#openDeviceEmail').off('.employeeDashboard').on('click.employeeDashboard', function () {
      const draft = emailDraft();
      if (!draft) return;
      const encoded = encodedDraft(draft);
      const link = document.createElement('a');
      link.href = `mailto:${encoded.recipient}?subject=${encoded.subject}&body=${encoded.message}`;
      link.hidden = true;
      document.body.appendChild(link);
      link.click();
      link.remove();
      $('#emailComposerStatus').text(
        'Your device email app should open with this draft. Nothing is sent by SellsHRMS.');
      $('#emailGmailFallback').addClass('d-none');
    });

    $('#openGmail').off('.employeeDashboard').on('click.employeeDashboard', function () {
      const draft = emailDraft();
      if (!draft) return;
      const encoded = encodedDraft(draft);
      const gmailUrl = `https://mail.google.com/mail/?view=cm&fs=1&to=${encoded.recipient}&su=${encoded.subject}&body=${encoded.message}`;
      $('#emailGmailFallback').attr('href', gmailUrl).removeClass('d-none');
      const link = document.createElement('a');
      link.href = gmailUrl;
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
      link.hidden = true;
      document.body.appendChild(link);
      link.click();
      link.remove();
      $('#emailComposerStatus').text(
        'Gmail was requested in a new tab. It may require sign-in; use the link below if it did not open.');
    });

    $('#cancelEmailComposer').off('.employeeDashboard').on('click.employeeDashboard', function () {
      $composer[0].reset();
      $('#emailComposerRecipient')[0].setCustomValidity('');
      $('#emailComposerStatus').empty();
      $('#emailGmailFallback').addClass('d-none').removeAttr('href');
      $composer.closest('details').prop('open', false).find('summary').trigger('focus');
    });
  }
});
