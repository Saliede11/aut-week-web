/*
 * Runs inside the reservation site's own page (same origin, the user's own login session).
 * READ ONLY: only view endpoints are called (the same ones the site's week buttons use).
 */
(function () {
  var BASE_PATHS = {
    groups: '/Reserves/GetRestaurantByPersonGroup',
    current: '/Reserves/GetCurrentReservePage',
    next: '/Reserves/GetNextReservePage'
  };

  function sleep(ms) { return new Promise(function (r) { setTimeout(r, ms); }); }
  function clean(s) { return String(s == null ? '' : s).replace(/\s+/g, ' ').trim(); }
  function enDigits(s) {
    return String(s == null ? '' : s)
      .replace(/[۰-۹]/g, function (d) { return String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)); })
      .replace(/[٠-٩]/g, function (d) { return String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)); });
  }
  function normFa(s) {
    return clean(enDigits(s))
      .replace(/ي/g, 'ی')
      .replace(/ك/g, 'ک')
      .replace(/\u200c/g, ' ')
      .replace(/\s+/g, ' ')
      .toLowerCase();
  }

  function csrfToken() {
    var el = document.querySelector('input[name="__RequestVerificationToken"]');
    if (el && el.value) return String(el.value);
    var m = document.querySelector('meta[name="__RequestVerificationToken"], meta[name="csrf-token"], meta[name="request-verification-token"]');
    if (m && m.content) return String(m.content);
    return '';
  }

  function snippet(t) {
    return clean(String(t || '')
      .replace(/<script[\s\S]*?<\/script>/gi, ' ')
      .replace(/<style[\s\S]*?<\/style>/gi, ' ')
      .replace(/<[^>]+>/g, ' '))
      .slice(0, 120);
  }

  function isSafeSameOriginPath(p) {
    if (!p || typeof p !== 'string') return false;
    try {
      var u = new URL(p, location.origin);
      if (u.origin !== location.origin) return false;
      var lp = u.pathname.toLowerCase();
      // READ-ONLY safety allowlist: never allow save/buy/delete/cancel/transfer actions
      if (/(save|submit|buy|pay|cancel|delete|remove|edit|update|add|order|credit|charge|transfer|logout|logoff|signout)/i.test(lp)) return false;
      return /(get|load|show|list|view|current|next|prev|week|reserve|restaurant|person|group|self)/i.test(lp);
    } catch (e) {
      return false;
    }
  }

  function normalizePath(p) {
    try {
      var u = new URL(p, location.origin);
      return u.pathname + (u.search || '');
    } catch (e) {
      return '';
    }
  }

  function pushUnique(arr, p) {
    var np = normalizePath(p);
    if (!np || !isSafeSameOriginPath(np)) return;
    if (arr.indexOf(np) < 0) arr.push(np);
  }

  function detectBasePrefix() {
    var segs = location.pathname.split('/').filter(Boolean);
    if (segs.length >= 2) {
      var idx = -1;
      for (var i = 0; i < segs.length; i++) {
        if (/^reserves?$/i.test(segs[i])) { idx = i; break; }
      }
      if (idx > 0) return '/' + segs.slice(0, idx).join('/');
    }
    return '';
  }

  function scanTextForEndpoints(txt, out) {
    if (!txt) return;
    var re = /['"`](\/[A-Za-z0-9_\/-]{3,120})['"`]/g;
    var m;
    while ((m = re.exec(txt)) !== null) {
      var p = m[1];
      if (!/reserve|restaur|persongroup|week/i.test(p)) continue;
      if (/getrestaurantbypersongroup|restaurant.*group|group.*restaurant/i.test(p)) pushUnique(out.groups, p);
      else if (/getcurrentreserve|current.*reserve|currentweek/i.test(p)) pushUnique(out.current, p);
      else if (/getnextreserve|next.*reserve|nextweek/i.test(p)) pushUnique(out.next, p);
      else if (/reserve/i.test(p)) pushUnique(out.other, p);
    }
  }

  var cachedEndpoints = null;
  async function discoverEndpoints() {
    if (cachedEndpoints) return cachedEndpoints;
    var out = {
      groups: [BASE_PATHS.groups],
      current: [BASE_PATHS.current],
      next: [BASE_PATHS.next],
      other: []
    };
    var prefix = detectBasePrefix();
    if (prefix) {
      pushUnique(out.groups, prefix + BASE_PATHS.groups);
      pushUnique(out.current, prefix + BASE_PATHS.current);
      pushUnique(out.next, prefix + BASE_PATHS.next);
    }
    // Check alternate singular /Reserve/ path too
    pushUnique(out.groups, '/Reserve/GetRestaurantByPersonGroup');
    pushUnique(out.current, '/Reserve/GetCurrentReservePage');
    pushUnique(out.next, '/Reserve/GetNextReservePage');

    // Scan inline scripts & attributes on current DOM
    document.querySelectorAll('script:not([src])').forEach(function (s) {
      scanTextForEndpoints(s.textContent || '', out);
    });
    document.querySelectorAll('[data-url], [action], [onclick], a[href]').forEach(function (el) {
      ['data-url', 'action', 'onclick', 'href'].forEach(function (attr) {
        var v = el.getAttribute(attr);
        if (v && /reserve|restaur|week|group/i.test(v)) scanTextForEndpoints(v, out);
      });
    });

    // Scan a few same-origin external scripts if they look relevant
    var srcs = [];
    document.querySelectorAll('script[src]').forEach(function (s) {
      try {
        var u = new URL(s.getAttribute('src'), location.origin);
        if (u.origin !== location.origin) return;
        if (/(reserve|food|app|site|main|custom|script|bundle)/i.test(u.pathname) && !/(jquery|bootstrap|popper|moment|select2|fontawesome|chart|dataTable)/i.test(u.pathname)) {
          srcs.push(u.href);
        }
      } catch (e) {}
    });
    for (var i = 0; i < Math.min(srcs.length, 4); i++) {
      try {
        var r = await fetch(srcs[i], { credentials: 'include' });
        if (r.ok) scanTextForEndpoints(await r.text(), out);
      } catch (e) {}
    }

    cachedEndpoints = out;
    return out;
  }

  async function rawRequest(path, params, method, withCsrfHeader) {
    var m = method || 'POST';
    var bodyParams = Object.assign({}, params);
    var headers = {
      'Accept': 'text/html,application/json,text/plain,*/*;q=0.8',
      'X-Requested-With': 'XMLHttpRequest'
    };
    var tok = csrfToken();
    if (tok) {
      if (!bodyParams.__RequestVerificationToken) bodyParams.__RequestVerificationToken = tok;
      if (withCsrfHeader) headers['RequestVerificationToken'] = tok;
    }
    var opts = { method: m, credentials: 'include', headers: headers };
    var url = path;
    if (m === 'POST') {
      headers['Content-Type'] = 'application/x-www-form-urlencoded; charset=UTF-8';
      opts.body = new URLSearchParams(bodyParams).toString();
    } else {
      var qs = new URLSearchParams(bodyParams).toString();
      if (qs) url = path + (path.indexOf('?') >= 0 ? '&' : '?') + qs;
    }
    var r = await fetch(url, opts);
    if (r.redirected && r.url.indexOf(location.host) < 0) throw new Error('LOGIN');
    if (!r.ok) {
      var detail = '';
      if (r.status === 401 || r.status === 403 || r.status === 405) {
        try { detail = snippet(await r.text()); } catch (e) {}
      }
      var err = new Error('HTTP ' + r.status + (detail ? ' (' + detail + ')' : ''));
      err.status = r.status;
      throw err;
    }
    return await r.text();
  }

  async function callWithFallback(candidates, params) {
    var lastErr = null;
    for (var i = 0; i < candidates.length; i++) {
      var path = candidates[i];
      try {
        return { path: path, text: await rawRequest(path, params, 'POST', false) };
      } catch (e) {
        if (String(e && e.message) === 'LOGIN') throw e;
        lastErr = e;
        // If CSRF header might be required on 400/403, try once with header
        if (csrfToken() && e && (e.status === 400 || e.status === 403)) {
          try {
            return { path: path, text: await rawRequest(path, params, 'POST', true) };
          } catch (e2) {
            if (String(e2 && e2.message) === 'LOGIN') throw e2;
            lastErr = e2;
          }
        }
        // If server changed endpoint from POST to GET (405 / 403), try GET on same candidate
        if (e && (e.status === 405 || e.status === 403)) {
          try {
            var gt = await rawRequest(path, params, 'GET', false);
            if (findReserveTable(new DOMParser().parseFromString(htmlOf(gt), 'text/html')) || candidates === cachedGroupsRef) {
              return { path: path, text: gt };
            }
          } catch (e3) {
            if (String(e3 && e3.message) === 'LOGIN') throw e3;
          }
        }
      }
    }
    throw lastErr || new Error('NO_ENDPOINT');
  }
  var cachedGroupsRef = null;

  function findStr(v) {
    if (typeof v === 'string') {
      if (/(summeryTable|summaryTable|TimeMeal|summeryTd|summaryTd)/i.test(v)) return v;
      return null;
    }
    if (v && typeof v === 'object') {
      for (var k in v) { var f = findStr(v[k]); if (f) return f; }
    }
    return null;
  }
  function htmlOf(t) {
    if (/(summeryTable|summaryTable|TimeMeal|summeryTd|summaryTd)/i.test(t)) return t;
    try { var f = findStr(JSON.parse(t)); if (f) return f; } catch (e) {}
    return t;
  }

  var DATE_RE = /(1[34]\d\d)\/(\d\d)\/(\d\d)/;

  function findReserveTable(doc) {
    var t = doc.querySelector('table.summeryTable, table.summaryTable');
    if (t) return t;
    var tables = doc.querySelectorAll('table');
    for (var i = 0; i < tables.length; i++) {
      var tb = tables[i];
      if (tb.querySelector('.TimeMeal, .summeryTd, .summaryTd')) return tb;
      var tx = normFa(tb.textContent || '');
      if (tx.indexOf('شنبه') >= 0 && tx.indexOf('چهارشنبه') >= 0 && /(صبحانه|ناهار|شام|\d{1,2}:\d{2})/.test(tx)) {
        return tb;
      }
    }
    return null;
  }

  function weekDates(doc, table) {
    var out = [];
    doc.querySelectorAll('#TopDateDiv .backWeek1, #TopDateDiv [class*="date" i]').forEach(function (el) {
      var m = DATE_RE.exec(enDigits(el.textContent));
      if (m && out.indexOf(m[0]) < 0) out.push(m[0]);
    });
    if (out.length !== 7) {
      out = [];
      doc.querySelectorAll('.PhoneView .dayContainer .date').forEach(function (el) {
        var m = DATE_RE.exec(enDigits(el.textContent));
        if (m) out.push(m[0]);
      });
    }
    if (out.length !== 7 && table) {
      out = [];
      table.querySelectorAll('thead th, thead td, tr:first-child th, tr:first-child td').forEach(function (el) {
        var m = DATE_RE.exec(enDigits(el.textContent));
        if (m) out.push(m[0]);
      });
    }
    if (out.length !== 7) {
      out = [];
      var allDates = enDigits(doc.body ? doc.body.textContent : '').match(/1[34]\d\d\/\d\d\/\d\d/g) || [];
      for (var i = 0; i < allDates.length; i++) {
        if (out.indexOf(allDates[i]) < 0) out.push(allDates[i]);
        if (out.length === 7) break;
      }
    }
    return out.length === 7 ? out : null;
  }

  function reservedFoods(doc) {
    var map = {};
    var dv = doc.querySelector('.DesktopView') || doc;
    var names = [];
    dv.querySelectorAll('.reserveFoodMeal .TimeMeal').forEach(function (e) { names.push(clean(e.textContent)); });
    var blocks = dv.querySelectorAll('.WeekMeal');
    if (names.length && blocks.length === names.length * 7) {
      blocks.forEach(function (b, k) {
        var meal = names[Math.floor(k / 7)];
        var dm = DATE_RE.exec(enDigits((b.querySelector('#DateDiv, [id*="Date" i]') || {}).textContent || ''));
        if (!dm) return;
        b.querySelectorAll('input.reserveFoodCheckBox, input[type="checkbox"]').forEach(function (cb) {
          if (!cb.hasAttribute('checked') && !cb.checked) return;
          var wrap = cb.closest('.reserveFoodFoodDiv') || cb.parentElement;
          var lab = wrap && (wrap.querySelector('label.reserveFoodCheckBox') || wrap.querySelector('label'));
          if (!lab) return;
          var c = lab.cloneNode(true);
          c.querySelectorAll('span, label').forEach(function (x) { x.remove(); });
          var name = clean(c.textContent);
          if (!name) return;
          var key = dm[0] + '|' + normFa(meal);
          (map[key] = map[key] || []).push(name);
        });
      });
    }
    return map;
  }

  function inferColor(td, tipText) {
    var cls = clean(td.className);
    var m = /background-([a-z]+)/i.exec(cls);
    if (m) return cls;
    var st = String(td.getAttribute('style') || '').toLowerCase();
    var tx = normFa(tipText + ' ' + td.textContent);
    if (/(rgb\(\s*255|orange|#f[56789a]|#e67|#d97|مصرف شده|تحویل گرفته)/.test(st + ' ' + tx)) return (cls + ' background-orange').trim();
    if (/(green|rgb\(\s*0,\s*128|#28a|#198|#008|#22c|مصرف نشده|فراموش)/.test(st + ' ' + tx)) return (cls + ' background-green').trim();
    if (/(blue|rgb\(\s*0,\s*0|#007|#0d6|#219|#3b8|#1d4|رزرو شده|رزرو)/.test(st + ' ' + tx)) return (cls + ' background-blue').trim();
    return cls;
  }

  function parseWeek(text) {
    var doc = new DOMParser().parseFromString(htmlOf(text), 'text/html');
    var table = findReserveTable(doc);
    if (!table) return null;
    var dates = weekDates(doc, table);
    var foods = reservedFoods(doc);
    var items = [];
    table.querySelectorAll('tr').forEach(function (tr) {
      var lab = tr.querySelector('td.TimeMeal, th.TimeMeal');
      if (!lab) {
        var first = tr.querySelector('td, th');
        if (first && /(صبحانه|ناهار|شام|افطاری|سحری|\d{1,2}:\d{2})/.test(enDigits(first.textContent))) {
          var restCells = tr.querySelectorAll('td.summeryTd, td.summaryTd, td');
          if (restCells.length >= 7) lab = first;
        }
      }
      if (!lab) return;
      var label = clean(lab.textContent);
      var cells = tr.querySelectorAll('td.summeryTd, td.summaryTd');
      if (!cells.length) {
        var allTds = Array.prototype.slice.call(tr.querySelectorAll('td'));
        cells = allTds.filter(function (c) { return c !== lab; }).slice(0, 7);
      }
      for (var i = 0; i < cells.length && i < 7; i++) {
        var td = cells[i];
        var tip = td.querySelector('.mytooltiptext, [class*="tooltip" i]');
        var tipText = clean((tip ? tip.textContent : '') || td.getAttribute('title') || td.getAttribute('data-original-title') || '');
        var cellText = normFa(td.textContent || '');
        var colored = /background-/i.test(td.className) || /background(-color)?\s*:/i.test(String(td.getAttribute('style') || ''));
        var statusHit = /(رزرو شده|مصرف شده|مصرف نشده|تحویل گرفته|فراموش)/.test(normFa(tipText) + ' ' + cellText);
        if (!colored && !statusHit && (!tipText || normFa(tipText) === 'خالی')) continue;
        if (normFa(tipText) === 'خالی' && !statusHit) continue;
        var it = { day: i, label: label, tip: tipText, cls: inferColor(td, tipText) };
        if (dates) {
          it.date = dates[i];
          var f = foods[dates[i] + '|' + normFa(label)];
          if (f) it.food = f.join(' + ');
        }
        items.push(it);
      }
    });
    return { dates: dates, start: dates ? dates[0] : '', items: items };
  }

  function diagSnapshot() {
    var selects = [];
    document.querySelectorAll('select').forEach(function (s) {
      var opts = [];
      s.querySelectorAll('option').forEach(function (o) {
        if (opts.length < 25) opts.push({ v: String(o.value || ''), t: clean(o.textContent).slice(0, 40) });
      });
      selects.push({ id: s.id || '', name: s.name || '', count: s.options ? s.options.length : opts.length, sample: opts.slice(0, 8) });
    });
    var navLinks = [];
    document.querySelectorAll('a[href], button[onclick], [data-url]').forEach(function (el) {
      if (navLinks.length >= 25) return;
      var href = el.getAttribute('href') || el.getAttribute('data-url') || el.getAttribute('onclick') || '';
      var text = clean(el.textContent).replace(/\d{5,}/g, '***').slice(0, 40);
      if (!href && !text) return;
      var safeHref = href.split('?')[0].slice(0, 80);
      if (/^(javascript:#?|#)$/i.test(safeHref) && !el.getAttribute('onclick')) return;
      navLinks.push({ t: text, h: safeHref });
    });
    var bodyTxt = snippet(document.body ? document.body.innerHTML : '').replace(/\d{5,}/g, '***').slice(0, 220);
    var eps = cachedEndpoints || { groups: [], current: [], next: [], other: [] };
    return {
      path: location.pathname,
      title: clean(document.title || '').slice(0, 80),
      hasTable: !!findReserveTable(document),
      tableClass: (findReserveTable(document) || {}).className || '',
      hasCsrf: !!csrfToken(),
      textSample: bodyTxt,
      navLinks: navLinks,
      selects: selects,
      discovered: {
        groups: eps.groups,
        current: eps.current,
        next: eps.next,
        other: eps.other.slice(0, 10)
      }
    };
  }

  window.__runSync = function (places) {
    window.__syncRes = null;
    window.__syncProg = '';
    (async function () {
      try {
        if (location.host.indexOf('food.aut.ac.ir') < 0) {
          window.__syncRes = { error: 'LOGIN', detail: 'صفحه فعلی: ' + location.host };
          return;
        }
        var eps = await discoverEndpoints();
        cachedGroupsRef = eps.groups;
        var res = { syncedAt: Date.now(), places: [], errors: [], weekStart: '' };
        var lastBase = null, lastGroup = null, authFailCount = 0;
        var workingCurrent = eps.current.slice();
        var workingNext = eps.next.slice();
        var workingGroups = eps.groups.slice();

        for (var i = 0; i < places.length; i++) {
          var p = places[i];
          window.__syncProg = p.name;
          try {
            var base = { personGroupId: String(p.group), restId: String(p.rest), isKiosk: 'false' };
            lastBase = base;
            if (lastGroup !== p.group) {
              try {
                var gr = await callWithFallback(workingGroups, { personGroupId: String(p.group) });
                workingGroups = [gr.path].concat(workingGroups.filter(function (x) { return x !== gr.path; }));
                lastGroup = p.group;
              } catch (ge) {
                if (String(ge && ge.message) === 'LOGIN') throw ge;
              }
            }
            var r0 = await callWithFallback(workingCurrent, base);
            workingCurrent = [r0.path].concat(workingCurrent.filter(function (x) { return x !== r0.path; }));
            var w0 = parseWeek(r0.text);
            if (w0 === null) throw new Error('NOTABLE ' + snippet(r0.text));
            var weeks = [{ offset: 0, start: w0.start, items: w0.items }];
            if (!res.weekStart && w0.start) res.weekStart = w0.start;
            try {
              var r1 = await callWithFallback(workingNext, base);
              workingNext = [r1.path].concat(workingNext.filter(function (x) { return x !== r1.path; }));
              var w1 = parseWeek(r1.text);
              if (w1 === null) {
                res.errors.push(p.name + ' (هفته بعد): NOTABLE');
              } else if (w0.start && w1.start && w0.start === w1.start) {
                res.errors.push(p.name + ' (هفته بعد): هفتهٔ بعد با این هفته یکسان برگشت (' + w0.start + ')');
              } else {
                weeks.push({ offset: 1, start: w1.start, items: w1.items });
              }
            } catch (e1) {
              res.errors.push(p.name + ' (هفته بعد): ' + String(e1 && e1.message ? e1.message : e1));
            }
            lastGroup = p.group;
            res.places.push({ id: p.id, type: p.type, name: p.name, weeks: weeks });
          } catch (e) {
            var m = String(e && e.message ? e.message : e);
            if (e && (e.status === 401 || e.status === 403)) authFailCount++;
            if (res.places.length === 0 && (m === 'LOGIN' || m.indexOf('NOTABLE') === 0) && i === 0) {
              window.__syncRes = { error: 'LOGIN', detail: m, diag: diagSnapshot() };
              return;
            }
            res.errors.push(p.name + ': ' + m);
          }
          await sleep(300);
        }
        if (lastBase && res.places.length > 0) {
          try { await rawRequest(workingCurrent[0], lastBase, 'POST', false); } catch (e) {}
        }
        if (places.length > 0 && res.places.length === 0) {
          if (authFailCount === places.length) res.authError = true;
          res.diag = diagSnapshot();
        }
        window.__syncRes = res;
      } catch (e) {
        window.__syncRes = { error: 'FAIL', detail: String(e && e.message ? e.message : e), diag: diagSnapshot() };
      }
    })();
  };

  window.__parseWeek = parseWeek;
  window.__foodDiag = diagSnapshot;
  window.__normFa = normFa;
})();
