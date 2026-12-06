/*
 * Web edition: gives the shared UI the same `Native` object the Android / iOS apps have.
 *
 * How data gets in (nothing ever goes through a server):
 *  1. The user opens food.aut.ac.ir in their own browser and signs in.
 *  2. They tap the AutWeek bookmark ("connector"). It runs bridge-xxxx.js INSIDE the site's page
 *     (same origin, the user's own session) and opens this app in a new tab.
 *  3. This tab asks the site tab for the data with window.postMessage and only accepts answers that come
 *     from https://food.aut.ac.ir and from the tab that opened it.
 */
(function () {
  var FOOD = 'https://food.aut.ac.ir';
  var LIB = 'https://digitallib.aut.ac.ir';
  var LMS = 'https://courses.aut.ac.ir';
  var KEY = 'aut-weekly-planner-web-state';
  var ua = navigator.userAgent || '';
  var ios = /iPad|iPhone|iPod/.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

  // ---- Telegram Mini App?  (Telegram's own script, loaded only when launched from Telegram, provides window.Telegram.WebApp)
  var TGW = null;
  try { if (window.Telegram && Telegram.WebApp && typeof Telegram.WebApp.initData === 'string' && Telegram.WebApp.initData.length > 20) TGW = Telegram.WebApp; } catch (e) {}
  if (TGW) {
    try { if (TGW.onEvent) TGW.onEvent('themeChanged', function () { emit({ t: 'tgtheme' }); }); } catch (e) {}
    try { TGW.ready(); TGW.expand(); if (TGW.isVersionAtLeast && TGW.isVersionAtLeast('7.7') && TGW.disableVerticalSwipes) TGW.disableVerticalSwipes(); } catch (e) {}
  }

  // ---- browser tab paired with a Mini App (link made by the Mini App: ...#tg=<pairing id>.<key>)
  var PAIR_KEY = 'aw-pair', pairedNow = false;
  if (!TGW && window.AwRelay) {
    var fp = window.AwRelay.parseFragment(location.hash);
    if (fp) {
      try { localStorage.setItem(PAIR_KEY, JSON.stringify(fp)); pairedNow = true; } catch (e) {}
      try { history.replaceState(null, '', location.pathname + location.search); } catch (e) {}
    }
  }
  function getPair() {
    try {
      var p = JSON.parse(localStorage.getItem(PAIR_KEY) || 'null');
      if (!p || !/^[0-9a-f]{32}$/.test(p.p) || typeof p.k !== 'string') return null;
      if (Date.now() - (p.t || 0) > 24 * 3600 * 1000) { localStorage.removeItem(PAIR_KEY); return null; }
      return p;
    } catch (e) { return null; }
  }
  var pendingPush = false, pushT = null;
  function pushNow() {
    var pair = getPair(); if (!pair || !window.AwRelay) return;
    var st; try { st = JSON.parse(localStorage.getItem(KEY) || ''); } catch (e) { return; }
    if (!st) return;
    var snap = { v: 1, at: Date.now(), connected: !!st.connected, lastSync: st.lastSync || 0, imports: st.imports || [], lib: st.lib || null, lms: st.lms || null };
    window.AwRelay.seal(pair, snap).then(function (b) { return window.AwRelay.put(pair, b); }).then(function (r) {
      emit({ t: 'tgpush', ok: !!r.ok, error: r.ok ? '' : String((r.body && r.body.error) || 'network') });
    }).catch(function () { emit({ t: 'tgpush', ok: false, error: 'crypto' }); });
  }

  var isBridge = false;
  try { isBridge = !!window.opener && /(^|[?&])bridge=/.test(location.search); } catch (e) {}
  if (isBridge) { try { history.replaceState(null, '', location.pathname); } catch (e) {} }

  var timer = null, gotReply = false;
  function emit(ev) { if (typeof window.onNative === 'function') window.onNative(ev); }
  function watchdog(ms) {
    clearTimeout(timer);
    timer = setTimeout(function () {
      emit({ t: 'error', code: 'NETWORK', msg: 'میان‌بر در صفحهٔ سایت پاسخ نداد. تب سایت رزرو را بررسی کنید و دوباره میان‌بر را بزنید.' });
    }, ms);
  }

  window.addEventListener('message', function (e) {
    if ((e.origin !== FOOD && e.origin !== LIB && e.origin !== LMS) || !window.opener || e.source !== window.opener) return;
    var d = e.data;
    if (!d || d.aw !== 1) return;
    gotReply = true;
    watchdog(90000);
    var tg = d.target === 'lib' ? 'lib' : d.target === 'lms' ? 'lms' : 'food';
    if (d.t === 'progress') emit({ t: 'progress', msg: String(d.msg || ''), web: true, target: tg });
    else if (d.t === 'result') { clearTimeout(timer); if (getPair()) pendingPush = true; emit({ t: 'done', data: d.data || {}, target: tg }); }
    else if (d.t === 'error') { clearTimeout(timer); emit({ t: 'error', code: String(d.code || 'FAIL'), msg: String(d.msg || ''), target: tg }); }
  });

  function ascii(s) {
    return s.replace(/[^\x00-\x7f]/g, function (c) { return '\\u' + ('0000' + c.charCodeAt(0).toString(16)).slice(-4); });
  }

  window.Native = {
    web: true,
    getState: function () { try { return localStorage.getItem(KEY) || ''; } catch (e) { return ''; } },
    setState: function (s) {
      try { localStorage.setItem(KEY, String(s)); } catch (e) {}
      if (pendingPush) { clearTimeout(pushT); pushT = setTimeout(function () { pendingPush = false; pushNow(); }, 700); }
    },
    version: function () { return '1.0 (' + (TGW ? 'tg' : 'web') + ')'; },
    platform: function () { return TGW ? (TGW.platform === 'ios' ? 'ios' : 'android') : (ios ? 'ios' : 'android'); },
    tg: !!TGW,
    tgInit: function () { return TGW ? TGW.initData : ''; },
    tgMeta: function () { return TGW ? { platform: String(TGW.platform || 'tg'), os: 'TG ' + String(TGW.version || ''), app: '1.0' } : null; },
    tgDark: function () { return !!TGW && TGW.colorScheme === 'dark'; },
    // make Telegram's own bars the same colour as the page (no seam between the header and the app)
    tgChrome: function (bg) {
      if (!TGW || !/^#[0-9a-f]{6}$/i.test(bg || '')) return;
      try { if (TGW.isVersionAtLeast && TGW.isVersionAtLeast('6.9')) { TGW.setHeaderColor(bg); TGW.setBackgroundColor(bg); } } catch (e) {}
      try { if (TGW.isVersionAtLeast && TGW.isVersionAtLeast('7.10') && TGW.setBottomBarColor) TGW.setBottomBarColor(bg); } catch (e) {}
    },
    tgOpenLink: function (u) { try { TGW.openLink(String(u)); return true; } catch (e) { return false; } },
    tgPaired: function () { return !TGW && !!getPair(); },
    tgJustPaired: function () { var v = pairedNow; pairedNow = false; return v; },
    tgUnpair: function () { try { localStorage.removeItem(PAIR_KEY); } catch (e) {} },
    setTheme: function () {},
    bridgeMode: function () { return isBridge; },
    openLogin: function (u) { try { window.open(String(u || FOOD + '/'), '_blank'); } catch (e) {} },
    startSync: function (j) {
      if (!isBridge || !window.opener) {
        emit({ t: 'error', code: 'NOBRIDGE', msg: 'برای به‌روزرسانی، میان‌بر را در صفحهٔ سایت رزرو بزنید.' });
        return;
      }
      var places = [];
      try { places = JSON.parse(j); } catch (e) {}
      // the connector may still be loading in the site tab, so ask again until it answers
      var tries = 0;
      (function hello() {
        if (gotReply || ++tries > 30) return;
        [FOOD, LIB, LMS].forEach(function (o) { try { window.opener.postMessage({ aw: 1, t: 'hello', places: places }, o); } catch (e) {} });
        setTimeout(hello, 800);
      })();
      watchdog(25000);
    },
    startLibSync: function () { this.startSync('[]'); },
    startLmsSync: function () { this.startSync('[]'); },
    analyzeLms: function () { emit({ t: 'error', code: 'FAIL', msg: 'تحلیل ساختار فقط در اپ اندروید ممکن است.' }); },
    analyzeLib: function () { emit({ t: 'error', code: 'FAIL', msg: 'تحلیل ساختار فقط در اپ اندروید ممکن است.' }); },
    logoutSite: function () {},
    analyze: function () { emit({ t: 'error', code: 'FAIL', msg: 'تحلیل ساختار فقط در اپ اندروید ممکن است.' }); },
    logout: function () {},
    // the bookmark (javascript: URL) that loads the connector, pinned to its exact content with SRI
    bridgeCode: function () {
      var m = document.querySelector('meta[name="aw-bridge"]');
      if (!m) return '';
      var src = new URL(m.getAttribute('content'), location.href).href;
      var sri = m.getAttribute('data-sri') || '';
      var baseUrl = src.replace(/[^\/]*$/, '');
      var js = "(function(){var w=window.open(" + JSON.stringify(baseUrl) + "+'?bridge='+Date.now(),'autweek-app');" +
        "if(!w){alert('AutWeek: the new tab was blocked. Allow pop-ups and try again.');return}window.__awW=w;" +
        "var s=document.createElement('script');s.src=" + JSON.stringify(src) +
        ";s.integrity=" + JSON.stringify(sri) + ";s.crossOrigin='anonymous';" +
        "s.onerror=function(){alert('AutWeek: connector failed to load. Make a new bookmark from the app.')};" +
        "(document.head||document.documentElement).appendChild(s)})();";
      return 'javascript:' + ascii(js);
    }
  };

  if ('serviceWorker' in navigator && location.protocol === 'https:') {
    window.addEventListener('load', function () { navigator.serviceWorker.register('sw.js').catch(function () {}); });
  }
})();
