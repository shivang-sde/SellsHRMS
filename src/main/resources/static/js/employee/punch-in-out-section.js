(function () {
  "use strict";

  $(function () {
    const $card = $("#mainPunchCard");
    if (!$card.length) return;

    const contextPath = (window.APP && window.APP.CONTEXT_PATH) || "";
    const BADGE_MODIFIERS = [
      "status-badge--offduty",
      "status-badge--not-punched",
      "status-badge--punched-in",
      "status-badge--punched-out",
      "status-badge--holiday",
      "status-badge--on-leave",
      "status-badge--week-off",
    ];

    let state = null;
    let requestInFlight = false;
    let punchStarting = false;

    function api(path) {
      return contextPath + path;
    }

    function syncFabState(attendanceState) {
      const $fab = $("#workdayFabBtn");
      if (!$fab.length) return;

      $fab.removeClass("workday-fab--punched-in workday-fab--punched-out");

      if (attendanceState === "PUNCHED_IN") {
        $fab.addClass("workday-fab--punched-in");
        $("#workdayFabIcon").attr("class", "fas fa-user-clock");
        $("#workdayFabLabel").text("Active Shift");
      } else if (attendanceState === "PUNCHED_OUT") {
        $fab.addClass("workday-fab--punched-out");
        $("#workdayFabIcon").attr("class", "fas fa-check-circle");
        $("#workdayFabLabel").text("Shift Done");
      } else {
        $("#workdayFabIcon").attr("class", "fas fa-clock");
        $("#workdayFabLabel").text("Workday");
      }
    }

    function setBadge(type, label, icon) {
      const $badge = $("#punchStatusBadge .status-badge");
      $badge
        .removeClass(BADGE_MODIFIERS.join(" "))
        .addClass("status-badge--" + type);
      $badge.find(".status-badge__icon").attr("class", "status-badge__icon fas " + icon);
      $badge.find(".status-badge__label").text(label);
    }

    function setGlow(type) {
      const colours = {
        "punched-in": "#10b981",
        "punched-out": "#2563eb",
        holiday: "#db2777",
        "on-leave": "#ef4444",
        "week-off": "#94a3b8",
        default: "#cbd5e1",
      };
      $("#mainPunchCard .status-indicator-glow").css({
        background: colours[type] || colours.default,
        "box-shadow": type === "punched-in" ? "0 2px 12px rgba(16,185,129,0.45)" : "none",
      });
    }

    function setReason(text, isBlocked) {
      $("#punchReason")
        .text(text || "")
        .toggleClass("text-danger fw-medium", Boolean(isBlocked))
        .toggleClass("text-muted", !isBlocked);
    }

    function formatTime(value) {
  if (!value) return "--:--";
  
  // Server always sends offset now, so Date() is absolute
  // Force the display timezone to be the employee's zone
  const tz = (state && state.timeZone) ? state.timeZone : "Asia/Kolkata";
  
  return new Date(value).toLocaleTimeString("en-IN", {
    hour: "2-digit",
    minute: "2-digit",
    hour12: true,
    timeZone: tz
  });
}

    function formatHours(hours) {
      return `${Number(hours || 0).toFixed(2)}h`;
    }

    function render(nextState) {
      state = nextState;
      $card.attr("aria-busy", "false");
      const attendanceState = state.state;
      syncFabState(attendanceState);

      // Update Summary Cards
      $("#todayPunchIn").text(formatTime(state.punchIn));
      $("#todayPunchOut").text(formatTime(state.punchOut));
      $("#todayTotalHours").text(formatHours(state.workHours));

      if (state.punchedFrom && state.punchIn) {
        $("#punchInSubtext").text(`Logged via ${state.punchedFrom === "WFH" ? "Home (WFH)" : "Office (WFO)"}`);
      } else {
        $("#punchInSubtext").text("First check-in of the day");
      }

      if (state.month) {
        $("#monthDaysPresent").text(`${state.month.present} Days`);
        $("#monthBreakdownText").text(
          `Half day: ${state.month.halfDay} · Leave: ${state.month.leave} · Absent: ${state.month.absent}`
        );
      } else {
        $("#monthDaysPresent").text("0 Days");
        $("#monthBreakdownText").text("No monthly data available");
      }

      // Update Status Badge & Glow
      if (attendanceState === "PUNCHED_IN") {
        setBadge("punched-in", "Punched In", "fa-user-clock");
        setGlow("punched-in");
        setReason(state.reason || "You are currently clocked in.", false);
      } else if (attendanceState === "PUNCHED_OUT") {
        setBadge("punched-out", "Shift Completed", "fa-user-check");
        setGlow("punched-out");
        setReason(state.reason || "You have completed your shift for today.", false);
      } else if (attendanceState === "HOLIDAY") {
        setBadge("holiday", state.holidayName || "Holiday", "fa-calendar-times");
        setGlow("holiday");
        setReason(state.reason, true);
      } else if (attendanceState === "ON_LEAVE") {
        setBadge("on-leave", "On Leave", "fa-umbrella-beach");
        setGlow("on-leave");
        setReason(state.reason, true);
      } else if (attendanceState === "WEEK_OFF") {
        const day = state.weekOffDay
          ? state.weekOffDay.charAt(0) + state.weekOffDay.slice(1).toLowerCase()
          : "Week Off";
        setBadge("week-off", `${day} (Off)`, "fa-couch");
        setGlow("week-off");
        setReason(state.reason, true);
      } else if (attendanceState === "POLICY_BLOCKED") {
        setBadge("not-punched", "Punch Unavailable", "fa-lock");
        setGlow("default");
        setReason(state.reason, true);
      } else {
        setBadge("not-punched", "Not Punched In", "fa-clock");
        setGlow("default");
        setReason(state.reason || "Select work location and start your day.", false);
      }

      renderFlags();
      renderOpenPunchWarning();

      const isPunchedIn = attendanceState === "PUNCHED_IN";
      const isPunchedOut = attendanceState === "PUNCHED_OUT";

      $("#btnPunchIn")
        .toggle(!isPunchedIn && !isPunchedOut)
        .prop("disabled", !state.canPunchIn || requestInFlight)
        .attr("aria-disabled", String(!state.canPunchIn || requestInFlight));

      $("#btnPunchOut")
        .toggle(isPunchedIn)
        .prop("disabled", !state.canPunchOut || requestInFlight)
        .attr("aria-disabled", String(!state.canPunchOut || requestInFlight));

      $("#punchedFromDiv").toggle(!isPunchedIn && !isPunchedOut);
      $("#workingHours").toggle(isPunchedIn);
      $("#shiftPolicyInfo").text(shiftText());

      renderElapsed();
    }

    function shiftText() {
      if (!state || state.policyMissing) return "Attendance policy not configured";
      const parts = [];
      if (state.officeStart && state.officeClosed) {
        parts.push(`Shift: ${state.officeStart} – ${state.officeClosed}`);
      }
      if (state.lateGraceMinutes !== undefined && state.lateGraceMinutes !== null) {
        parts.push(`Grace: ${state.lateGraceMinutes}m`);
      }
      return parts.join(" · ") || "Standard shift timing";
    }

    function renderFlags() {
      const $flags = $("#punchFlags");
      $flags.empty();
      if (!state) return;

      const flags = [];
      if (state.late) flags.push({ label: "Late", modifier: "punch-flag--late" });
      if (state.earlyOut) flags.push({ label: "Early Out", modifier: "punch-flag--early" });

      flags.forEach(function (flag) {
        $("<span>")
          .addClass("punch-flag " + flag.modifier)
          .text(flag.label)
          .appendTo($flags);
      });
    }

    function renderOpenPunchWarning() {
      const $warning = $("#openPunchWarning");
      if (!state || state.state !== "PUNCHED_IN" || !state.punchIn || !state.attendanceDate) {
        $warning.hide().text("");
        return;
      }

      const zone = state.timeZone || undefined;
      const punchDate = new Intl.DateTimeFormat("en-CA", {
        timeZone: zone,
        year: "numeric",
        month: "2-digit",
        day: "2-digit",
      }).format(new Date(state.punchIn));

      if (punchDate === state.attendanceDate) {
        $warning.hide().text("");
        return;
      }

      const label = new Date(state.punchIn).toLocaleDateString("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric",
        timeZone: zone,
      });
      $warning.html(`<i class="fas fa-exclamation-circle me-1"></i> Open punch from <strong>${label}</strong>. End workday to close it.`).show();
    }

    function renderUnavailable(message) {
      $card.attr("aria-busy", "false");
      syncFabState(null);
      setBadge("offduty", "Unavailable", "fa-exclamation-triangle");
      setGlow("default");
      setReason(message || "Unable to load attendance status.", true);
      $("#punchFlags").empty();
      $("#openPunchWarning").hide().text("");
      $("#btnPunchIn, #btnPunchOut").prop("disabled", true).attr("aria-disabled", "true");
    }

    function loadState() {
      $card.attr("aria-busy", "true");
      return $.ajax({
        url: api("/api/attendance/my/state"),
        method: "GET",
      })
        .done(render)
        .fail(function (xhr) {
          const message = (xhr.responseJSON && xhr.responseJSON.message)
            || "Unable to load attendance status.";
          renderUnavailable(message);
        });
    }

    function submitPunch(path, payload) {
      if (requestInFlight) return;
      requestInFlight = true;
      $card.attr("aria-busy", "true");
      $("#btnPunchIn, #btnPunchOut").prop("disabled", true).attr("aria-disabled", "true");
      setReason("Recording attendance…", false);

      $.ajax({
        url: api(path),
        method: "POST",
        contentType: "application/json",
        data: JSON.stringify(payload),
      })
        .done(function (data) {
          requestInFlight = false;
          render(data);
          if (typeof showToast === "function") {
            showToast("success", path.endsWith("punch-in")
              ? "Workday started successfully."
              : "Workday ended successfully.");
          }
          loadHistory();
        })
        .fail(function (xhr) {
          requestInFlight = false;
          $card.attr("aria-busy", "false");
          const message = (xhr.responseJSON && xhr.responseJSON.message)
            || "Attendance action failed.";
          if (typeof showToast === "function") {
            showToast("error", message);
          }
          setReason(message, true);
          $("#btnPunchIn").prop("disabled", !(state && state.canPunchIn));
          $("#btnPunchOut").prop("disabled", !(state && state.canPunchOut));
        });
    }

    async function sharedLocation() {
      if (!navigator.geolocation) return null;
      return new Promise(function (resolve) {
        navigator.geolocation.getCurrentPosition(
          function (position) {
            resolve({
              lat: position.coords.latitude,
              lng: position.coords.longitude,
            });
          },
          function () {
            resolve(null);
          },
          { timeout: 5000 }
        );
      });
    }

    async function punchIn() {
      if (!state || !state.canPunchIn || requestInFlight || punchStarting) return;
      const punchedFrom = $("#punchedFrom").val();
      if (!punchedFrom) {
        if (typeof showToast === "function") showToast("error", "Select where you are working from.");
        return;
      }

      punchStarting = true;
      $card.attr("aria-busy", "true");
      $("#btnPunchIn").prop("disabled", true).attr("aria-disabled", "true");
      setReason("Acquiring location…", false);
      try {
        const location = await sharedLocation();
        submitPunch("/api/attendance/punch-in", {
          source: "WEB",
          punchedFrom: punchedFrom,
          lat: location ? location.lat : null,
          lng: location ? location.lng : null,
        });
      } finally {
        punchStarting = false;
      }
    }

    function punchOut() {
      if (!state || !state.canPunchOut || requestInFlight) return;
      submitPunch("/api/attendance/punch-out", {});
    }

        function updateTick() {
      // Use the current local time
      const now = new Date(); 
      const zone = (state && state.timeZone) ? state.timeZone : "Asia/Kolkata";

      $("#currentTime").text(
        now.toLocaleTimeString("en-IN", {
          hour: "2-digit",
          minute: "2-digit",
          second: "2-digit",
          hour12: true,
          timeZone: zone,
        })
      );

      const formattedDate = now.toLocaleDateString("en-US", {
        weekday: "long",
        year: "numeric",
        month: "long",
        day: "numeric",
        timeZone: zone,
      });

      $("#currentDate").text(formattedDate);
      $("#dashboardToday").text(formattedDate);

      const hour = Number(
        new Intl.DateTimeFormat("en-US", {
          hour: "numeric",
          hourCycle: "h23",
          timeZone: zone,
        }).format(now)
      ) % 24;

      $("#dashboardGreeting").text(
        hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening"
      );

      renderElapsed();
    }

    function renderElapsed() {
      if (!state || !state.punchIn || state.state !== "PUNCHED_IN") return;
      const elapsed = Math.max(0, Date.now() - new Date(state.punchIn).getTime());
      const hours = String(Math.floor(elapsed / 3600000)).padStart(2, "0");
      const minutes = String(Math.floor((elapsed % 3600000) / 60000)).padStart(2, "0");
      const seconds = String(Math.floor((elapsed % 60000) / 1000)).padStart(2, "0");
      $("#hoursWorked").text(`${hours}h ${minutes}m ${seconds}s`);
    }

    function loadHistory() {
      const $body = $("#attendanceTableBody");
      if (!$body.length) return;

      const startDate = $("#startDate").val();
      const endDate = $("#endDate").val();
      if (!startDate || !endDate) return;

      $.ajax({
        url: api("/api/attendance/my/history"),
        method: "GET",
        data: { startDate: startDate, endDate: endDate },
      })
        .done(function (records) {
          $body.empty();
          if (!records || !records.length) {
            $("<tr>")
              .append(
                $("<td>")
                  .attr("colspan", 6)
                  .addClass("text-center text-muted py-4")
                  .text("No attendance records found for this period")
              )
              .appendTo($body);
            return;
          }

          records.forEach(function (record) {
            const $row = $("<tr>");
            $("<td>").text(record.attendanceDate || "--").appendTo($row);
            $("<td>").text(formatTime(record.punchIn)).appendTo($row);
            $("<td>").text(record.punchOut ? formatTime(record.punchOut) : "--").appendTo($row);
            $("<td>").text(record.workHours ? formatHours(record.workHours) : "--").appendTo($row);

            const status = (record.status || "UNKNOWN").toUpperCase();
            let badgeClass = "bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25";

            if (status === "PRESENT") {
              badgeClass = "bg-success bg-opacity-10 text-success border border-success border-opacity-25";
            } else if (status === "LATE") {
              badgeClass = "bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25";
            } else if (status === "HALF_DAY") {
              badgeClass = "bg-info bg-opacity-10 text-info border border-info border-opacity-25";
            } else if (status === "ABSENT" || status === "ON_LEAVE") {
              badgeClass = "bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25";
            }

            $("<td>")
              .append($("<span>").addClass("badge " + badgeClass).text(record.status || "UNKNOWN"))
              .appendTo($row);

            $("<td>").text(record.remarks || "--").appendTo($row);
            $body.append($row);
          });
        })
        .fail(function () {
          $body.empty();
          $("<tr>")
            .append(
              $("<td>")
                .attr("colspan", 6)
                .addClass("text-center text-danger py-4")
                .text("Failed to load attendance history")
            )
            .appendTo($body);
        });
    }

    function initializeHistory() {
      const $body = $("#attendanceTableBody");
      if (!$body.length) return;

      const today = new Date();
      const first = new Date(today.getFullYear(), today.getMonth(), 1);
      $("#startDate").val(first.toISOString().split("T")[0]);
      $("#endDate").val(today.toISOString().split("T")[0]);
      $("#btnFilter").on("click", loadHistory);
      loadHistory();
    }

    // Refresh attendance state when modal opens so data is always fresh
    $("#workdayModal").on("show.bs.modal", function () {
      loadState();
    });

    // Sync segmented radio buttons with #punchedFrom
    $('input[name="punchedFromRadio"]').on("change", function () {
      $("#punchedFrom").val($(this).val());
    });

    $("#btnPunchIn").on("click", punchIn);
    $("#btnPunchOut").on("click", punchOut);

    updateTick();
    setInterval(updateTick, 1000);
    initializeHistory();
    loadState();
  });
})();