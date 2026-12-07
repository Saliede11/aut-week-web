const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { chromium } = require('playwright');

const URLS = {
  food: 'https://food.aut.ac.ir/',
  lms: 'https://courses.aut.ac.ir/my/',
  lib: 'https://digitallib.aut.ac.ir/dl/search/'
};

class AutRunner {
  constructor({ scriptsDir, vault }) {
    this.scriptsDir = path.resolve(scriptsDir);
    this.vault = vault;
    this.browser = null;
    this.pending = new Map();
    this.sweepTimer = setInterval(() => this._sweepExpired(), 30000);
    if (this.sweepTimer.unref) this.sweepTimer.unref();
  }

  _readScript(name) {
    return fs.readFileSync(path.join(this.scriptsDir, name), 'utf8');
  }

  async _getBrowser() {
    if (!this.browser || !this.browser.isConnected()) {
      const args = ['--no-sandbox', '--disable-setuid-sandbox', '--disable-dev-shm-usage'];
      const tries = [];
      if (process.env.CHROME_PATH) tries.push({ executablePath: process.env.CHROME_PATH });
      tries.push({});
      tries.push({ channel: 'chrome' }, { channel: 'msedge' });
      for (const p of ['/usr/bin/chromium', '/usr/bin/chromium-browser', '/usr/bin/google-chrome']) {
        if (fs.existsSync(p)) tries.push({ executablePath: p });
      }
      let lastErr = null;
      for (const opt of tries) {
        try {
          this.browser = await chromium.launch(Object.assign({ headless: true, args }, opt));
          return this.browser;
        } catch (e) {
          lastErr = e;
        }
      }
      throw lastErr || new Error('Chromium/Chrome executable not found');
    }
    return this.browser;
  }

  async close() {
    clearInterval(this.sweepTimer);
    for (const [id, s] of this.pending.entries()) {
      try { await s.context.close(); } catch (_) {}
      this.pending.delete(id);
    }
    if (this.browser) {
      try { await this.browser.close(); } catch (_) {}
      this.browser = null;
    }
  }

  async _sweepExpired() {
    const cutoff = Date.now() - 3 * 60 * 1000;
    for (const [id, s] of this.pending.entries()) {
      if (s.createdAt < cutoff) {
        try { await s.context.close(); } catch (_) {}
        this.pending.delete(id);
      }
    }
  }

  async _newContext(userId) {
    const browser = await this._getBrowser();
    const record = this.vault.read(userId);
    const opts = {
      locale: 'fa-IR',
      timezoneId: 'Asia/Tehran',
      userAgent: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36'
    };
    if (record.storageState) {
      opts.storageState = record.storageState;
    }
    const context = await browser.newContext(opts);
    const page = await context.newPage();
    page.setDefaultTimeout(25000);
    return { context, page, record };
  }

  async _saveSession(userId, context, target, credPatch) {
    const state = await context.storageState();
    const cur = this.vault.read(userId);
    const nextCreds = Object.assign({}, cur.creds);
    if (credPatch && credPatch.saveCredentials && credPatch.username && credPatch.password) {
      nextCreds[target] = {
        username: credPatch.username,
        password: credPatch.password,
        updatedAt: Date.now()
      };
    }
    const nextMeta = Object.assign({}, cur.meta);
    nextMeta[target] = Object.assign({}, nextMeta[target], { lastSync: Date.now(), connected: true });
    this.vault.write(userId, { creds: nextCreds, storageState: state, meta: nextMeta });
  }

