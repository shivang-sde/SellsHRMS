/**
 * HRMS Sidebar — Final Enterprise Edition
 * Behavior:
 * - Desktop: Toggle collapse (Width 72px, no hover expand).
 * - Mobile: Off-canvas (Overlay closes on click).
 * - Submenus: Accordion style (One open at a time), close on collapse.
 */

document.addEventListener("DOMContentLoaded", () => {
  const sidebar = document.getElementById("hrmsSidebar");
  const overlay = document.getElementById("sidebarOverlay");
  const viewport = document.querySelector(".hrms-viewport");
  const toggleBtns = document.querySelectorAll(".sidebar-toggle-btn");
  
  const isMobile = () => window.innerWidth <= 992;

  /* Guard: pages without the sidebar must not throw. */
  if (!sidebar) return;

  /* Single source of truth for the mobile drawer state:
     class, overlay visibility, scroll lock and ARIA stay synchronized. */
  const setMobileOpen = (open) => {
    sidebar.classList.toggle("mobile-open", open);
    overlay?.classList.toggle("visible", open);
    document.body.style.overflow = open ? "hidden" : "";
    toggleBtns.forEach(btn => {
      btn.setAttribute("aria-expanded", String(open));
      btn.setAttribute("aria-label", open ? "Close sidebar" : "Open sidebar");
    });
  };

  /* --------------------------------------------------
     1. Sidebar Toggle Logic
  -------------------------------------------------- */
  const toggleSidebar = (e) => {
    e?.stopPropagation();
    
    if (isMobile()) {
      setMobileOpen(!sidebar.classList.contains("mobile-open"));
    } else {
      const isCollapsed = sidebar.classList.toggle("collapsed");
      viewport?.classList.toggle("collapsed", isCollapsed);
      toggleBtns.forEach(btn => {
        btn.setAttribute("aria-expanded", String(!isCollapsed));
        btn.setAttribute("aria-label", isCollapsed ? "Expand sidebar" : "Collapse sidebar");
      });
      
      // REQUIREMENT: Close all submenus when collapsing
      if (isCollapsed) closeAllSubmenus();
      
      initTooltips();
    }
  };

  toggleBtns.forEach(btn => btn.addEventListener("click", toggleSidebar));

  overlay?.addEventListener("click", () => setMobileOpen(false));

  /* Escape closes the mobile drawer (registered once, not per open/close). */
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && sidebar.classList.contains("mobile-open")) {
      setMobileOpen(false);
    }
  });

  /* --------------------------------------------------
     2. Submenu Handling (Accordion)
  -------------------------------------------------- */
  const closeAllSubmenus = () => {
    document.querySelectorAll(".sub-menu.open").forEach(menu => {
      menu.classList.remove("open");
      menu.previousElementSibling?.classList.remove("open");
    });
  };

  document.querySelectorAll(".toggle-link").forEach(link => {
    link.addEventListener("click", (e) => {
      e.preventDefault();
      
      // REQUIREMENT: Submenus disabled when collapsed on desktop
      if (sidebar.classList.contains("collapsed") && !isMobile()) return;

      const submenu = link.nextElementSibling;
      if (!submenu) return;

      const isOpen = submenu.classList.contains("open");

      // Accordion behavior
      if (!isOpen) closeAllSubmenus();

      submenu.classList.toggle("open", !isOpen);
      link.classList.toggle("open", !isOpen);
    });
  });

  /* --------------------------------------------------
     3. Active State & Mobile Auto-Close
  -------------------------------------------------- */
  const setActiveLink = () => {
    const currentPath = window.location.pathname;
    document.querySelectorAll(".sidebar-nav a").forEach(a => {
      if (a.pathname === currentPath && !a.classList.contains("toggle-link")) {
        a.classList.add("active");
        
        // Auto-open parent submenu
        const parentSub = a.closest(".sub-menu");
        if (parentSub && !sidebar.classList.contains("collapsed")) {
          parentSub.classList.add("open");
          parentSub.previousElementSibling?.classList.add("open");
        }
      }

      // Mobile auto-close on link click
      a.addEventListener("click", () => {
        if (isMobile() && !a.classList.contains("toggle-link")) {
          setMobileOpen(false);
        }
      });
    });
  };

  /* --------------------------------------------------
     4. Tooltip Management (Collapsed Only)
  -------------------------------------------------- */
  let activeTooltips = [];

  const initTooltips = () => {
    activeTooltips.forEach(t => t.dispose());
    activeTooltips = [];

    if (sidebar.classList.contains("collapsed") && !isMobile()) {
      document.querySelectorAll(".sidebar-nav .nav-link:not(.toggle-link)").forEach(link => {
        const text = link.querySelector(".nav-text")?.textContent?.trim();
        if (text) {
          const tooltip = new bootstrap.Tooltip(link, {
            title: text,
            placement: "right",
            trigger: "hover"
          });
          activeTooltips.push(tooltip);
        }
      });
    }
  };

  /* --------------------------------------------------
     5. Resize & Init
  -------------------------------------------------- */
  window.addEventListener("resize", () => {
    if (!isMobile()) {
      setMobileOpen(false);
    }
    initTooltips();
  });

  setActiveLink();
  initTooltips();
});