/*
 * Runs inside the reservation site's own page (same origin, the user's own login session).
 * READ ONLY: only view endpoints are called (the same ones the site's week buttons use).
 */
(function () {
  var ALLOWED = [
    '/Reserves/GetCurrentReservePage',
    '/Reserves/GetNextReservePage',
    '/Reserves/GetRestaurantByPersonGroup'
  ];

  function sleep(ms) { return new Promise(function (r) { setTimeout(r, ms); }); }
  function clean(s) { return String(s == null ? '' : s).replace(/\s+/g, ' ').trim(); }

  function csrfToken() {
    var el = document.querySelector('input[name="__RequestVerificationToken"]');
    if (el && el.value) return String(el.value);
    var m = document.querySelector('meta[name="__RequestVerificationToken"], meta[name="csrf-token"]');
    if (m && m.content) return String(m.content);
    return '';
  }

  function snippet(t) {
    return clean(String(t || '').replace(/<script[\s\S]*?<\/script>/gi, ' ').replace(/<style[\s\S]*?<\/style>/gi, ' ').replace(/<[^>]+>/g, ' ')).slice(0, 120);
  }

  async function post(path, params) {
    if (ALLOWED.indexOf(path) < 0) throw new Error('BLOCKED ' + path);
    var bodyParams = Object.assign({}, params);
    var headers = {
      'Accept': 'text/html,application/json,*/*;q=0.8',
      'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
      'X-Requested-With': 'XMLHttpRequest'
    };
    var tok = csrfToken();
    if (tok) {
      if (!bodyParams.__RequestVerificationToken) bodyParams.__RequestVerificationToken = tok;
      headers['RequestVerificationToken'] = tok;
    }
    var r = await fetch(path, {
      method: 'POST',
      credentials: 'include',
      headers: headers,
      body: new URLSearchParams(bodyParams).toString()
    });
    if (r.redirected && r.url.indexOf(location.host) < 0) throw new Error('LOGIN');
    if (!r.ok) {
      var detail = '';
      if (r.status === 401 || r.status === 403) {
        try { detail = snippet(await r.text()); } catch (e) {}
      }
      var err = new Error('HTTP ' + r.status + (detail ? ' (' + detail + ')' : ''));
      err.status = r.status;
      throw err;
    }
    return await r.text();
  }

  function findStr(v) {
    if (typeof v === 'string') return v.indexOf('summeryTable') >= 0 ? v : null;
    if (v && typeof v === 'object') {
      for (var k in v) { var f = findStr(v[k]); if (f) return f; }
    }
    return null;
  }
  function htmlOf(t) {
    if (t.indexOf('summeryTable') >= 0) return t;
    try { var f = findStr(JSON.parse(t)); if (f) return f; } catch (e) {}
    return t;
  }

  var DATE_RE = /(1[34]\d\d)\/(\d\d)\/(\d\d)/;

  function weekDates(doc) {
    var out = [];
    doc.querySelectorAll('#TopDateDiv .backWeek1').forEach(function (el) {
      var m = DATE_RE.exec(el.textContent);
      if (m) out.push(m[0]);
    });
    if (out.length !== 7) {
      out = [];
      doc.querySelectorAll('.PhoneView .dayContainer .date').forEach(function (el) {
        var m = DATE_RE.exec(el.textContent);
        if (m) out.push(m[0]);
      });
    }
    return out.length === 7 ? out : null;
  }

  function reservedFoods(doc) {
    var map = {};
    var dv = doc.querySelector('.DesktopView');
    if (!dv) return map;
    var names = [];
    dv.querySelectorAll('.reserveFoodMeal .TimeMeal').forEach(function (e) { names.push(clean(e.textContent)); });
    var blocks = dv.querySelectorAll('.WeekMeal');
    if (!names.length || blocks.length !== names.length * 7) return map;
    blocks.forEach(function (b, k) {
      var meal = names[Math.floor(k / 7)];
      var dm = DATE_RE.exec((b.querySelector('#DateDiv') || {}).textContent || '');
      if (!dm) return;
      b.querySelectorAll('input.reserveFoodCheckBox').forEach(function (cb) {
        if (!cb.hasAttribute('checked')) return;
        var wrap = cb.closest('.reserveFoodFoodDiv') || cb.parentElement;
        var lab = wrap && wrap.querySelector('label.reserveFoodCheckBox');
        if (!lab) return;
        var c = lab.cloneNode(true);
        c.querySelectorAll('span, label').forEach(function (x) { x.remove(); });
        var name = clean(c.textContent);
        if (!name) return;
        var key = dm[0] + '|' + meal;
        (map[key] = map[key] || []).push(name);
      });
    });
    return map;
  }

  function parseWeek(text) {
    var doc = new DOMParser().parseFromString(htmlOf(text), 'text/html');
    var table = doc.querySelector('table.summeryTable');
    if (!table) return null;
    var dates = weekDates(doc);
    var foods = reservedFoods(doc);
    var items = [];
    table.querySelectorAll('tr').forEach(function (tr) {
      var lab = tr.querySelector('td.TimeMeal');
      if (!lab) return;
      var label = clean(lab.textContent);
      tr.querySelectorAll('td.summeryTd').forEach(function (td, i) {
        var tip = td.querySelector('.mytooltiptext');
        var tipText = tip ? clean(tip.textContent) : '';
        var colored = /background-/.test(td.className);
        if (!colored && (!tipText || tipText === 'خالی')) return;
        var it = { day: i, label: label, tip: tipText, cls: clean(td.className) };
        if (dates) {
          it.date = dates[i];
          var f = foods[dates[i] + '|' + label];
          if (f) it.food = f.join(' + ');
        }
        items.push(it);
      });
    });
    return { dates: dates, start: dates ? dates[0] : '', items: items };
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
        var res = { syncedAt: Date.now(), places: [], errors: [], weekStart: '' };
        var lastBase = null, lastGroup = null, authFailCount = 0;
        for (var i = 0; i < places.length; i++) {
          var p = places[i];
          window.__syncProg = p.name;
          try {
            var base = { personGroupId: String(p.group), restId: String(p.rest), isKiosk: 'false' };
            lastBase = base;
            var groupErr = '';
            if (lastGroup !== p.group) {
              try {
                await post('/Reserves/GetRestaurantByPersonGroup', { personGroupId: String(p.group) });
                lastGroup = p.group;
              } catch (ge) {
                var gm = String(ge && ge.message ? ge.message : ge);
                if (gm === 'LOGIN') throw ge;
                groupErr = gm;
              }
            }
            var t0 = await post('/Reserves/GetCurrentReservePage', base);
            var w0 = parseWeek(t0);
            if (w0 === null) throw new Error('NOTABLE ' + clean(t0).slice(0, 160));
            var weeks = [{ offset: 0, start: w0.start, items: w0.items }];
            if (!res.weekStart && w0.start) res.weekStart = w0.start;
            try {
              var t1 = await post('/Reserves/GetNextReservePage', base);
              var w1 = parseWeek(t1);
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
            if (groupErr) lastGroup = p.group;
            res.places.push({ id: p.id, type: p.type, name: p.name, weeks: weeks });
          } catch (e) {
            var m = String(e && e.message ? e.message : e);
            if (e && (e.status === 401 || e.status === 403)) authFailCount++;
            if (res.places.length === 0 && (m === 'LOGIN' || m.indexOf('NOTABLE') === 0) && i === 0) {
              window.__syncRes = { error: 'LOGIN', detail: m };
              return;
            }
            res.errors.push(p.name + ': ' + m);
          }
          await sleep(300);
        }
        if (lastBase && res.places.length > 0) {
          try { await post('/Reserves/GetCurrentReservePage', lastBase); } catch (e) {}
        }
        if (places.length > 0 && res.places.length === 0 && authFailCount === places.length) {
          res.authError = true;
        }
        window.__syncRes = res;
      } catch (e) {
        window.__syncRes = { error: 'FAIL', detail: String(e && e.message ? e.message : e) };
      }
    })();
  };

  window.__parseWeek = parseWeek;
})();
