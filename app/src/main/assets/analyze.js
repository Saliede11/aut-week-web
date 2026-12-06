/*
 * Read-only structure capture for diagnostics.
 */
(function () {
  window.__runAnalyze = function (target) {
    try {
      var scripts = Array.from(document.querySelectorAll('script')).map(function (s) {
        return { src: s.src || null, len: (s.textContent || '').length };
      });
      var forms = Array.from(document.querySelectorAll('form')).map(function (f) {
        return {
          action: f.action || '',
          method: f.method || '',
          inputs: Array.from(f.querySelectorAll('input,select,button')).map(function (el) {
            return { tag: el.tagName, type: el.type || '', name: el.name || '', id: el.id || '', cls: el.className || '' };
          })
        };
      });
      var tables = Array.from(document.querySelectorAll('table')).map(function (t) {
        return {
          id: t.id || '',
          cls: t.className || '',
          rows: t.querySelectorAll('tr').length,
          sampleHtml: t.outerHTML.slice(0, 6000)
        };
      });
      var report = {
        target: target,
        capturedAt: new Date().toISOString(),
        url: location.href,
        title: document.title,
        scripts: scripts,
        forms: forms,
        tables: tables,
        bodySnippet: (document.body ? document.body.innerHTML : '').slice(0, 12000)
      };
      window.__syncRes = { ok: true, report: report };
    } catch (e) {
      window.__syncRes = { error: 'FAIL', detail: String(e && e.message ? e.message : e) };
    }
  };
})();
