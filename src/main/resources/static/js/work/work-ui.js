// Shared presentation helpers for the Productivity workspace.
// Loaded by each work/* JSP before its page script.

function workEscape(value) {
  if (value === null || value === undefined) return "";
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function workLabel(value) {
  const text = String(value || "").replace(/_/g, " ").toLowerCase();
  return text ? text.charAt(0).toUpperCase() + text.slice(1) : "";
}

function workChip(label, tone) {
  if (!label) return '<span class="wk-chip wk-chip--muted">Unknown</span>';
  return `<span class="wk-chip${tone ? " wk-chip--" + tone : ""}">${workEscape(label)}</span>`;
}

function getStatusBadge(status) {
  const key = String(status || "").toUpperCase();
  const tones = {
    COMPLETED: "success",
    DONE: "success",
    RESOLVED: "success",
    IN_PROGRESS: "progress",
    ACTIVE: "progress",
    OPEN: "open",
    REVIEW: "review",
    PLANNING: "muted",
    BACKLOG: "muted",
    TO_DO: "muted",
    ON_HOLD: "hold",
    REMINDER: "reminder",
    CANCELLED: "danger",
    CLOSED: "muted",
  };
  return workChip(workLabel(key || "UNKNOWN"), tones[key] || "muted");
}

// Task-status alias used by ticket/task detail pages.
function getTaskStatusBadge(status) {
  return getStatusBadge(status);
}

function getPriorityBadge(priority) {
  const key = String(priority || "").toUpperCase();
  const tones = {
    URGENT: "danger",
    CRITICAL: "danger",
    HIGH: "warning",
    MEDIUM: "progress",
    LOW: "muted",
  };
  const tone = tones[key] || "muted";
  return `<span class="wk-chip${"wk-chip--" + tone}"><span class="wk-chip-dot"></span>${workEscape(
    workLabel(key || "None"),
  )}</span>`;
}

function formatDate(value) {
  if (!value) return "-";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString(undefined, {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function formatDateTime(value) {
  if (!value) return "-";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString(undefined, {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}
