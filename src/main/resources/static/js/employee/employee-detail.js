(function () {
    "use strict";

    $(function () {
        // If Org Admin viewing another employee, use the employeeId from hidden field in page
        const employeeId = $('#employeeId').val() || window.APP.EMPLOYEE_ID || $('#globalEmployeeId').val();
        console.log("Resolved Employee ID:", employeeId);

        if (!employeeId) {
            showToast('error', 'Employee ID not found');
            return;
        }

        // Load employee details
        loadEmployeeDetails();
        
        // Load documents and bank details when tabs are clicked
        $('#documents-tab').on('click', function() {
            loadDocuments();
        });

        $('#bank-tab').on('click', function() {
            loadBankDetails();
        });

        // Upload document form
        $('#uploadDocForm').on('submit', function(e) {
            e.preventDefault();
            uploadDocument();
        });

        // Add bank form
        $('#addBankForm').on('submit', function(e) {
            e.preventDefault();
            addBankAccount();
        });

        // Profile photo upload (button only exists on the self-service profile page)
        $('#btnUploadPhoto').on('click', function() {
            $('#photoFile').trigger('click');
        });

        $('#photoFile').on('change', function() {
            const file = this.files && this.files[0];
            if (file) {
                uploadProfilePhoto(file);
            }
        });

        function uploadProfilePhoto(file) {
            if (!/^image\/(jpeg|png)$/.test(file.type)) {
                showToast('error', 'Only JPG and PNG images are allowed');
                return;
            }
            const formData = new FormData();
            formData.append('photo', file);
            const $button = $('#btnUploadPhoto').prop('disabled', true);
            $.ajax({
                url: '/api/employees/me/photo',
                method: 'POST',
                data: formData,
                processData: false,
                contentType: false,
                success: function(data) {
                    $('#employeePhoto').attr('src', data.photoUrl + '?v=' + Date.now());
                    showToast('success', 'Profile photo updated');
                },
                error: function(xhr) {
                    const message = xhr.responseJSON && (xhr.responseJSON.message || xhr.responseJSON.error);
                    showToast('error', message || 'Could not update profile photo');
                },
                complete: function() {
                    $button.prop('disabled', false);
                    $('#photoFile').val('');
                }
            });
        }

        // History Back Button
        $('#btnBack').on('click', function(e) {
            e.preventDefault();
            if (window.history.length > 1 && document.referrer.includes(window.location.host)) {
                window.history.back();
            } else {
                window.location.href = '/org/employees';
            }
        });

        // Load employee details
        function loadEmployeeDetails() {
            $.ajax({
                url: `/api/employees/${employeeId}`,
                method: 'GET',
                success: function(data) {
                    populateEmployeeDetails(data);
                    $('#loadingState').hide();
                    $('#employeeContent').show();
                },
                error: function(xhr) {
                    $('#loadingState').html(`
                        <div class="alert alert-danger rounded-4 border-0 shadow-sm">
                            <i class="fas fa-exclamation-triangle me-2"></i>
                            Failed to load employee details
                        </div>
                    `);
                }
            });
        }

        // Populate employee details
        function populateEmployeeDetails(data) {

            // Basic info in header
            $('#employeeName').text(data.fullName);
            $('#employeeCode').text(data.employeeCode);
            $('#workEmail').text(data.workEmail || data.email);
            $('#phone').text(data.phone || 'N/A');
            $('#employeePhoto').attr('src', data.photoUrl || '/images/default-avatar.png');
            
            // Status badge
            const statusClass = getStatusClass(data.status);
            $('#statusBadge').removeClass().addClass('badge px-3 py-1 rounded-pill ' + statusClass).text(formatText(data.status));
            
            $('#department').text(data.department || 'N/A');
            $('#designation').text(data.designation || 'N/A');
            $('#employmentType').text(formatText(data.employmentType));

            // Personal info tab
            $('#firstName').text(data.firstName || '--');
            $('#lastName').text(data.lastName || '--');
            $('#dob').text(data.dob || '--');
            $('#gender').text(formatText(data.gender) || '--');
            $('#personalEmail').text(data.personalEmail || data.email);
            $('#alternatePhone').text(data.alternatePhone || '--');
            $('#fatherName').text(data.fatherName || '--');
            $('#nationality').text(data.nationality || '--');
            $('#maritalStatus').text(formatText(data.maritalStatus) || '--');
            $('#referenceName').text(data.referenceName || '--');
            $('#referencePhone').text(data.referencePhone || '--');
            $('#aadharNumber').text(data.aadharNumber || '--');
            $('#panNumber').text(data.panNumber || '--');
            $('#uanNumber').text(data.uanNumber || '--');

            // Address tab
            if (data.localAddress) {
                $('#localAddressContent').html(formatAddress(data.localAddress));
            }
            if (data.permanentAddress) {
                $('#permanentAddressContent').html(formatAddress(data.permanentAddress));
            }

            // Company info tab
            $('#empCode').text(data.employeeCode || '--');
            $('#dateOfJoining').text(data.dateOfJoining || '--');
            $('#dateOfExit').text(data.dateOfExit || '--');
            $('#empType').text(formatText(data.employmentType) || '--');
            $('#empStatus').text(formatText(data.status) || '--');
            $('#organisation').text(data.organisation || '--');
            $('#dept').text(data.department || '--');
            $('#desg').text(data.designation || '--');
            $('#reportingTo').text(data.reportingToName || '--');
            $('#shift').text(data.shift || '--');
            $('#role').text(data.role || '--');

            // Photo
            if (data.photoUrl) {
                $('#employeePhoto').attr('src', data.photoUrl);
            } else {
                $('#employeePhoto').attr('src', '${sessionScope.USER_PHOTO_URL != null ? sessionScope.USER_PHOTO_URL : "/static/images/default-avatar.png"}');
            }

            // Set employeeId for modals
            $('#bankEmployeeId').val(employeeId);
        }

        // Load documents
        function loadDocuments() {
            $('#documentsList').html('<p class="text-center text-muted py-4">Loading documents...</p>');
            
            $.ajax({
                url: `/api/employee/documents/${employeeId}`,
                method: 'GET',
                success: function(data) {
                    if (!data || data.length === 0) {
                        $('#documentsList').html('<p class="text-center text-muted py-4">No documents uploaded</p>');
                        return;
                    }

                    let html = '<div class="list-group list-group-flush gap-2">';
                    data.forEach(doc => {
                        const icon = getDocIcon(doc.documentType);
                        html += `
                            <div class="list-group-item bg-slate-50 border rounded-3 p-3 d-flex justify-content-between align-items-center">
                                <div class="d-flex align-items-center gap-3">
                                    <div class="icon-shape bg-white text-primary rounded-3 border shadow-sm p-3 d-flex align-items-center justify-content-center" style="width: 42px; height: 42px;">
                                        <i class="${icon}"></i>
                                    </div>
                                    <div>
                                        <strong class="text-slate-900 d-block">${formatText(doc.documentType)}</strong>
                                        <small class="text-muted">Uploaded: ${doc.uploadedAt || 'N/A'}</small>
                                    </div>
                                </div>
                                <div class="btn-group gap-1">
                                    ${doc.fileUrl ? `<a href="${doc.fileUrl}" target="_blank" class="btn btn-sm btn-outline-secondary rounded-pill px-3" title="Download">
                                        <i class="fas fa-download me-1"></i> Download
                                    </a>` : ''}
                                    ${doc.externalUrl ? `<a href="${doc.externalUrl}" target="_blank" class="btn btn-sm btn-outline-primary rounded-pill px-3" title="View External">
                                        <i class="fas fa-external-link-alt me-1"></i> View
                                    </a>` : ''}
                                    ${window.APP.hasAnyPermission('EMPLOYEE_EDIT', 'ORG_ADMIN') ? `
                                        <button class="btn btn-sm btn-outline-danger btn-delete-doc rounded-circle" style="width: 32px; height: 32px;" data-id="${doc.id}" title="Delete">
                                            <i class="fas fa-trash fa-xs"></i>
                                        </button>
                                    ` : ''}
                                </div>
                            </div>
                        `;
                    });
                    html += '</div>';

                    $('#documentsList').html(html);

                    // Attach delete handlers
                    $('.btn-delete-doc').on('click', function() {
                        const docId = $(this).data('id');
                        if (confirm('Are you sure you want to delete this document?')) {
                            deleteDocument(docId);
                        }
                    });
                },
                error: function() {
                    $('#documentsList').html('<p class="text-center text-danger py-4">Failed to load documents</p>');
                }
            });
        }

        // Upload document
        function uploadDocument() {
            const docType = $('#uploadDocForm select[name="documentType"]').val();
            const file = $('#docFile')[0].files[0];
            const url = $('#docUrl').val();

            if (!docType) {
                showToast('error', 'Please select document type');
                return;
            }

            if (!file && !url) {
                showToast('error', 'Please choose a file or provide a URL');
                return;
            }

            if (file) {
                const formData = new FormData();
                formData.append('employeeId', employeeId);
                formData.append('documentType', docType);
                formData.append('file', file);

                $.ajax({
                    url: '/api/employee/documents/upload',
                    method: 'POST',
                    data: formData,
                    processData: false,
                    contentType: false,
                    success: function() {
                        showToast('success', 'Document uploaded successfully');
                        $('#uploadDocModal').modal('hide');
                        $('#uploadDocForm')[0].reset();
                        loadDocuments();
                    },
                    error: function() {
                        showToast('error', 'Failed to upload document');
                    }
                });
            } else if (url) {
                $.ajax({
                    url: '/api/employee/documents/link',
                    method: 'POST',
                    contentType: 'application/json',
                    data: JSON.stringify({
                        employeeId: parseInt(employeeId),
                        documentType: docType,
                        externalUrl: url
                    }),
                    success: function() {
                        showToast('success', 'Document link saved successfully');
                        $('#uploadDocModal').modal('hide');
                        $('#uploadDocForm')[0].reset();
                        loadDocuments();
                    },
                    error: function() {
                        showToast('error', 'Failed to save document link');
                    }
                });
            }
        }

        // Delete document
        function deleteDocument(docId) {
            $.ajax({
                url: `/api/employee/documents/${docId}`,
                method: 'DELETE',
                success: function() {
                    showToast('success', 'Document deleted successfully');
                    loadDocuments();
                },
                error: function() {
                    showToast('error', 'Failed to delete document');
                }
            });
        }

        // Load bank details
        function loadBankDetails() {
            $('#bankDetailsList').html('<p class="text-center text-muted py-4">Loading...</p>');
            
            $.ajax({
                url: `/api/employee/bank/${employeeId}`,
                method: 'GET',
                success: function(data) {
                    if (!data || data.length === 0) {
                        $('#bankDetailsList').html('<p class="text-center text-muted py-4">No bank accounts added</p>');
                        return;
                    }

                    let html = '<div class="row g-3">';
                    data.forEach(bank => {
                        html += `
                            <div class="col-md-6">
                                <div class="card border shadow-none rounded-4 h-100 bg-slate-50">
                                    <div class="card-body p-4">
                                        <div class="d-flex justify-content-between align-items-start mb-3">
                                            <div>
                                                <h6 class="fw-bold text-slate-900 mb-0">
                                                    ${bank.bankName}
                                                    ${bank.isPrimaryAccount ? '<span class="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 ms-2 px-2 py-0.5 rounded-pill fs-xxs">Primary</span>' : ''}
                                                </h6>
                                            </div>
                                            ${window.APP.hasAnyPermission('EMPLOYEE_EDIT', 'ORG_ADMIN') ? `
                                                <button class="btn btn-sm btn-outline-danger btn-delete-bank rounded-circle" style="width: 32px; height: 32px;" data-id="${bank.id}" title="Delete">
                                                    <i class="fas fa-trash fa-xs"></i>
                                                </button>
                                            ` : ''}
                                        </div>
                                        <div class="space-y-1 text-sm">
                                            <p class="mb-1 text-muted">Account Number: <strong class="text-slate-800 font-monospace">${bank.accountNumber}</strong></p>
                                            <p class="mb-1 text-muted">IFSC Code: <strong class="text-slate-800 font-monospace">${bank.ifscCode}</strong></p>
                                            <p class="mb-0 text-muted">Branch: <strong class="text-slate-800">${bank.branch || 'N/A'}</strong></p>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        `;
                    });
                    html += '</div>';

                    $('#bankDetailsList').html(html);

                    // Attach delete handlers
                    $('.btn-delete-bank').on('click', function() {
                        const bankId = $(this).data('id');
                        if (confirm('Are you sure you want to delete this bank account?')) {
                            deleteBankAccount(bankId);
                        }
                    });
                },
                error: function() {
                    $('#bankDetailsList').html('<p class="text-center text-danger py-4">Failed to load bank details</p>');
                }
            });
        }

        // Add bank account
        function addBankAccount() {
            const formData = {
                employeeId: parseInt(employeeId),
                bankName: $('#addBankForm input[name="bankName"]').val(),
                accountNumber: $('#addBankForm input[name="accountNumber"]').val(),
                ifscCode: $('#addBankForm input[name="ifscCode"]').val(),
                branch: $('#addBankForm input[name="branch"]').val(),
                isPrimaryAccount: $('#addBankForm input[name="isPrimaryAccount"]').is(':checked')
            };

            $.ajax({
                url: '/api/employee/bank',
                method: 'POST',
                contentType: 'application/json',
                data: JSON.stringify(formData),
                success: function() {
                    showToast('success', 'Bank account added successfully');
                    $('#addBankModal').modal('hide');
                    $('#addBankForm')[0].reset();
                    loadBankDetails();
                },
                error: function() {
                    showToast('error', 'Failed to add bank account');
                }
            });
        }

        // Delete bank account
        function deleteBankAccount(bankId) {
            $.ajax({
                url: `/api/employee/bank/${bankId}`,
                method: 'DELETE',
                success: function() {
                    showToast('success', 'Bank account deleted successfully');
                    loadBankDetails();
                },
                error: function() {
                    showToast('error', 'Failed to delete bank account');
                }
            });
        }

        // Utility functions
        function formatAddress(addr) {
            if (!addr) return '<p class="text-muted mb-0">No address available</p>';
            
            const parts = [
                addr.addressLine1,
                addr.addressLine2,
                addr.city,
                addr.state,
                addr.country,
                addr.pincode
            ].filter(p => p);

            return parts.length > 0 ? '<p class="mb-0 text-slate-700">' + parts.join('<br>') + '</p>' : '<p class="text-muted mb-0">No address available</p>';
        }

        function getStatusClass(status) {
            const classes = {
                'ACTIVE': 'bg-success bg-opacity-10 text-success border border-success border-opacity-25',
                'INACTIVE': 'bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25',
                'ON_LEAVE': 'bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25',
                'TERMINATED': 'bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25'
            };
            return classes[status] || 'bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25';
        }

        function getDocIcon(type) {
            const icons = {
                'AADHAR': 'fas fa-id-card',
                'PAN': 'fas fa-credit-card',
                'PASSPORT': 'fas fa-passport',
                'DRIVING_LICENSE': 'fas fa-car',
                'RESUME': 'fas fa-file-alt',
                'OFFER_LETTER': 'fas fa-file-contract',
                'CERTIFICATE': 'fas fa-certificate',
                'OTHER': 'fas fa-file'
            };
            return icons[type] || 'fas fa-file';
        }

        function formatText(text) {
            if (!text) return 'N/A';
            return text.replace(/_/g, ' ').replace(/\b\w/g, l => l.toUpperCase());
        }
    });
})();