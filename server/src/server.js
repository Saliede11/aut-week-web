require('dotenv').config();
const express = require('express');
const cors = require('cors');
const { verifyTelegramInitData } = require('./crypto');
const { VaultStore } = require('./vault');
const { AutRunner } = require('./aut-runner');

const PORT = Number(process.env.PORT || 8787);
const BOT_TOKEN = process.env.BOT_TOKEN || '';
const MASTER_KEY = process.env.MASTER_KEY || '';
const ALLOWED_ORIGIN = (process.env.ALLOWED_ORIGIN || 'https://saliede11.github.io').split(',').map(s => s.trim()).filter(Boolean);
const VAULT_DIR = process.env.VAULT_DIR || './vault';
const SCRIPTS_DIR = process.env.SCRIPTS_DIR || '../src';
const ALLOW_DEV_USER = process.env.ALLOW_DEV_USER === 'true';

if (!MASTER_KEY || MASTER_KEY.length < 16) {
  console.error('FATAL: MASTER_KEY env var must be set (min 16 chars).');
  process.exit(1);
}

const vault = new VaultStore(VAULT_DIR, MASTER_KEY);
const runner = new AutRunner({ scriptsDir: SCRIPTS_DIR, vault });

const app = express();
app.use(express.json({ limit: '512kb' }));
app.use(cors({
  origin(origin, cb) {
    if (!origin || ALLOWED_ORIGIN.includes('*') || ALLOWED_ORIGIN.includes(origin)) return cb(null, true);
    return cb(new Error('CORS blocked'));
  },
  methods: ['GET', 'POST', 'DELETE', 'OPTIONS'],
  allowedHeaders: ['Content-Type', 'X-Tg-Init']
}));

// Simple in-memory per-user rate limit
const hits = new Map();
function rateLimit(userId) {
  const now = Date.now();
  const list = (hits.get(userId) || []).filter(t => now - t < 60000);
  if (list.length >= 25) return false;
  list.push(now);
  hits.set(userId, list);
  return true;
}

function authMiddleware(req, res, next) {
  const initData = req.headers['x-tg-init'];
  if (!initData && ALLOW_DEV_USER) {
    req.tgUser = { userId: 'dev-local-user', user: { id: 0, username: 'dev' } };
    return next();
  }
  const v = verifyTelegramInitData(initData, BOT_TOKEN);
  if (!v.ok) {
    return res.status(401).json({ ok: false, error: v.error });
  }
  if (!rateLimit(v.userId)) {
    return res.status(429).json({ ok: false, error: 'slow_down' });
  }
  req.tgUser = v;
  next();
}

app.get('/health', (_req, res) => {
  res.json({ ok: true, service: 'aut-week-sync-server' });
});

app.get('/v1/sync/status', authMiddleware, (req, res) => {
  const rec = vault.read(req.tgUser.userId);
  res.json({
    ok: true,
    hasVault: vault.exists(req.tgUser.userId),
    portals: {
      food: { hasCreds: !!rec.creds.food, lastSync: (rec.meta.food && rec.meta.food.lastSync) || 0 },
      lms: { hasCreds: !!rec.creds.lms, lastSync: (rec.meta.lms && rec.meta.lms.lastSync) || 0 },
      lib: { hasCreds: !!rec.creds.lib, lastSync: (rec.meta.lib && rec.meta.lib.lastSync) || 0 }
    }
  });
});

app.post('/v1/sync/start', authMiddleware, async (req, res) => {
  try {
    const { target, username, password, saveCredentials, places } = req.body || {};
    if (!['food', 'lms', 'lib'].includes(target)) {
      return res.status(400).json({ ok: false, error: 'bad_target' });
    }
    const result = await runner.startSync({
      userId: req.tgUser.userId,
      target,
      username: username ? String(username).trim() : '',
      password: password ? String(password) : '',
      saveCredentials: !!saveCredentials,
      places: Array.isArray(places) ? places.slice(0, 20) : []
    });
    res.json(Object.assign({ ok: result.status === 'ok' }, result));
  } catch (err) {
    console.error('sync/start error:', err);
    res.status(500).json({ ok: false, status: 'error', error: 'server', message: 'خطای داخلی سرور هنگام اتصال به سامانه.' });
  }
});

app.post('/v1/sync/captcha', authMiddleware, async (req, res) => {
  try {
    const { sessionId, captcha } = req.body || {};
    if (!sessionId || !captcha) {
      return res.status(400).json({ ok: false, error: 'missing_captcha' });
    }
    const result = await runner.submitCaptcha({
      userId: req.tgUser.userId,
      sessionId: String(sessionId),
      captcha: String(captcha)
    });
    res.json(Object.assign({ ok: result.status === 'ok' }, result));
  } catch (err) {
    console.error('sync/captcha error:', err);
    res.status(500).json({ ok: false, status: 'error', error: 'server', message: 'خطای داخلی سرور هنگام ثبت کد امنیتی.' });
  }
});

app.delete('/v1/sync/vault', authMiddleware, (req, res) => {
  vault.remove(req.tgUser.userId);
  res.json({ ok: true });
});

const srv = app.listen(PORT, () => {
  console.log(`AUT Week sync server listening on :${PORT}`);
});

process.on('SIGINT', async () => { await runner.close(); srv.close(() => process.exit(0)); });
process.on('SIGTERM', async () => { await runner.close(); srv.close(() => process.exit(0)); });