  async _isLoggedIn(page, target) {
    const url = page.url();
    if (target === 'lms') {
      if (!url.includes('courses.aut.ac.ir')) return false;
      if (/\/login\//i.test(url)) return false;
      const notIn = await page.evaluate(() => !!(document.body && document.body.classList.contains('notloggedin')));
      return !notIn;
    }
    if (target === 'food') {
      if (!url.includes('food.aut.ac.ir')) return false;
      if (/login|sso|cas|account\/log/i.test(url)) return false;
      return await page.evaluate(() => {
        if (document.querySelector('input[type="password"]')) return false;
        return !!document.querySelector('#TopDateDiv, table.summeryTable, a[href*="LogOff" i], a[href*="Logout" i], .UserName');
      });
    }
    if (target === 'lib') {
      if (!url.includes('digitallib.aut.ac.ir')) return false;
      return await page.evaluate(() => {
        if (document.querySelector('input[type="password"]')) return false;
        const txt = (document.body ? document.body.textContent : '').replace(/ي/g, 'ی').replace(/ك/g, 'ک');
        return txt.includes('مدارک امانتی') || !!document.querySelector('#LendDocsList');
      });
    }
    return false;
  }

  async _prepareLoginForm(page, target) {
    if (target === 'lms' && /courses\.aut\.ac\.ir\/login/i.test(page.url())) {
      const sso = page.locator('.login-identityproviders a, .potentialidp a, a[href*="cas" i], a[href*="sso" i], a[href*="oidc" i], a[href*="oauth2" i]').first();
      if (await sso.count()) {
        await Promise.all([
          page.waitForLoadState('domcontentloaded').catch(() => {}),
          sso.click().catch(() => {})
        ]);
        await page.waitForTimeout(1200);
      }
    }

    if (target === 'food') {
      const pw = await page.locator('input[type="password"]').count();
      if (!pw) {
        const sso = page.locator('a[href*="sso" i], a[href*="cas" i], a:has-text("احراز هویت"), a:has-text("یکپارچه"), button:has-text("یکپارچه")').first();
        if (await sso.count()) {
          await Promise.all([
            page.waitForLoadState('domcontentloaded').catch(() => {}),
            sso.click().catch(() => {})
          ]);
          await page.waitForTimeout(1200);
        }
      }
    }

    if (target === 'lib') {
      const pw = await page.locator('input[type="password"]:visible').count();
      if (!pw) {
        const enterBtn = page.locator('a:has-text("ورود به سیستم"), button:has-text("ورود به سیستم"), span:has-text("ورود به سیستم")').first();
        if (await enterBtn.count()) {
          await enterBtn.click().catch(() => {});
          await page.waitForTimeout(1200);
        }
      }
    }
  }

  async _fillCredentials(page, username, password) {
    const passField = page.locator('input[type="password"]:visible').first();
    await passField.waitFor({ state: 'visible', timeout: 10000 }).catch(() => {});
    const userField = page.locator([
      'input[name*="user" i]:visible',
      'input[id*="user" i]:visible',
      'input[name*="Student" i]:visible',
      'input[id*="Student" i]:visible',
      'input[name*="national" i]:visible',
      'input[autocomplete="username"]:visible',
      'input[type="text"]:visible'
    ].join(', ')).first();

    if (await userField.count()) {
      await userField.fill(String(username));
    }
    if (await passField.count()) {
      await passField.fill(String(password));
    }
  }

  async _findCaptcha(page) {
    const imgs = page.locator([
      'img[src*="captcha" i]:visible',
      'img[id*="captcha" i]:visible',
      'img[class*="captcha" i]:visible',
      'img[alt*="کد" i]:visible',
      'img[alt*="captcha" i]:visible',
      'img[src*="Generate" i]:visible',
      'img[src*="Security" i]:visible'
    ].join(', '));
    const count = await imgs.count();
    for (let i = 0; i < count; i++) {
      const img = imgs.nth(i);
      const box = await img.boundingBox().catch(() => null);
      if (box && box.width >= 30 && box.height >= 15) {
        const buf = await img.screenshot({ type: 'png' });
        return `data:image/png;base64,${buf.toString('base64')}`;
      }
    }
    return null;
  }

  async _submitForm(page) {
    const btn = page.locator([
      'button[type="submit"]:visible',
      'input[type="submit"]:visible',
      'button:has-text("ورود"):visible',
      'input[value*="ورود" i]:visible',
      'button:has-text("Login"):visible'
    ].join(', ')).first();
    if (await btn.count()) {
      await Promise.all([
        page.waitForLoadState('domcontentloaded').catch(() => {}),
        btn.click().catch(() => {})
      ]);
    } else {
      await page.keyboard.press('Enter').catch(() => {});
    }
    await page.waitForTimeout(2200);
  }

  async _runExtractor(page, target, places) {
    if (target === 'food') {
      await page.addScriptTag({ content: this._readScript('sync.js') });
      await page.evaluate((pl) => window.__runSync(pl), places || []);
    } else if (target === 'lms') {
      await page.addScriptTag({ content: this._readScript('lms.js') });
      await page.evaluate(() => window.__runLms());
    } else if (target === 'lib') {
      await page.addScriptTag({ content: this._readScript('library.js') });
      await page.evaluate(() => window.__runLibrary());
    }

    const deadline = Date.now() + 50000;
    while (Date.now() < deadline) {
      const res = await page.evaluate(() => window.__syncRes || null);
      if (res) return res;
      await page.waitForTimeout(600);
    }
    return { error: 'TIMEOUT', detail: 'زمان خواندن اطلاعات از سایت دانشگاه تمام شد.' };
  }

  async startSync({ userId, target, username, password, saveCredentials, places }) {
    const { context, page, record } = await this._newContext(userId);
    let keepAlive = false;
    try {
      await page.goto(URLS[target], { waitUntil: 'domcontentloaded', timeout: 30000 });
      await page.waitForTimeout(1800);

      let loggedIn = await this._isLoggedIn(page, target);

      if (!loggedIn) {
        const stored = record.creds[target] || record.creds.food || record.creds.lms;
        const u = username || (stored && stored.username) || '';
        const p = password || (stored && stored.password) || '';

        if (!u || !p) {
          return { status: 'need_credentials', target, message: 'نام کاربری و رمز عبور برای ورود لازم است.' };
        }

        await this._prepareLoginForm(page, target);
        loggedIn = await this._isLoggedIn(page, target);

        if (!loggedIn) {
          await this._fillCredentials(page, u, p);
          const captchaDataUrl = await this._findCaptcha(page);
          if (captchaDataUrl) {
            const sessionId = crypto.randomBytes(16).toString('hex');
            keepAlive = true;
            this.pending.set(sessionId, {
              userId,
              target,
              username: u,
              password: p,
              saveCredentials: !!saveCredentials,
              places: places || [],
              context,
              page,
              createdAt: Date.now()
            });
            return { status: 'captcha', sessionId, target, captchaDataUrl };
          }

          await this._submitForm(page);
          loggedIn = await this._isLoggedIn(page, target);

          if (!loggedIn) {
            const retryCap = await this._findCaptcha(page);
            if (retryCap) {
              await this._fillCredentials(page, u, p);
              const sessionId = crypto.randomBytes(16).toString('hex');
              keepAlive = true;
              this.pending.set(sessionId, {
                userId,
                target,
                username: u,
                password: p,
                saveCredentials: !!saveCredentials,
                places: places || [],
                context,
                page,
                createdAt: Date.now()
              });
              return { status: 'captcha', sessionId, target, captchaDataUrl: retryCap };
            }
            return { status: 'error', code: 'LOGIN', message: 'ورود به سامانه انجام نشد. نام کاربری و رمز عبور را بررسی کنید.' };
          }
        }

        await this._saveSession(userId, context, target, { username: u, password: p, saveCredentials });
      } else {
        await this._saveSession(userId, context, target, username && password ? { username, password, saveCredentials } : null);
      }

      const data = await this._runExtractor(page, target, places);
      if (data.error) {
        return { status: 'error', code: data.error, message: data.detail || 'خطا در خواندن اطلاعات.' };
      }
      return { status: 'ok', target, data };
    } finally {
      if (!keepAlive) {
        await context.close().catch(() => {});
      }
    }
  }

  async submitCaptcha({ userId, sessionId, captcha }) {
    const sess = this.pending.get(sessionId);
    if (!sess || sess.userId !== userId) {
      return { status: 'error', code: 'SESSION_EXPIRED', message: 'نشست کپچا منقضی شده است. دوباره امتحان کنید.' };
    }

    const { target, username, password, saveCredentials, places, context, page } = sess;
    this.pending.delete(sessionId);

    let keepAlive = false;
    try {
      await this._fillCredentials(page, username, password);
      const capInput = page.locator([
        'input[name*="captcha" i]:visible',
        'input[id*="captcha" i]:visible',
        'input[placeholder*="کد" i]:visible',
        'input[placeholder*="امنیتی" i]:visible',
        'input[placeholder*="تصویر" i]:visible'
      ].join(', ')).first();

      if (await capInput.count()) {
        await capInput.fill(String(captcha).trim());
      } else {
        const textInputs = page.locator('input[type="text"]:visible');
        const n = await textInputs.count();
        if (n > 1) await textInputs.nth(n - 1).fill(String(captcha).trim());
      }

      await this._submitForm(page);
      const loggedIn = await this._isLoggedIn(page, target);
      if (!loggedIn) {
        const newCap = await this._findCaptcha(page);
        if (newCap) {
          const nextId = crypto.randomBytes(16).toString('hex');
          keepAlive = true;
          this.pending.set(nextId, {
            userId, target, username, password, saveCredentials, places, context, page, createdAt: Date.now()
          });
          return {
            status: 'captcha',
            sessionId: nextId,
            target,
            captchaDataUrl: newCap,
            message: 'کد امنیتی یا رمز اشتباه بود؛ کد جدید را وارد کنید.'
          };
        }
        return { status: 'error', code: 'LOGIN', message: 'ورود انجام نشد. نام کاربری، رمز عبور یا کد امنیتی را بررسی کنید.' };
      }

      await this._saveSession(userId, context, target, { username, password, saveCredentials });
      const data = await this._runExtractor(page, target, places);
      if (data.error) {
        return { status: 'error', code: data.error, message: data.detail || 'خطا در خواندن اطلاعات.' };
      }
      return { status: 'ok', target, data };
    } finally {
      if (!keepAlive) {
        await context.close().catch(() => {});
      }
    }
  }
}

module.exports = { AutRunner };
