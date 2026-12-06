#!/usr/bin/env python3
"""Builds the static web app into dist/ (run by GitHub Actions; also runnable locally)."""
import base64, hashlib, json, os, re, shutil, sys, urllib.request

SRC, OUT = 'src', 'dist'
FONT_BASE = 'https://cdn.jsdelivr.net/gh/rastikerdar/vazirmatn@v33.003/fonts/webfonts/Vazirmatn-%s.woff2'


def read(p, mode='r'):
    with open(p, mode, **({} if 'b' in mode else {'encoding': 'utf-8'})) as f:
        return f.read()


def write(p, data):
    os.makedirs(os.path.dirname(p) or '.', exist_ok=True)
    with open(p, 'wb') as f:
        f.write(data if isinstance(data, bytes) else data.encode('utf-8'))


shutil.rmtree(OUT, ignore_errors=True)
os.makedirs(OUT)

# --- Persian font (Vazirmatn). Tries three mirrors and checks the file really is a WOFF2 font.
# A build without the font would silently look wrong, so it stops instead (re-run the workflow if a mirror is down).
FONT_SRC = [
    'https://cdn.jsdelivr.net/gh/rastikerdar/vazirmatn@v33.003/fonts/webfonts/Vazirmatn-%s.woff2',
    'https://cdn.jsdelivr.net/npm/vazirmatn@33.0.3/fonts/webfonts/Vazirmatn-%s.woff2',
    'https://unpkg.com/vazirmatn@33.0.3/fonts/webfonts/Vazirmatn-%s.woff2',
]
WEIGHTS = ('Regular', 'Medium', 'SemiBold', 'Bold')


def get_font(w):
    for tpl in FONT_SRC:
        for attempt in range(2):
            try:
                with urllib.request.urlopen(tpl % w, timeout=40) as r:
                    data = r.read()
                if data[:4] == b'wOF2' and len(data) > 5000:
                    return data
                print('font %s: unexpected content from %s' % (w, tpl % w))
            except Exception as e:  # noqa
                print('font %s failed (%s): %s' % (w, tpl % w, e))
    return None


fonts = []
for w in WEIGHTS:
    data = get_font(w)
    if data:
        write('%s/fonts/Vazirmatn-%s.woff2' % (OUT, w), data)
        fonts.append('fonts/Vazirmatn-%s.woff2' % w)
print('fonts:', fonts)
if len(fonts) < len(WEIGHTS) and not os.environ.get('AW_ALLOW_NO_FONTS'):
    print('::error::The Vazirmatn font could not be downloaded. Re-run the workflow (Actions > Re-run all jobs).')
    sys.exit(1)
preload = ''.join('<link rel="preload" href="fonts/Vazirmatn-%s.woff2" as="font" type="font/woff2" crossorigin>\n' % w
                  for w in ('Regular', 'SemiBold') if 'fonts/Vazirmatn-%s.woff2' % w in fonts)

# --- connector (runs inside the reservation site's page); pinned by SRI
def ascii_only(t):
    # the connector runs inside another site's page: keep it pure ASCII so the page's charset can never garble it
    return ''.join(c if ord(c) < 128 else ('\\u%04x' % ord(c) if ord(c) < 0x10000 else '\\u%04x\\u%04x' % (0xD800 + ((ord(c) - 0x10000) >> 10), 0xDC00 + ((ord(c) - 0x10000) & 0x3FF))) for c in t)


bridge = ascii_only(read(SRC + '/sync.js') + '\n' + read(SRC + '/library.js') + '\n' + read(SRC + '/lms.js') + '\n' + read(SRC + '/bridge-glue.js')).encode('ascii')
sri = 'sha384-' + base64.b64encode(hashlib.sha384(bridge).digest()).decode()
bridge_name = 'bridge-%s.js' % hashlib.sha256(bridge).hexdigest()[:10]
write('%s/%s' % (OUT, bridge_name), bridge)

# --- static files
hashed = {}
for f in ('web-adapter.js', 'relay.js'):
    raw = read('%s/%s' % (SRC, f), 'rb')
    name = '%s-%s.js' % (f[:-3], hashlib.sha256(raw).hexdigest()[:10])
    write('%s/%s' % (OUT, name), raw)
    hashed[f] = name
shutil.copyfile('%s/manifest.webmanifest' % SRC, '%s/manifest.webmanifest' % OUT)
os.makedirs(OUT + '/icons', exist_ok=True)
for n in (180, 192, 512):
    shutil.copyfile('%s/icons/icon-%d.png' % (SRC, n), '%s/icons/icon-%d.png' % (OUT, n))

# --- page
html = read(SRC + '/index.html')
extra = ('<meta name="aw-bridge" content="%s" data-sri="%s">\n'
         '<link rel="manifest" href="manifest.webmanifest">\n'
         '<link rel="apple-touch-icon" href="icons/icon-180.png">\n'
         '<meta name="theme-color" content="#0d161c">\n'
         '<script>if(/tgWebApp(Data|Version|Platform)=/.test(location.hash)||window.TelegramWebviewProxy){document.write(\'<script src="https://telegram.org/js/telegram-web-app.js"><\\/script>\')}</script>\n'
         ) % (bridge_name, sri) + preload + ('<script src="%s"></script>\n<script src="%s"></script>\n' % (hashed['relay.js'], hashed['web-adapter.js']))
marker = '<title>برنامه هفتگی</title>'
assert html.count(marker) == 1, 'title marker not found'
html = html.replace(marker, marker + '\n' + extra, 1)
write(OUT + '/index.html', html)

# --- service worker (offline copy of the app shell)
files = ['./', 'index.html', hashed['web-adapter.js'], hashed['relay.js'], 'manifest.webmanifest', 'icons/icon-192.png', 'icons/icon-512.png'] + fonts
ver = hashlib.sha256(b''.join(read('%s/%s' % (OUT, f), 'rb') for f in files if f != './')).hexdigest()[:10]
sw = read(SRC + '/sw.template.js').replace('__VER__', ver).replace('__FILES__', json.dumps(files))
write(OUT + '/sw.js', sw)
write(OUT + '/.nojekyll', b'')

print('built', OUT, '| connector:', bridge_name, sri[:24] + '…', '| version:', ver)
