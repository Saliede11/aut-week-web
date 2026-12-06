/*
 * Connector glue. This file is appended to sync/library/lms scripts; loaded inside the portal page
 * by the user's bookmark. Communicates strictly via postMessage with the app tab it opens.
 */
(function () {
  var cs = document.currentScript;
  var base = cs && cs.src ? cs.src.replace(/[^\/]*$/, '') : '';
  if (!base) return;
  var APP = new URL(base).origin;
  var IS_LIB = location.host === 'digitallib.aut.ac.ir', IS_LMS = location.host === 'courses.aut.ac.ir';
  if (location.host !== 'food.aut.ac.ir' && !IS_LIB && !IS_LMS) {
    alert('برنامه هفتگی: لطفاً ابتدا یکی از سایت‌های دانشگاه (food.aut.ac.ir، courses.aut.ac.ir یا digitallib.aut.ac.ir) را باز کنید، وارد شوید و سپس این میان‌بر را بزنید.');
    return;
  }
  var TARGET = IS_LIB ? 'lib' : IS_LMS ? 'lms' : 'food';
  var w = window.__awW || window.open(base + '?bridge=' + Date.now(), 'autweek-app');
  if (!w) { alert('برنامه هفتگی: مرورگر جلوی باز شدن تب جدید را گرفت. اجازه Pop-up را بدهید و دوباره میان‌بر را بزنید.'); return; }
  function send(o) { try { o.aw = 1; o.target = TARGET; w.postMessage(o, APP); } catch (e) {} }

  var started = false;
  window.addEventListener('message', function (e) {
    if (e.origin !== APP || e.source !== w || !e.data || e.data.aw !== 1 || e.data.t !== 'hello' || started) return;
    started = true;
    var list = (e.data.places || []).filter(function (p) {
      return p && isFinite(Number(p.group)) && isFinite(Number(p.rest));
    }).slice(0, 20).map(function (p) {
      return { id: String(p.id), type: String(p.type), name: String(p.name), group: Number(p.group), rest: Number(p.rest) };
    });
    if (IS_LIB) window.__runLibrary(); else if (IS_LMS) window.__runLms(); else window.__runSync(list);
    var n = 0;
    (function poll() {
      var r = window.__syncRes;
      if (r) {
        if (r.error) send({ t: 'error', code: r.error, msg: r.detail || '' });
        else send({ t: 'result', data: r });
        return;
      }
      send({ t: 'progress', msg: window.__syncProg ? 'در حال خواندن: ' + window.__syncProg : 'در حال خواندن اطلاعات…' });
      if (++n > 400) { send({ t: 'error', code: 'FAIL', msg: 'زمان به‌روزرسانی تمام شد' }); return; }
      setTimeout(poll, 800);
    })();
  });
})();
