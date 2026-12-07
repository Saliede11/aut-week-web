const fs = require('fs');
const path = require('path');
const { encryptJson, decryptJson, hashUserId } = require('./crypto');

class VaultStore {
  constructor(vaultDir, masterKey) {
    this.vaultDir = path.resolve(vaultDir);
    this.masterKey = masterKey;
    fs.mkdirSync(this.vaultDir, { recursive: true });
  }

  _filePath(userId) {
    return path.join(this.vaultDir, `${hashUserId(userId, this.masterKey)}.enc`);
  }

  read(userId) {
    const file = this._filePath(userId);
    if (!fs.existsSync(file)) {
      return { creds: {}, storageState: null, meta: {} };
    }
    try {
      const raw = fs.readFileSync(file, 'utf8');
      const data = decryptJson(raw, this.masterKey);
      return {
        creds: data.creds || {},
        storageState: data.storageState || null,
        meta: data.meta || {}
      };
    } catch (_) {
      return { creds: {}, storageState: null, meta: {} };
    }
  }

  write(userId, data) {
    const file = this._filePath(userId);
    const payload = encryptJson({
      v: 1,
      updatedAt: Date.now(),
      creds: data.creds || {},
      storageState: data.storageState || null,
      meta: data.meta || {}
    }, this.masterKey);
    fs.writeFileSync(file, payload, { encoding: 'utf8', mode: 0o600 });
  }

  remove(userId) {
    const file = this._filePath(userId);
    if (fs.existsSync(file)) {
      fs.unlinkSync(file);
    }
  }

  exists(userId) {
    return fs.existsSync(this._filePath(userId));
  }
}

module.exports = { VaultStore };
