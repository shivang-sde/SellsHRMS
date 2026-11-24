document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("createOrgForm");
  const orgId = extractOrgIdFromUrl();
  const isEditMode = !!orgId;

  if (isEditMode) {
    const heading = document.querySelector("h3");
    const submitBtn = document.getElementById("createOrgBtn");
    if (heading) heading.textContent = "Edit Organisation";
    if (submitBtn) submitBtn.textContent = "Update Organisation";
    loadOrganisation(orgId);
    disableAdminFields();
  }

  // Prefix & padding live preview (defaults to 3-digit padding)
  const prefixInput = document.getElementById("prefix");
  const paddingInput = document.getElementById("padding");
  const prefixExample = document.getElementById("prefixExample");

  function updatePrefixExample() {
    if (!prefixExample) return;
    const prefixVal = (prefixInput?.value || "").toUpperCase();
    const padSize = Math.max(1, parseInt(paddingInput?.value || 3, 10));
    prefixExample.textContent = prefixVal + String(1).padStart(padSize, "0");
  }

  if (prefixInput && typeof debounce === "function") {
    prefixInput.addEventListener("input", debounce(async () => {
      updatePrefixExample();
      if (prefixInput.value.trim().length > 0 && await prefixExist(prefixInput.value.trim())) {
        showToast("error", "Prefix already exists");
        prefixInput.classList.add("is-invalid");
      } else {
        prefixInput.classList.remove("is-invalid");
      }
    }, 500));
  } else if (prefixInput) {
    prefixInput.addEventListener("input", updatePrefixExample);
  }

  if (paddingInput) {
    paddingInput.addEventListener("input", updatePrefixExample);
  }

  // Logo upload handler
  const logoFileInput = document.getElementById("logoFile");
  if (logoFileInput) {
    logoFileInput.addEventListener("change", async (e) => {
      const file = e.target.files[0];
      if (!file) return;

      try {
        await window.validateImage(file, {
          minW: 150,
          minH: 150,
          maxW: 800,
          maxH: 800,
          maxSizeMB: 5,
        });
        const uploadRes = await fileAPI.upload([file], "ORGANISATION", "LOGO");
        const uploadedFile = uploadRes[0];
        const uploadedUrl = uploadedFile.fileUrl;

        const logoUrlField = document.getElementById("logoUrl");
        if (logoUrlField) logoUrlField.value = uploadedUrl;

        const preview = document.getElementById("logoPreview");
        if (preview) {
          preview.src = uploadedUrl;
          preview.style.display = "block";
        }

        showToast("success", "Logo uploaded successfully!");
      } catch (err) {
        console.error(err);
        showToast("error", err.message || "Failed to upload logo.");
      }
    });
  }

  if (form) {
    form.addEventListener("submit", async (e) => {
      e.preventDefault();

      const paddingVal = parseInt(val("padding"), 10);
      const payload = {
        name: val("orgName"),
        domain: val("orgDomain"),
        timeZone: val("orgTimeZone"),
        logoUrl: val("logoUrl"),
        prefix: val("prefix"),
        padding: Number.isNaN(paddingVal) ? 3 : paddingVal,
        contactEmail: val("orgEmail"),
        contactPhone: val("orgPhone"),
        address: val("orgAddress"),
        country: val("orgCountry"),
        pan: val("orgPan"),
        tan: val("orgTan"),
        validity: val("validity"),
        maxEmployees: parseInt(val("maxEmployees") || "0", 10),
      };

      if (!isEditMode) {
        payload.adminFullName = val("adminFullName");
        payload.adminEmail = val("adminEmail");
        payload.adminPassword = val("adminPassword");
      }

      try {
        const url = isEditMode
          ? `/api/superadmin/organisation/${orgId}`
          : `/api/superadmin/organisation`;
        const method = isEditMode ? "PUT" : "POST";

        const res = await fetch(url, {
          method,
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload),
        });

        if (!res.ok) {
          throw new Error(
            isEditMode ? "Failed to update organisation" : "Failed to create organisation"
          );
        }

        showToast(
          "success",
          isEditMode ? "Organisation updated successfully!" : "Created successfully!"
        );
        setTimeout(() => {
          window.location.href = "/superadmin/organisations";
        }, 800);
      } catch (err) {
        console.error(err);
        showToast("error", err.message || "Error while saving organisation.");
      }
    });
  }

  function val(id) {
    const el = document.getElementById(id);
    return el ? el.value.trim() : "";
  }

  function setVal(id, value) {
    const el = document.getElementById(id);
    if (el) el.value = value ?? "";
  }

  function extractOrgIdFromUrl() {
    const match = window.location.pathname.match(/\/edit\/(\d+)/);
    return match ? match[1] : null;
  }

  async function loadOrganisation(id) {
    try {
      const res = await fetch(`/api/superadmin/organisation/${id}`);
      if (!res.ok) throw new Error("Failed to fetch organisation");
      const org = await res.json();

      setVal("orgName", org.name);
      setVal("orgDomain", org.domain);
      setVal("orgTimeZone", org.timeZone);
      setVal("prefix", org.prefix);
      setVal("padding", org.padding || 3);
      updatePrefixExample();

      if (org.logoUrl) {
        const preview = document.getElementById("logoPreview");
        if (preview) {
          preview.src = org.logoUrl;
          preview.style.display = "block";
        }
        setVal("logoUrl", org.logoUrl);
      }

      setVal("orgEmail", org.contactEmail);
      setVal("orgPhone", org.contactPhone);
      setVal("orgAddress", org.address);
      setVal("orgCountry", org.country);
      setVal("orgPan", org.pan);
      setVal("orgTan", org.tan);
      setVal("validity", org.validity ? org.validity.split("T")[0] : "");
      setVal("maxEmployees", org.maxEmployees);

      if (org.adminEmail) {
        setVal("adminFullName", org.adminFullName);
        setVal("adminEmail", org.adminEmail);
      }
    } catch (err) {
      console.error("Error loading organisation data:", err);
      showToast("error", err.message || "Failed to load organisation details.");
    }
  }

  function disableAdminFields() {
    const adminFields = ["adminFullName", "adminEmail", "adminPassword"];
    adminFields.forEach((id) => {
      const el = document.getElementById(id);
      if (el) {
        el.disabled = true;
        const col = el.closest(".col-md-6, .col-md-4");
        if (col) col.style.display = "none";
      }
    });

    const adminHeader = document.querySelector("h5.mt-4");
    if (adminHeader) adminHeader.style.display = "none";
  }

  async function prefixExist(prefix) {
    const res = await fetch(`/api/organisation/prefix/${encodeURIComponent(prefix)}`);
    return await res.json();
  }
});