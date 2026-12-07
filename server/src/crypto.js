const crypto = require('crypto');

/**
 * Verifies Telegram Mini App initData using HMAC-SHA256 as specified by Telegram.
 * Returns { ok: true, userId, user } or { ok: false, error }.
 */
function verifyTelegramInitData(initData, botToken, maxAgeSec = 86400) {
  if (!botToken) return { ok: false, error: 'server_not_configured' };
  if (!initData || typeof initData !== 'string') return { ok: false, error: 'missing_tg_init' };

  const params = new URLSearchParams(initData);
  const hash = params.get('hash');
  if (!hash) return { ok: false, error: 'bad_tg_hash' };

  const authDate = Number(params.get('auth_date') || 0);
  if (!authDate || Math.abs(Math.floor(Date.now() / 1000) - authDate) > maxAgeSec) {
    return { ok: false, error: 'tg_expired' };
  }

  const pairs = [];
  for (const [k, v] of params.entries()) {
    if (k !== 'hash') pairs.push(`${k}=${v}`);
  }
  pairs.sort();
  const dataCheckString = pairs.join('\n');

  const secretKey = crypto.createHmac('sha256', 'WebAppData').update(botToken).digest();
  const expectedHash = crypto.createHmac('sha256', secretKey).update(dataCheckString).digest('hex');

  const a = Buffer.from(hash, 'hex');
  const b = Buffer.from(expectedHash, 'hex');
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
    return { ok: false, error: 'bad_tg_signature' };
  }

  let user = null;
  try {
    user = JSON.parse(params.get('user') || 'null');
  } catch (_) {}
  if (!user || !user.id) return { ok: false, error: 'missing_tg_user' };

  return { ok: true, userId: String(user.id), user };
}

function deriveKey(masterKey) {
  if (!masterKey || masterKey.length < 16) {
    throw new Error('MASTER_KEY must be at least 16 characters');
  }
  return crypto.scryptSync(masterKey, 'aut-week-vault-salt-v1', 32);
}

function encryptJson(obj, masterKey) {
  const key = deriveKey(masterKey);
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const plain = Buffer.from(JSON.stringify(obj), 'utf8');
  const enc = Buffer.concat([cipher.update(plain), cipher.final()]);
  const tag = cipher.getAuthTag();
  return Buffer.concat([iv, tag, enc]).toString('base64');
}

function decryptJson(payload, masterKey) {
  const key = deriveKey(masterKey);
  const buf = Buffer.from(payload, 'base64');
  const iv = buf.subarray(0, 12);
  const tag = buf.subarray(12, 28);
  const enc = buf.subarray(28);
  const decipher = crypto.createDecipheriv('aes-256-gcm', key, iv);
  decipher.setAuthTag(tag);
  const plain = Buffer.concat([decipher.update(enc), decipher.final()]);
  return JSON.parse(plain.toString('utf8'));
}

function hashUserId(userId, masterKey) {
  return crypto.createHmac('sha256', masterKey).update(String(userId)).digest('hex').slice(0, 32);
}

module.exports = {
  verifyTelegramInitData,
  encryptJson,
  decryptJson,
  hashUserId
};
