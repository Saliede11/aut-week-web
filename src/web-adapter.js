/*
 * Web & Telegram Mini App adapter: provides the unified `Native` bridge for the UI.
 */
(function () {
  var FOOD = 'https://food.aut.ac.ir';
  var LIB = 'https://digitallib.aut.ac.ir';
  var LMS = 'https://courses.aut.ac.ir';
  var KEY = 'aut-weekly-planner-web-state';
  var ua = navigator.userAgent || '';
  var ios = /iPad|iPhone|iPod/.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  var android = /Android/i.test(ua);

  // ---- Telegram Mini App integration (with hash/sessionStorage fallback when telegram.org is blocked)
  var TG_SS_KEY = 'aw_tg_init_v1';
  function parseHashParams(h) {
    var out = {};
    var raw = String(h || '').replace(/^#/, '');
    if (!raw) return out;
    raw.split('&').forEach(function (part) {
      if (!part) return;
      var idx = part.indexOf('=');
      var k = idx < 0 ? part : part.slice(0, idx);
      var v = idx < 0 ? '' : part.slice(idx + 1);
      try { k = decodeURIComponent(k); } catch (e) {}
      try { v = decodeURIComponent(v); } catch (e) {}
      out[k] = v;
    });
    return out;
  }
  function liveTg() {
    try {
      if (window.Telegram && Telegram.WebApp && typeof Telegram.WebApp.initData === 'string' && Telegram.WebApp.initData.length > 20) {
        return Telegram.WebApp;
      }
    } catch (e) {}
    return null;
  }
  var tgFallback = null;
  (function initTgFallback() {
    var hp = {};
    try { hp = parseHashParams(location.hash); } catch (e) {}
    if (typeof hp.tgWebAppData === 'string' && hp.tgWebAppData.length > 20) {
      tgFallback = {
        initData: hp.tgWebAppData,
        version: String(hp.tgWebAppVersion || ''),
        platform: String(hp.tgWebAppPlatform || ''),
        themeParams: null
      };
      try { if (hp.tgWebAppThemeParams) tgFallback.themeParams = JSON.parse(hp.tgWebAppThemeParams); } catch (e) {}
      try { sessionStorage.setItem(TG_SS_KEY, JSON.stringify(tgFallback)); } catch (e) {}
      return;
    }
    try {
      var saved = JSON.parse(sessionStorage.getItem(TG_SS_KEY) || 'null');
      if (saved && typeof saved.initData === 'string' && saved.initData.length > 20) { tgFallback = saved; return; }
    } catch (e) {}
    try {
      var official = JSON.parse(sessionStorage.getItem('__telegram__initParams') || 'null');
      if (official && typeof official.tgWebAppData === 'string' && official.tgWebAppData.length > 20) {
        var tp = null;
        try { if (official.tgWebAppThemeParams) tp = JSON.parse(official.tgWebAppThemeParams); } catch (e) {}
        tgFallback = {
          initData: official.tgWebAppData,
          version: String(official.tgWebAppVersion || ''),
          platform: String(official.tgWebAppPlatform || ''),
          themeParams: tp
        };
      }
    } catch (e) {}
  })();
  var TGW = liveTg();
  if (TGW) {
    try {
      TGW.ready();
      TGW.expand();
      if (TGW.isVersionAtLeast && TGW.isVersionAtLeast('7.7') && TGW.disableVerticalSwipes) {
        TGW.disableVerticalSwipes();
      }
    } catch (e) {}
  } else if (tgFallback) {
    try {
      if (window.TelegramWebviewProxy && TelegramWebviewProxy.postEvent) {
        TelegramWebviewProxy.postEvent('web_app_ready', '');
        TelegramWebviewProxy.postEvent('web_app_expand', '');
      }
    } catch (e) {}
  }
  var hasTg = !!(TGW || tgFallback);

  // ---- Browser tab paired with a Telegram Mini App (...#tg=<pair.p>.<pair.k>)
  var PAIR_KEY = 'aw-pair', pairedNow = false;
  if (!hasTg && window.AwRelay) {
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
    var snap = {
      v: 1, at: Date.now(),
      connected: !!st.connected, lastSync: st.lastSync || 0, imports: st.imports || [],
      lib: st.lib || null, lms: st.lms || null
    };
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
      emit({ t: 'error', code: 'NETWORK', msg: 'میان‌بر در صفحهٔ سایت پاسخ نداد. تب سایت دانشگاه را بررسی کنید و دوباره میان‌بر را بزنید.' });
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
    version: function () { return '1.0 (' + ((liveTg() || tgFallback) ? 'tg' : 'web') + ')'; },
    platform: function () {
      var w = liveTg() || tgFallback;
      return w && w.platform ? (w.platform === 'ios' ? 'ios' : 'android') : (ios ? 'ios' : 'android');
    },
    deviceKind: function () { return ios ? 'ios' : android ? 'android' : 'desktop'; },
    tg: hasTg,
    tgInit: function () { var w = liveTg(); return w ? w.initData : (tgFallback ? tgFallback.initData : ''); },
    tgMeta: function () { var w = liveTg() || tgFallback; return w ? { platform: String(w.platform || 'tg'), os: 'TG ' + String(w.version || ''), app: '1.0' } : null; },
    tgDark: function () {
      var w = liveTg();
      if (w) return w.colorScheme === 'dark';
      if (!tgFallback) return false;
      var bg = tgFallback.themeParams && tgFallback.themeParams.bg_color;
      if (typeof bg === 'string' && /^#[0-9a-f]{6}$/i.test(bg)) {
        var r = parseInt(bg.slice(1, 3), 16), g = parseInt(bg.slice(3, 5), 16), b = parseInt(bg.slice(5, 7), 16);
        return (r * 299 + g * 587 + b * 114) / 1000 < 128;
      }
      try { return !!(window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches); } catch (e) { return false; }
    },
    tgOpenLink: function (u) {
      var w = liveTg();
      if (w && w.openLink) { try { w.openLink(String(u)); return true; } catch (e) {} }
      try { return !!window.open(String(u), '_blank'); } catch (e) { return false; }
    },
    tgHaptic: function (kind) {
      try {
        var w = liveTg();
        if (w && w.HapticFeedback) {
          if (kind === 'success' || kind === 'error' || kind === 'warning') w.HapticFeedback.notificationOccurred(kind);
          else w.HapticFeedback.impactOccurred('light');
        }
      } catch (e) {}
    },
    tgPaired: function () { return !hasTg && !!getPair(); },
    tgJustPaired: function () { var v = pairedNow; pairedNow = false; return v; },
    tgUnpair: function () { try { localStorage.removeItem(PAIR_KEY); } catch (e) {} },
    setTheme: function (dark) {
      try {
        var bg = dark ? '#0a0b10' : '#f4f5fa';
        var bar = dark ? '#151620' : '#ffffff';
        var meta = document.querySelector('meta[name="theme-color"]');
        if (meta) meta.setAttribute('content', bg);
        var w = liveTg();
        if (w) {
          if (w.setHeaderColor) w.setHeaderColor(bg);
          if (w.setBackgroundColor) w.setBackgroundColor(bg);
          if (w.setBottomBarColor) w.setBottomBarColor(bar);
        }
      } catch (e) {}
    },
    bridgeMode: function () { return isBridge; },
    openLogin: function (u) { try { window.open(String(u || FOOD + '/'), '_blank'); } catch (e) {} },
    startSync: function (j) {
      if (!isBridge || !window.opener) {
        emit({ t: 'error', code: 'NOBRIDGE', msg: 'برای به‌روزرسانی، میان‌بر را در صفحهٔ سایت دانشگاه بزنید.' });
        return;
      }
      var places = [];
      try { places = JSON.parse(j); } catch (e) {}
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
    window.addEventListener('load', function () {
      navigator.serviceWorker.register('sw.js', { updateViaCache: 'none' }).then(function (reg) {
        try { reg.update(); } catch (e) {}
      }).catch(function () {});
    });
  }
})();
