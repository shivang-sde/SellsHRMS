(function () {
    'use strict';

    const page = document.getElementById('greetingsSetupGuide');
    if (!page) return;

    const STORAGE_KEY = 'sellsgreetings.setupGuide.progress.v1';
    const steps = ['a', 'b', 'c', 'd', 'e', 'f', 'g'];
    const boxes = Array.from(page.querySelectorAll('[data-guide-step-done]'));
    const progressText = document.getElementById('guideProgressText');
    const progressBar = document.getElementById('guideProgressBar');
    const progressFill = document.getElementById('guideProgressFill');

    function readProgress() {
        try {
            const saved = JSON.parse(window.localStorage.getItem(STORAGE_KEY) || '[]');
            return new Set(Array.isArray(saved) ? saved.filter(key => steps.includes(key)) : []);
        } catch (error) {
            return new Set();
        }
    }

    function writeProgress(done) {
        try {
            window.localStorage.setItem(STORAGE_KEY, JSON.stringify(Array.from(done)));
        } catch (error) {
            // Progress is a convenience; the guide still works when storage is blocked.
        }
    }

    function paintProgress(done) {
        boxes.forEach(box => {
            box.checked = done.has(box.dataset.guideStepDone);
        });
        page.querySelectorAll('[data-guide-nav]').forEach(link => {
            link.classList.toggle('is-complete', done.has(link.dataset.guideNav));
        });
        const count = done.size;
        if (progressText) {
            progressText.textContent = `${count} of ${steps.length} steps complete`;
        }
        if (progressBar) {
            progressBar.setAttribute('aria-valuenow', String(count));
        }
        if (progressFill) {
            progressFill.style.width = `${(count / steps.length) * 100}%`;
        }
    }

    const completed = readProgress();
    paintProgress(completed);

    boxes.forEach(box => {
        box.addEventListener('change', () => {
            const key = box.dataset.guideStepDone;
            if (box.checked) {
                completed.add(key);
            } else {
                completed.delete(key);
            }
            writeProgress(completed);
            paintProgress(completed);
        });
    });

    const navLinks = Array.from(page.querySelectorAll('[data-guide-nav]'));
    if ('IntersectionObserver' in window) {
        const observer = new IntersectionObserver(entries => {
            entries.forEach(entry => {
                if (!entry.isIntersecting) return;
                const key = entry.target.dataset.guideStep;
                navLinks.forEach(link => link.classList.toggle('is-active', link.dataset.guideNav === key));
            });
        }, { rootMargin: '-12% 0px -68% 0px', threshold: 0 });
        page.querySelectorAll('.guide-step[data-guide-step]').forEach(step => observer.observe(step));
    }

    function copyText(text) {
        if (navigator.clipboard && window.isSecureContext) {
            return navigator.clipboard.writeText(text);
        }
        return new Promise((resolve, reject) => {
            const area = document.createElement('textarea');
            area.value = text;
            area.setAttribute('readonly', 'readonly');
            area.style.position = 'fixed';
            area.style.top = '-1000px';
            document.body.appendChild(area);
            area.select();
            try {
                const copied = document.execCommand('copy');
                document.body.removeChild(area);
                copied ? resolve() : reject(new Error('Copy command was rejected'));
            } catch (error) {
                document.body.removeChild(area);
                reject(error);
            }
        });
    }

    page.querySelectorAll('[data-copy-target]').forEach(button => {
        button.addEventListener('click', async () => {
            const target = document.getElementById(button.dataset.copyTarget);
            if (!target) return;
            const text = (target.innerText || target.textContent || '').replace(/\s+$/, '');
            if (!text) return;
            const original = button.innerHTML;
            try {
                await copyText(text);
                button.innerHTML = '<i class="fa-solid fa-check me-2" aria-hidden="true"></i>Copied';
                if (typeof window.showToast === 'function') {
                    window.showToast('success', 'Copied to the clipboard.');
                }
            } catch (error) {
                button.textContent = 'Copy failed';
                window.setTimeout(() => { button.innerHTML = original; }, 2200);
                return;
            }
            window.setTimeout(() => { button.innerHTML = original; }, 2200);
        });
    });
})();
