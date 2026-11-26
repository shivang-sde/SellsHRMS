<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<input type="hidden" id="currentTaskId" value="${taskId}">

<div class="container-fluid py-4 wk-page">
    <!-- Header -->
    <div class="wk-header">
        <div class="wk-header-main">
            <a href="${pageContext.request.contextPath}/work/tasks" class="wk-back">
                <i class="fas fa-arrow-left"></i> Back to tasks
            </a>
            <h2 class="wk-detail-title" id="taskTitle">
                <i class="fas fa-tasks" aria-hidden="true"></i> Loading...
            </h2>
        </div>
        <div class="wk-detail-actions">
            <button type="button" class="wk-btn wk-btn-secondary" onclick="editCurrentTask()">
                <i class="fas fa-pen"></i> Edit
            </button>
            <button type="button" class="wk-btn wk-btn-danger-quiet" onclick="deleteCurrentTask()">
                <i class="fas fa-trash"></i> Delete
            </button>
        </div>
    </div>

    <div class="wk-detail-grid">
        <!-- Task Details -->
        <div class="wk-detail-main">
            <div class="wk-panel">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Task details</h3>
                </div>
                <div class="wk-panel-body" id="taskDetails">
                    <div class="wk-table-loading">
                        <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                        Loading task...
                    </div>
                </div>
            </div>

            <!-- Activity Log -->
            <div class="wk-panel wk-section" style="margin-top: 16px;">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Activity log</h3>
                </div>
                <div class="wk-panel-body" id="activityLog">
                    <div class="text-center py-4">
                        <span class="spinner-border spinner-border-sm me-1" role="status" aria-hidden="true"></span>
                        Loading activity...
                    </div>
                </div>
            </div>
        </div>

        <!-- Sidebar -->
        <div class="wk-detail-side">
            <!-- Attachments -->
            <div class="wk-panel">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Attachments</h3>
                    <button type="button" class="wk-icon-btn is-primary" onclick="openAttachmentModal()" title="Add attachment" aria-label="Add attachment">
                        <i class="fas fa-plus"></i>
                    </button>
                </div>
                <div class="wk-panel-body" id="attachmentsList">
                    <div class="text-center py-3">
                        <span class="spinner-border spinner-border-sm me-1" role="status" aria-hidden="true"></span>
                        Loading attachments...
                    </div>
                </div>
            </div>

            <!-- Quick Info -->
            <div class="wk-panel wk-section" style="margin-top: 16px;">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Quick info</h3>
                </div>
                <div class="wk-panel-body" id="quickInfo">
                    <div class="text-center py-3">
                        <span class="spinner-border spinner-border-sm me-1" role="status" aria-hidden="true"></span>
                        Loading...
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>

<!-- Attachment Upload Modal -->
<div class="modal fade wk-modal" id="attachmentModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Attachment</div>
                    <h5 class="modal-title">Add attachment</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <form id="attachmentForm">
                    <div class="wk-form-section">
                        <div class="wk-form-section-title"><i class="fas fa-circle-info" aria-hidden="true"></i> File</div>
                        <label class="form-label" for="attachmentFileInput">Select file <span class="wk-required">*</span></label>
                        <input type="file" class="form-control" id="attachmentFileInput" name="file" required>
                        <div class="form-text">Max file size: 10 MB</div>
                        <label class="form-label" for="attachmentDescriptionInput">Description</label>
                        <textarea class="form-control" id="attachmentDescriptionInput" name="description" rows="2"></textarea>
                    </div>
                </form>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="uploadAttachment()">Upload</button>
            </div>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
