
/**
 * Sellspark HRMS — Public Organisation Onboarding
 *
 * Existing API contracts preserved:
 * GET  /api/public/prefix/{prefix}
 * POST /api/public/upload-logo
 * POST /api/public/onboard
 */
$(document).ready(function () {
    'use strict';

    var prefixTimer = null;
    var prefixRequest = null;
    var prefixRequestVersion = 0;
    var prefixCheckState = 'idle';
    var isSubmitting = false;
    var toastTimer = null;

    $('#currentYear').text(new Date().getFullYear());

    // -------------------------------------------------------
    // PREFIX PREVIEW AND AVAILABILITY
    // -------------------------------------------------------

    $('#prefix').on('input', function () {
        var value = $(this).val().toUpperCase().replace(/[^A-Z0-9]/g, '');
        $(this).val(value);

        $('#prefixExample').text(value ? value + '001' : 'ACME001');
        $('#prefixStatus').removeClass('available taken').text('');

        $(this).removeClass('is-invalid');

        prefixCheckState = 'idle';
        prefixRequestVersion++;

        if (prefixRequest) {
            prefixRequest.abort();
            prefixRequest = null;
        }

        clearTimeout(prefixTimer);

        if (value.length < 2) {
            return;
        }

        $('#prefixStatus').text('Checking...');

        prefixTimer = setTimeout(function () {
            checkPrefixAvailability(value, false);
        }, 500);
    });

    $('#prefix').on('blur', function () {
        var value = $.trim($(this).val()).toUpperCase();

        if (value.length >= 2 && prefixCheckState !== 'taken') {
            clearTimeout(prefixTimer);
            checkPrefixAvailability(value, false);
        }
    });

    function checkPrefixAvailability(value, showFeedback) {
        value = $.trim(value).toUpperCase();

        if (value.length < 2 || value.length > 6) {
            prefixCheckState = 'invalid';
            return $.Deferred().reject().promise();
        }

        if (prefixRequest) {
            prefixRequest.abort();
        }

        var requestVersion = ++prefixRequestVersion;
        prefixCheckState = 'checking';

        $('#prefixStatus')
            .removeClass('available taken')
            .text('Checking...');

        prefixRequest = $.ajax({
            url: '/api/public/prefix/' + encodeURIComponent(value),
            method: 'GET',
            dataType: 'json'
        });

        return prefixRequest.then(function (exists) {
            // Ignore responses belonging to an older input value.
            if (requestVersion !== prefixRequestVersion ||
                value !== $.trim($('#prefix').val()).toUpperCase()) {
                return;
            }

            if (exists === true) {
                prefixCheckState = 'taken';
                $('#prefix').addClass('is-invalid');
                $('#prefixStatus')
                    .removeClass('available')
                    .addClass('taken')
                    .text('Already in use');
                
                if (showFeedback) {
                    showToast('error', 'This employee code prefix is already taken.');
                }
            } else {
                prefixCheckState = 'available';
                $('#prefix').removeClass('is-invalid');
                $('#prefixStatus')
                    .removeClass('taken')
                    .addClass('available')
                    .text('Available');
            }

            return exists;
        }).fail(function (xhr, status) {
            if (status === 'abort' || requestVersion !== prefixRequestVersion) {
                return;
            }

            prefixCheckState = 'unknown';
            $('#prefixStatus')
                .removeClass('available taken')
                .text('Could not verify');

            if (showFeedback) {
                showToast('error', 'Unable to verify the employee code prefix. Please try again.');
            }
        });
    }

    // -------------------------------------------------------
    // PASSWORD STRENGTH
    // -------------------------------------------------------

    $('#adminPassword').on('input', function () {
        var password = $(this).val();
        var score = 0;

        if (password.length >= 8) score++;
        if (/[A-Z]/.test(password)) score++;
        if (/[0-9]/.test(password)) score++;
        if (/[^A-Za-z0-9]/.test(password)) score++;

        var levels = [
            { label: 'Use at least 8 characters.', color: '#dc3545' },
            { label: 'Very weak password', color: '#dc3545' },
            { label: 'Fair password', color: '#d99119' },
            { label: 'Good password', color: '#1769d2' },
            { label: 'Strong password', color: '#16845b' }
        ];

        var percentage = password.length === 0 ? 0 : (score / 4) * 100;
        var level = levels[score];

        $('#pwFill').css({
            width: percentage + '%',
            backgroundColor: level.color
        });

        $('#pwHint').text(level.label);

        validatePasswordConfirmation();
    });

    $('#confirmPassword').on('input', validatePasswordConfirmation);

    function validatePasswordConfirmation() {
        var password = $('#adminPassword').val();
        var confirmation = $('#confirmPassword').val();
        var $hint = $('#confirmPasswordHint');
        var $input = $('#confirmPassword');

        $input.removeClass('is-invalid is-valid');

        if (!confirmation) {
            $hint.text('Re-enter the password to confirm it.')
                .css('color', '');
            return false;
        }

        if (password === confirmation) {
            $input.addClass('is-valid');
            $hint.text('Passwords match.')
                .css('color', '#16845b');
            return true;
        }

        $input.addClass('is-invalid');
        $hint.text('Passwords do not match.')
            .css('color', '#dc3545');

        return false;
    }

    // Show / hide password controls.
    $('.password-toggle').on('click', function () {
        var targetId = $(this).attr('data-password-target');
        var $input = $('#' + targetId);
        var isPassword = $input.attr('type') === 'password';

        $input.attr('type', isPassword ? 'text' : 'password');

        $(this)
            .attr('aria-pressed', String(isPassword))
            .attr('aria-label', isPassword ? 'Hide password' : 'Show password')
            .find('i')
            .toggleClass('fa-eye', !isPassword)
            .toggleClass('fa-eye-slash', isPassword);
    });

    // -------------------------------------------------------
    // LOGO UPLOAD
    // -------------------------------------------------------

    $('#logoFile').on('change', function () {
        var file = this.files && this.files[0];

        if (!file) {
            return;
        }

        var allowedTypes = [
            'image/png',
            'image/jpeg',
            'image/webp',
            'image/svg+xml'
        ];

        if (allowedTypes.indexOf(file.type) === -1) {
            $(this).val('');
            showToast('error', 'Please select a PNG, JPG, WEBP or SVG image.');
            return;
        }

        var formData = new FormData();
        formData.append('file', file);

        var $input = $(this);
        $input.prop('disabled', true);

        $.ajax({
            url: '/api/public/upload-logo',
            method: 'POST',
            data: formData,
            processData: false,
            contentType: false,

            success: function (response) {
                if (!response || !response.url) {
                    showToast('error', 'Logo upload completed, but no image URL was returned.');
                    return;
                }

                $('#logoUrl').val(response.url);
                $('#logoPreview').attr('src', response.url);
                $('#logoPreviewWrap').addClass('visible');

                showToast('success', 'Organisation logo uploaded successfully.');
            },

            error: function (xhr) {
                $input.val('');

                var message = getAjaxErrorMessage(
                    xhr,
                    'Failed to upload logo. Please try again.'
                );

                showToast('error', message);
            },

            complete: function () {
                $input.prop('disabled', false);
            }
        });
    });

    // -------------------------------------------------------
    // FORM SUBMISSION
    // -------------------------------------------------------

    $('#onboardForm').on('submit', function (event) {
        event.preventDefault();

        if (isSubmitting) {
            return;
        }

        var form = this;

        if (!form.checkValidity()) {
            form.reportValidity();
            return;
        }

        var values = {
            orgName: $.trim($('#orgName').val()),
            prefix: $.trim($('#prefix').val()).toUpperCase(),
            domain: $.trim($('#orgDomain').val()),
            timeZone: $('#orgTimeZone').val(),
            contactEmail: $.trim($('#orgEmail').val()),
            contactPhone: $.trim($('#orgPhone').val()),
            adminFullName: $.trim($('#adminFullName').val()),
            adminEmail: $.trim($('#adminEmail').val()),
            adminPassword: $('#adminPassword').val(),
            confirmPassword: $('#confirmPassword').val()
        };

        // Required fields.
        if (!values.orgName ||
            !values.prefix ||
            !values.domain ||
            !values.timeZone ||
            !values.contactEmail ||
            !values.adminFullName ||
            !values.adminEmail ||
            !values.adminPassword) {
            showToast('error', 'Please complete all required fields.');
            return;
        }

        // Prefix validation.
        if (!/^[A-Z0-9]{2,6}$/.test(values.prefix)) {
            showToast('error', 'Employee code prefix must contain 2-6 letters or numbers.');
            $('#prefix').trigger('focus');
            return;
        }

        // Password validation.
        if (values.adminPassword.length < 8) {
            showToast('error', 'Password must be at least 8 characters.');
            $('#adminPassword').trigger('focus');
            return;
        }

        if (values.adminPassword !== values.confirmPassword) {
            showToast('error', 'Passwords do not match.');
            $('#confirmPassword').trigger('focus');
            return;
        }

        // Check prefix again at submission time to avoid relying
        // on an old or incomplete debounced availability response.
        setLoading(true);

        checkPrefixAvailability(values.prefix, true)
            .done(function (exists) {
                if (exists === true) {
                    setLoading(false);
                    showToast('error', 'Please choose a different employee code prefix.');
                    $('#prefix').trigger('focus');
                    return;
                }

                if (prefixCheckState !== 'available') {
                    setLoading(false);
                    showToast('error', 'Could not verify the employee code prefix. Please try again.');
                    return;
                }

                submitOnboarding(values);
            })
            .fail(function () {
                setLoading(false);
                showToast('error', 'Unable to verify the employee code prefix. Please try again.');
            });
    });

    function submitOnboarding(values) {
        var payload = {
            name: values.orgName,
            prefix: values.prefix,
            padding: 3,
            domain: values.domain,
            timeZone: values.timeZone,
            contactEmail: values.contactEmail,
            contactPhone: values.contactPhone,
            adminFullName: values.adminFullName,
            adminEmail: values.adminEmail,
            adminPassword: values.adminPassword,
            logoUrl: $('#logoUrl').val()
        };

        $.ajax({
            url: '/api/public/onboard',
            method: 'POST',
            contentType: 'application/json',
            data: JSON.stringify(payload),

            success: function () {
                showToast(
                    'success',
                    'Organisation created successfully! Redirecting to login...'
                );

                // Keep the button disabled while redirecting.
                setTimeout(function () {
                    window.location.href = '/login?onboarded=true';
                }, 1800);
            },

            error: function (xhr) {
                setLoading(false);

                showToast(
                    'error',
                    getAjaxErrorMessage(xhr, 'Something went wrong. Please try again.')
                );
            }
        });
    }

    // -------------------------------------------------------
    // UI HELPERS
    // -------------------------------------------------------

    function setLoading(loading) {
        isSubmitting = loading;

        var $button = $('#onboardBtn');

        $button.prop('disabled', loading);
        $button.find('.btn-text').toggle(!loading);
        $button.find('.btn-loader')
            .css('display', loading ? 'flex' : 'none');
    }

    function showToast(type, message) {
        clearTimeout(toastTimer);
        $('.onboard-toast').remove();

        var iconClass = type === 'success'
            ? 'fa-check-circle'
            : 'fa-exclamation-circle';

        // Use text(), not HTML interpolation, for server messages.
        var $toast = $('<div>', {
            class: 'onboard-toast ' + (type === 'success' ? 'success' : 'error'),
            role: 'status',
            'aria-live': 'polite'
        });

        $('<i>', {
            class: 'fas ' + iconClass,
            'aria-hidden': 'true'
        }).appendTo($toast);

        $('<span>').text(message).appendTo($toast);

        $('body').append($toast);

        toastTimer = setTimeout(function () {
            $toast.fadeOut(250, function () {
                $(this).remove();
            });
        }, 4500);
    }

    function getAjaxErrorMessage(xhr, fallback) {
        if (xhr && xhr.responseJSON) {
            return xhr.responseJSON.message ||
                xhr.responseJSON.error ||
                fallback;
        }

        return fallback;
    }
});
