$(document).ready(function () {
  const orgId = window.APP?.ORG_ID || $('#globalOrgId').val();
  let policyData = null;

  const $form = $('#organisationPolicyForm');
  const $saveBtn = $('#savePolicyBtn');
  const $editBtn = $('#editPolicyBtn');
  const $cancelBtn = $('#cancelEditBtn');
  const $createBtn = $('#createPolicyBtn');
  const $alert = $('#noPolicyAlert');
  const $otpSwitch = $('#otpLoginEnabled');
  const $saveOtpBtn = $('#saveOtpLoginBtn');
  const $otpSmtpStatus = $('#otpSmtpStatus');
  const $otpSmtpSettingsLink = $('#otpSmtpSettingsLink');
  let smtpStatus = 'unknown';
  let otpPolicyLoaded = false;
  let otpSaveInProgress = false;
  let smtpStatusRequest = null;

  loadOrganisationPolicy();
  loadSmtpStatus();

  function loadOrganisationPolicy() {
    $.ajax({
      url: `/api/organisation/${orgId}/policy`,
      method: 'GET',
      success: function (data) {
        if (!data || !data.id) {
          policyData = { otpLoginEnabled: false };
          otpPolicyLoaded = true;
          showNoPolicyState();
          updateOtpControls();
          return;
        }
        policyData = data;
        otpPolicyLoaded = true;
        fillForm(data);
        setPolicyEditMode(false);
        $alert.addClass('d-none');
        updateOtpControls();
      },
      error: function () {
        otpPolicyLoaded = false;
        showNoPolicyState();
        updateOtpControls();
      }
    });
  }

  function fillForm(d) {
    $('#policyId').val(d.id);
    $otpSwitch.prop('checked', Boolean(d.otpLoginEnabled));

    $('#financialYearStartMonth').val(d.financialYearStartMonth);
    $('#financialYearStartDay').val(d.financialYearStartDay);
    $('#leaveYearStartMonth').val(d.leaveYearStartMonth);
    $('#leaveYearStartDay').val(d.leaveYearStartDay);

    $('#officeStartTime').val(d.officeStart);
    $('#officeClosedTime').val(d.officeClosed);
    $('#standardDailyHours').val(d.standardDailyHours);
    $('#weeklyHours').val(d.weeklyHours);
    $('#minMonthlyHours').val(d.minMonthlyHours ?? d.monthlyHours);

    setWeekOffDays(d.weekOffDays);

    $('#autoPunchOutTime').val(d.autoPunchOutTime);
    $('#lateGraceMinutes').val(d.lateGraceMinutes);
    $('#earlyOutGraceMinutes').val(d.earlyOutGraceMinutes);

    $('#overtimeAllowed').prop('checked', Boolean(d.overtimeAllowed));
    $('#overtimeMultiplier').val(d.overtimeAllowed ? (d.overtimeMultiplier ?? '') : '');
    $('#carryForwardEnabled').prop('checked', Boolean(d.carryForwardEnabled));
    $('#encashmentEnabled').prop('checked', Boolean(d.encashmentEnabled));

    $('#salaryCycleStartDay').val(d.salaryCycleStartDay);
    $('#payslipGenerationOffsetDays').val(d.payslipGenerationOffsetDays);
    $('#additionalNotes').val(d.additionalNotes || '');

    const time = d.updatedAt || d.createdAt;
    if (time) {
      $('#lastUpdatedTime').text(new Date(time).toLocaleString());
      $('#lastUpdatedInfo').show();
    } else {
      $('#lastUpdatedInfo').hide();
    }
  }

  function setPolicyEditMode(isEditing) {
    $form.toggleClass('form-disabled-mode', !isEditing);
    $form.find('input, select, textarea').prop('disabled', !isEditing);

    $saveBtn.toggleClass('d-none', !isEditing);
    $cancelBtn.toggleClass('d-none', !isEditing);

    const hasExistingPolicy = Boolean(policyData && policyData.id);
    $editBtn.toggleClass('d-none', isEditing || !hasExistingPolicy);

    if (isEditing) {
      handleOvertimeChange();
    }
  }

  function showNoPolicyState() {
    $alert.removeClass('d-none');
    setPolicyEditMode(false);
    $editBtn.addClass('d-none');
    $saveBtn.addClass('d-none');
    $cancelBtn.addClass('d-none');
  }

  function loadSmtpStatus() {
    if (smtpStatusRequest) return smtpStatusRequest;

    const app = window.APP || {};
    if (app.CONTEXT_PATH == null || app.ORG_ID == null) {
      setSmtpStatus('unknown');
      return null;
    }

    smtpStatusRequest = $.ajax({
      url: `${app.CONTEXT_PATH}/api/notifications/email-config/org/${app.ORG_ID}`,
      method: 'GET',
      headers: { 'X-Org-Id': app.ORG_ID }
    }).done(function (response) {
      if (response?.success === true && response.data?.isActive === true) {
        setSmtpStatus('active');
      } else if (response?.success === true && response.data?.isActive === false) {
        setSmtpStatus('unavailable');
      } else if (response?.success === false
        && response.message === 'No SMTP Configuration Found.') {
        setSmtpStatus('unavailable');
      } else {
        setSmtpStatus('unknown');
      }
    }).fail(function () {
      setSmtpStatus('unknown');
    });

    return smtpStatusRequest;
  }

  function setSmtpStatus(status) {
    smtpStatus = status;
    $otpSmtpStatus.removeClass('text-muted text-success text-danger text-warning');
    $otpSmtpSettingsLink.addClass('d-none');

    if (status === 'active') {
      $otpSmtpStatus
        .addClass('text-success')
        .text('Organisation SMTP is active and will be used to deliver login verification codes.');
    } else if (status === 'unavailable') {
      $otpSmtpStatus
        .addClass('text-warning')
        .text('Configure and activate your organisation SMTP settings before enabling OTP login.');
      $otpSmtpSettingsLink.removeClass('d-none');
    } else {
      $otpSmtpStatus
        .addClass('text-danger')
        .text('Unable to verify organisation SMTP status. OTP login cannot be enabled until status is confirmed.');
      $otpSmtpSettingsLink.removeClass('d-none');
    }

    updateOtpControls();
  }

  function updateOtpControls() {
    const savedEnabled = Boolean(policyData && policyData.otpLoginEnabled);
    $otpSwitch.prop('disabled',
      !otpPolicyLoaded || (smtpStatus !== 'active' && !savedEnabled));
    $saveOtpBtn.prop('disabled', !otpPolicyLoaded || otpSaveInProgress);
  }

  $otpSwitch.on('change', function () {
    const alreadyEnabled = Boolean(policyData && policyData.otpLoginEnabled);
    if ($(this).is(':checked') && smtpStatus !== 'active' && !alreadyEnabled) {
      $(this).prop('checked', false);
      showToast('warning',
        'Configure and activate your organisation SMTP settings before enabling OTP login.');
    }
  });

  // Standalone Email OTP Login save handler (independent of main policy form)
  $saveOtpBtn.on('click', function () {
    if (!otpPolicyLoaded || otpSaveInProgress) return;
    const enabled = $otpSwitch.is(':checked');
    const previouslyEnabled = Boolean(policyData && policyData.otpLoginEnabled);
    if (enabled && !previouslyEnabled && smtpStatus !== 'active') {
      showToast('warning',
        'Configure and activate your organisation SMTP settings before enabling OTP login.');
      return;
    }
    otpSaveInProgress = true;
    updateOtpControls();

    $.ajax({
      url: '/api/organisation/policy/otp-login',
      method: 'PUT',
      contentType: 'application/json',
      data: JSON.stringify({ otpLoginEnabled: enabled }),
      success: function (data) {
        if (!data || typeof data.otpLoginEnabled !== 'boolean') {
          $otpSwitch.prop('checked', previouslyEnabled);
          showToast('error', 'The server returned an invalid OTP policy response.');
          return;
        }
        const finalState = data.otpLoginEnabled;
        $otpSwitch.prop('checked', finalState);
        if (policyData) {
          policyData.otpLoginEnabled = finalState;
        }
        showToast(
          'success',
          finalState ? 'Email OTP login enabled.' : 'Email OTP login disabled.'
        );
      },
      error: function (xhr) {
        $otpSwitch.prop('checked', previouslyEnabled);
        if (xhr.responseJSON?.errorCode === 'OTP_LOGIN_SMTP_REQUIRED') {
          setSmtpStatus('unavailable');
        }
        showToast(
          'error',
          xhr?.responseJSON?.message || 'Failed to save the OTP login setting.'
        );
      },
      complete: function () {
        otpSaveInProgress = false;
        updateOtpControls();
      }
    });
  });

  $('#overtimeAllowed').on('change', handleOvertimeChange);

  function handleOvertimeChange() {
    const isEditing = !$form.hasClass('form-disabled-mode');
    const isChecked = $('#overtimeAllowed').is(':checked');
    $('#overtimeMultiplier').prop('disabled', !isEditing || !isChecked);
    if (!isChecked) {
      $('#overtimeMultiplier').val('');
    }
  }

  $editBtn.on('click', function () {
    setPolicyEditMode(true);
  });

  $cancelBtn.on('click', function () {
    if (policyData && policyData.id) {
      fillForm(policyData);
      setPolicyEditMode(false);
    } else {
      $form[0].reset();
      showNoPolicyState();
    }
  });

  $createBtn.on('click', function () {
    $alert.addClass('d-none');
    $form[0].reset();
    policyData = {};
    setPolicyEditMode(true);
  });

  $form.on('submit', function (e) {
    e.preventDefault();
    if (!validatePolicy()) return;

    Swal.fire({
      title: 'Update Policy?',
      text: 'Updating this policy will affect payroll, attendance, and leave calculations. Proceed?',
      icon: 'warning',
      showCancelButton: true,
      confirmButtonColor: '#0f172a',
      cancelButtonColor: '#94a3b8',
      confirmButtonText: 'Yes, save policy',
      cancelButtonText: 'Cancel'
    }).then((result) => {
      if (result.isConfirmed) {
        savePolicy();
      }
    });
  });

  function savePolicy() {
    const overtimeAllowed = $('#overtimeAllowed').is(':checked');
    const multiplierRaw = $('#overtimeMultiplier').val();

    const updated = {
      ...policyData,
      financialYearStartMonth: parseInt($('#financialYearStartMonth').val(), 10),
      financialYearStartDay: parseInt($('#financialYearStartDay').val(), 10),
      leaveYearStartMonth: parseInt($('#leaveYearStartMonth').val(), 10),
      leaveYearStartDay: parseInt($('#leaveYearStartDay').val(), 10),
      officeStart: $('#officeStartTime').val(),
      officeClosed: $('#officeClosedTime').val(),
      standardDailyHours: parseFloat($('#standardDailyHours').val()),
      weeklyHours: parseFloat($('#weeklyHours').val()),
      minMonthlyHours: parseFloat($('#minMonthlyHours').val()),
      monthlyHours: parseFloat($('#minMonthlyHours').val()),
      autoPunchOutTime: $('#autoPunchOutTime').val(),
      weekOffDays: getWeekOffDays(),
      lateGraceMinutes: parseInt($('#lateGraceMinutes').val(), 10),
      earlyOutGraceMinutes: parseInt($('#earlyOutGraceMinutes').val(), 10),
      overtimeAllowed: overtimeAllowed,
      overtimeMultiplier: overtimeAllowed && multiplierRaw !== '' ? parseFloat(multiplierRaw) : null,
      carryForwardEnabled: $('#carryForwardEnabled').is(':checked'),
      encashmentEnabled: $('#encashmentEnabled').is(':checked'),
      salaryCycleStartDay: parseInt($('#salaryCycleStartDay').val(), 10),
      payslipGenerationOffsetDays: parseInt($('#payslipGenerationOffsetDays').val(), 10),
      additionalNotes: $('#additionalNotes').val()
    };

    const isNew = !policyData || !policyData.id;
    const method = isNew ? 'POST' : 'PUT';
    const url = isNew
      ? `/api/organisation/${orgId}/policy/create`
      : `/api/organisation/${orgId}/policy/${policyData.id}/update`;

    $saveBtn.prop('disabled', true);

    $.ajax({
      url,
      method,
      contentType: 'application/json',
      data: JSON.stringify(updated),
      success: function () {
        showToast('success', isNew ? 'Policy created successfully!' : 'Policy updated successfully!');
        loadOrganisationPolicy();
      },
      error: function (xhr) {
        showToast('error', xhr?.responseJSON?.message || 'Failed to save organisation policy.');
      },
      complete: function () {
        $saveBtn.prop('disabled', false);
      }
    });
  }

  function setWeekOffDays(days) {
    $('.week-off-checkbox').prop('checked', false);
    if (!Array.isArray(days)) return;
    days.forEach(day => {
      const val = day?.toUpperCase();
      $(`.week-off-checkbox[value="${val}"]`).prop('checked', true);
    });
  }

  function getWeekOffDays() {
    return Array.from($('.week-off-checkbox:checked')).map(cb => cb.value.toUpperCase());
  }

  function validatePolicy() {
    const start = $('#officeStartTime').val();
    const end = $('#officeClosedTime').val();
    const autoOut = $('#autoPunchOutTime').val();

    if (!start || !end) {
      showToast('error', 'Office timings are required');
      return false;
    }

    if (start >= end) {
      showToast('error', 'Office close must be after start time');
      return false;
    }

    if (autoOut && autoOut < end) {
      showToast('error', 'Auto punch-out must be after office closing');
      return false;
    }

    const weekOff = getWeekOffDays();
    if (!weekOff || weekOff.length === 0) {
      showToast('error', 'Select at least one week off day');
      return false;
    }

    return true;
  }
});