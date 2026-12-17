// csrf.js - Phase 5.7-B: sends the CSRF token on every state-changing request.
// Load this file before apiClient.js / axios.js and before page scripts.
// The server sets a readable XSRF-TOKEN cookie and page meta tags. This helper
// reads the token and adds the X-XSRF-TOKEN header automatically, so page code
// does not need changes. Forms that submit normally get a hidden _csrf field.
(function () {
    "use strict";

    function readCookie(name) {
        var parts = document.cookie ? document.cookie.split(";") : [];
        for (var i = 0; i < parts.length; i++) {
            var part = parts[i].trim();
            if (part.indexOf(name + "=") === 0) {
                return decodeURIComponent(part.substring(name.length + 1));
            }
        }
        return null;
    }

    function readMeta(name) {
        var el = document.querySelector('meta[name="' + name + '"]');
        return el ? el.getAttribute("content") : null;
    }

    function token() {
        // Cookie first: the server re-issues the cookie token on its own
        // lifecycle. The meta value is only a fallback for the first page
        // load, when the cookie may not exist yet.
        return readCookie("XSRF-TOKEN") || readMeta("_csrf");
    }

    function headerName() {
        return readMeta("_csrf_header") || "X-XSRF-TOKEN";
    }

    function isSameOrigin(url) {
        try {
            var u = new URL(url, window.location.href);
            return u.origin === window.location.origin;
        } catch (e) {
            return true;
        }
    }

    var SAFE = { GET: true, HEAD: true, OPTIONS: true, TRACE: true };

    // 1) fetch(): add the token header to same-origin state-changing calls.
    if (window.fetch && !window.__csrfFetchPatched) {
        window.__csrfFetchPatched = true;
        var originalFetch = window.fetch.bind(window);
        window.fetch = function (input, init) {
            try {
                var url = typeof input === "string" ? input : (input && input.url) || "";
                var method = ((init && init.method) || (input && input.method) || "GET").toUpperCase();
                if (!SAFE[method] && isSameOrigin(url)) {
                    var t = token();
                    if (t) {
                        init = init || {};
                        var headers = new Headers(init.headers || (input && input.headers) || undefined);
                        if (!headers.has(headerName())) {
                            headers.set(headerName(), t);
                            init.headers = headers;
                        }
                    }
                }
            } catch (e) { /* never block the page for token helper errors */ }
            return originalFetch(input, init);
        };
    }

    // 2) XMLHttpRequest (covers jQuery $.ajax/$.post and axios when loaded after this file):
    // add the token header at send time.
    if (window.XMLHttpRequest && !XMLHttpRequest.__csrfPatched) {
        XMLHttpRequest.__csrfPatched = true;
        var originalOpen = XMLHttpRequest.prototype.open;
        var originalSetRequestHeader = XMLHttpRequest.prototype.setRequestHeader;
        XMLHttpRequest.prototype.open = function (method, url) {
            this.__csrfMethod = (method || "GET").toUpperCase();
            this.__csrfUrl = url || "";
            this.__csrfHeaders = {};
            return originalOpen.apply(this, arguments);
        };
        XMLHttpRequest.prototype.setRequestHeader = function (name, value) {
            if (this.__csrfHeaders) this.__csrfHeaders[name.toLowerCase()] = true;
            return originalSetRequestHeader.apply(this, arguments);
        };
        var originalSend = XMLHttpRequest.prototype.send;
        XMLHttpRequest.prototype.send = function () {
            try {
                var header = headerName().toLowerCase();
                if (!SAFE[this.__csrfMethod] && isSameOrigin(this.__csrfUrl)
                        && !(this.__csrfHeaders && this.__csrfHeaders[header])) {
                    var t = token();
                    if (t) originalSetRequestHeader.call(this, headerName(), t);
                }
            } catch (e) { /* see above */ }
            return originalSend.apply(this, arguments);
        };
    }

    // 3) jQuery: set the header for all ajax calls (covers $.ajax and $.post added later by pages).
    function setupJQuery() {
        if (window.jQuery && !window.jQuery.__csrfSetup) {
            window.jQuery.__csrfSetup = true;
            window.jQuery.ajaxSetup({
                beforeSend: function (xhr) {
                    try {
                        var t = token();
                        if (t && !xhr.__csrfAdded
                                && xhr.getResponseHeader === undefined) { /* placeholder, replaced below */ }
                        if (t && xhr.setRequestHeader) {
                            xhr.setRequestHeader(headerName(), t);
                        }
                    } catch (e) { /* see above */ }
                }
            });
        }
    }
    setupJQuery();
    // jQuery may load after this helper on some pages; retry briefly.
    var tries = 0;
    var timer = setInterval(function () {
        setupJQuery();
        if ((window.jQuery && window.jQuery.__csrfSetup) || ++tries > 20) clearInterval(timer);
    }, 100);

    // 4) Normal HTML forms: add a hidden _csrf field on submit (POST/PUT/PATCH/DELETE forms).
    document.addEventListener("submit", function (event) {
        try {
            var form = event.target;
            if (!form || form.tagName !== "FORM") return;
            var method = (form.getAttribute("method") || "get").toUpperCase();
            if (SAFE[method]) return;
            if (form.querySelector('input[name="_csrf"]')) return;
            var t = token();
            if (!t) return;
            var input = document.createElement("input");
            input.type = "hidden";
            input.name = "_csrf";
            input.value = t;
            form.appendChild(input);
        } catch (e) { /* see above */ }
    }, true);

    window.HrmsCsrf = { token: token, headerName: headerName };
})();
