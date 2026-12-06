/*
 * Encrypted hand-over between the browser tab that reads the university site and the Telegram Mini App.
 *  - The Mini App makes a pairing id (p) and a secret key (k) and passes both to the browser inside the link's #fragment
 *    (a fragment is never sent to any server).
 *  - The browser tab encrypts the data with k (AES-GCM) and puts the encrypted package in the server's box under p.
 *  - The Mini App takes the package out, decrypts it with k and tells the server to delete it.
 * The server only ever sees p and unreadable bytes, and drops them after 30 minutes.
 */
(function () {
  var URL_ = window.__CHAT_URL || 'https://aut-week-chat.sam-smit-1998.workers.dev';
  var enc = new TextEncoder(), dec = new TextDecoder();

  function b64uEnc(bytes) {
    var s = '', i;
    for (i = 0; i < bytes.length; i += 0x8000) s += String.fromCharCode.apply(null, bytes.subarray(i, i + 0x8000));
    return btoa(s).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
  function b64uDec(t) {
    var s = atob(String(t).replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((String(t).length + 3) % 4)), a = new Uint8Array(s.length), i;
    for (i = 0; i < s.length; i++) a[i] = s.charCodeAt(i);
    return a;
  }
  function hex(bytes) { return Array.prototype.map.call(bytes, function (b) { return ('0' + b.toString(16)).slice(-2); }).join(''); }
  function rnd(n) { var a = new Uint8Array(n); crypto.getRandomValues(a); return a; }

  function newPair() { return { p: hex(rnd(16)), k: b64uEnc(rnd(32)), t: Date.now() }; }
  function parseFragment(h) {
    var m = /^#?tg=([0-9a-f]{32})\.([A-Za-z0-9_-]{43})$/.exec(String(h || ''));
    return m ? { p: m[1], k: m[2], t: Date.now() } : null;
  }
  function linkFor(base, pair) { return base + '#tg=' + pair.p + '.' + pair.k; }
  function key(k, use) { return crypto.subtle.importKey('raw', b64uDec(k), { name: 'AES-GCM' }, false, [use]); }

  function pipe(bytes, stream) { return new Response(new Blob([bytes]).stream().pipeThrough(stream)).arrayBuffer().then(function (b) { return new Uint8Array(b); }); }
  function gzip(bytes) { return typeof CompressionStream === 'function' ? pipe(bytes, new CompressionStream('gzip')).then(function (z) { return { flag: 1, data: z }; }) : Promise.resolve({ flag: 0, data: bytes }); }
  function gunzip(bytes) { return pipe(bytes, new DecompressionStream('gzip')); }

  // object -> encrypted text; text -> object
  function seal(pair, obj) {
    return gzip(enc.encode(JSON.stringify(obj))).then(function (z) {
      var plain = new Uint8Array(z.data.length + 1); plain[0] = z.flag; plain.set(z.data, 1);
      var iv = rnd(12);
      return key(pair.k, 'encrypt').then(function (kk) { return crypto.subtle.encrypt({ name: 'AES-GCM', iv: iv }, kk, plain); }).then(function (ct) {
        var out = new Uint8Array(12 + ct.byteLength); out.set(iv, 0); out.set(new Uint8Array(ct), 12);
        return b64uEnc(out);
      });
    });
  }
  function open(pair, text) {
    var all = b64uDec(text);
    return key(pair.k, 'decrypt').then(function (kk) { return crypto.subtle.decrypt({ name: 'AES-GCM', iv: all.subarray(0, 12) }, kk, all.subarray(12)); }).then(function (pt) {
      var p = new Uint8Array(pt), body = p.subarray(1);
      return (p[0] === 1 ? gunzip(body) : Promise.resolve(body));
    }).then(function (bytes) { return JSON.parse(dec.decode(bytes)); });
  }

  function call(method, pair, body) {
    var ctl = typeof AbortController === 'function' ? new AbortController() : null, to = ctl ? setTimeout(function () { ctl.abort(); }, 20000) : null;
    return fetch(URL_ + '/relay/' + pair.p, { method: method, headers: body ? { 'content-type': 'application/json' } : {}, body: body ? JSON.stringify(body) : undefined, signal: ctl ? ctl.signal : undefined })
      .then(function (r) { return r.json().catch(function () { return {}; }).then(function (j) { return { ok: r.ok, status: r.status, body: j }; }); })
      .catch(function () { return { ok: false, status: 0, body: { error: 'network' } }; })
      .then(function (x) { if (to) clearTimeout(to); return x; });
  }

  window.AwRelay = {
    newPair: newPair, parseFragment: parseFragment, linkFor: linkFor, seal: seal, open: open,
    put: function (pair, text) { return call('PUT', pair, { b: text }); },
    get: function (pair) { return call('GET', pair); },
    del: function (pair) { return call('DELETE', pair); }
  };
})();
