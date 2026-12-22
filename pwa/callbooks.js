'use strict';
/*
 * Callbooks for QSO-LOG Web: HamQTH (API v2) and QRZ.com (XML), the two that let a browser page read their answers (CORS).
 * The user's own accounts are used; a request goes straight from this browser to the callbook. Answers and, where the
 * picture's server allows it, photos are kept in a database of their own, so the log's database stays as it was.
 */
const Books = (() => {
  const FRESH = 30 * 24 * 3600 * 1000, KEEP = 1000, MAX_PHOTO = 1200;

  class BookError extends Error { constructor(message, refused = false) { super(message); this.refused = refused; } }

  async function http(url, opts = {}) {
    const c = new AbortController(), timer = setTimeout(() => c.abort(), 12000);
    try {
      const r = await fetch(url, { credentials: 'omit', referrerPolicy: 'no-referrer', cache: 'no-store', ...opts, signal: c.signal });
      return { code: r.status, text: await r.text() };
    } finally { clearTimeout(timer); }
  }
  const str = v => (v === null || v === undefined ? '' : String(v).trim());
  const num = v => { const n = parseFloat(v); return isFinite(n) ? n : null; };
  const grid = v => { v = str(v); return isLocator(v) ? v.slice(0, 4).toUpperCase() + v.slice(4).toLowerCase() : ''; };
  /** Only https pictures: the page itself is https, and nothing but a web address may get into <img>. */
  const picture = v => { try { const u = new URL(str(v).replace(/^http:/i, 'https:')); return u.protocol === 'https:' ? u.href : ''; } catch { return ''; } };
  function place(la, lo) { const lat = num(la), lon = num(lo); return lat === null || lon === null || (lat === 0 && lon === 0) ? {} : { lat, lon }; }

  // ---------- HamQTH ----------

  const hamqth = {
    id: 'hamqth', title: 'HamQTH', token: '', until: 0,
    reset() { this.token = ''; this.until = 0; },
    async login({ user, pass }) {
      const r = await http('https://www.hamqth.com/api/v2/login', {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ callsign: user, password: pass }),
      });
      if (r.code === 401 || r.code === 403) throw new BookError(t('%s не принял логин или пароль', this.title), true);
      if (r.code === 429) throw new BookError(t('%s временно не пускает: слишком много попыток входа', this.title), true);
      let m; try { m = JSON.parse(r.text); } catch { m = {}; }
      if (!m.token) throw new BookError(t('%s ответил: %s', this.title, r.code));
      this.token = m.token;
      this.until = Date.now() + Math.max(60, (m.expiresIn || 3600) - 60) * 1000;
      return '';
    },
    async lookup(call, account) {
      if (!this.token || Date.now() > this.until) await this.login(account);
      const get = () => http(`https://www.hamqth.com/api/v2/callbook/${call.split('/').map(encodeURIComponent).join('/')}?app=QSO-LOG`, { headers: { Authorization: 'Bearer ' + this.token } });
      let r = await get();
      if (r.code === 401) { await this.login(account); r = await get(); }
      if (r.code === 404) return null;
      if (r.code !== 200) throw new BookError(t('%s ответил: %s', this.title, r.code));
      const m = JSON.parse(r.text), g = m.region || {};
      return {
        name: str(m.name) || str(m.address?.name) || str(m.nick), qth: str(m.qth) || str(m.address?.city), locator: grid(m.location?.grid),
        ...place(m.location?.lat, m.location?.lon), region: str(g.oblast) || str(g.usState) || str(g.district), iota: str(m.iota), photo: picture(m.picture),
      };
    },
  };

  // ---------- QRZ.com ----------

  const qrzcom = {
    id: 'qrzcom', title: 'QRZ.com', key: '',
    reset() { this.key = ''; },
    async ask(params) {
      const r = await http('https://xmldata.qrz.com/xml/current/?' + new URLSearchParams({ ...params, agent: 'QSO-LOG' }));
      const doc = new DOMParser().parseFromString(r.text, 'text/xml');
      const block = name => Object.fromEntries([...(doc.getElementsByTagNameNS('*', name)[0]?.children || [])].map(e => [e.localName, e.textContent.trim()]));
      const session = block('Session');
      if (!Object.keys(session).length) throw new BookError(t('%s ответил: %s', this.title, r.code));
      return { session, fields: block('Callsign') };
    },
    async login({ user, pass }) {
      const { session } = await this.ask({ username: user, password: pass });
      if (session.Error) {
        throw /password|username/i.test(session.Error) ? new BookError(t('%s не принял логин или пароль', this.title), true) : new BookError(`${this.title}: ${session.Error}`, true);
      }
      if (!session.Key) throw new BookError(t('%s ответил: %s', this.title, '—'));
      this.key = session.Key;
      return !session.SubExp || /non-subscriber/i.test(session.SubExp) ? t('без подписки XML — только имя и страна') : '';
    },
    async lookup(call, account) {
      if (!this.key) await this.login(account);
      let r = await this.ask({ s: this.key, callsign: call });
      if (/session|invalid/i.test(r.session.Error || '')) { await this.login(account); r = await this.ask({ s: this.key, callsign: call }); }
      if (/^not found/i.test(r.session.Error || '')) return null;
      if (r.session.Error) throw new BookError(`${this.title}: ${r.session.Error}`);
      const c = r.fields;
      if (!Object.keys(c).length) return null;
      return {
        name: [c.fname || c.nickname, c.name].filter(Boolean).join(' '), qth: str(c.addr2), locator: grid(c.grid), ...place(c.lat, c.lon),
        region: str(c.state), iota: str(c.iota), photo: picture(c.image),
      };
    },
  };

  const all = [qrzcom, hamqth];

  // ---------- accounts ----------

  const refused = new Map(); // a book that refused the login is not asked again until the account is changed: they lock out
  function account(id) { try { const a = JSON.parse(load('book.' + id) || '{}'); return { user: a.user || '', pass: a.pass || '' }; } catch { return { user: '', pass: '' }; } }
  const isOn = b => { const a = account(b.id); return !!(a.user && a.pass); };
  function setAccount(id, user, pass) {
    const old = account(id);
    if (old.user === user && old.pass === pass) return;
    save('book.' + id, JSON.stringify({ user, pass }));
    all.find(b => b.id === id).reset();
    refused.delete(id);
    missing.clear();
    clearCache(); // another book may know more
  }
  async function check(id) {
    const b = all.find(x => x.id === id);
    b.reset(); refused.delete(id);
    try { return await b.login(account(id)); }
    catch (e) { if (e.refused) refused.set(id, e); throw readable(e, b); }
  }
  const readable = (e, b) => (e instanceof BookError ? e : new BookError(t('%s недоступен', b.title)));

  // ---------- the kept answers ----------

  const missing = new Set(); // not found during this visit
  let dbp;
  const open = () => dbp ??= new Promise((ok, fail) => {
    const r = indexedDB.open('qsolog-books', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('book', { keyPath: 'call' }).createIndex('at', 'at');
    r.onsuccess = () => ok(r.result);
    r.onerror = () => fail(r.error);
  });
  async function store(mode, fn) {
    const d = await open();
    return new Promise((ok, fail) => {
      const x = d.transaction('book', mode), out = fn(x.objectStore('book'));
      x.oncomplete = () => ok(out?.result);
      x.onerror = x.onabort = () => fail(x.error);
    });
  }
  const cached = call => store('readonly', s => s.get(call)).catch(() => undefined);
  const keep = rec => store('readwrite', s => s.put(rec)).catch(() => { /* no room: works without the cache */ });
  const clearCache = () => store('readwrite', s => s.clear()).catch(() => { });
  /** Only the newest answers are kept. */
  async function prune() {
    try {
      let extra = await store('readonly', s => s.count()) - KEEP;
      if (extra > 0) await store('readwrite', s => { s.index('at').openCursor().onsuccess = e => { const c = e.target.result; if (c && extra-- > 0) { c.delete(); c.continue(); } }; });
    } catch { }
  }

  // ---------- the lookup ----------

  function merge(list) {
    let out = null;
    for (const m of list) {
      if (!m) continue;
      if (!out) { out = { ...m }; continue; }
      const placed = out.locator || out.lat !== undefined;
      for (const k of ['name', 'qth', 'region', 'iota', 'photo']) out[k] = out[k] || m[k];
      if (!placed) Object.assign(out, { locator: m.locator, lat: m.lat, lon: m.lon });
    }
    return out;
  }
  /** "R0DEMO/P" → "R0DEMO", "DL/R0DEMO" → "R0DEMO": whose record it is. */
  const home = call => call.split('/').sort((a, b) => b.length - a.length)[0];
  async function askBook(b, call) {
    if (refused.has(b.id)) throw refused.get(b.id);
    try { return await b.lookup(call, account(b.id)) || (call.includes('/') ? await b.lookup(home(call), account(b.id)) : null); }
    catch (e) { if (e.refused) refused.set(b.id, e); throw readable(e, b); }
  }
  /**
   * { info, blob } for a callsign, or null when no book knows it. Throws when no book answered and nothing is kept.
   * An answer kept for less than a month is used as it is; an older one when the books cannot be reached.
   */
  async function lookup(call) {
    const books = all.filter(isOn);
    if (!books.length) return null;
    const had = await cached(call);
    if (had && Date.now() - had.at < FRESH) return had;
    if (missing.has(call)) return null;
    const answers = await Promise.allSettled(books.map(b => askBook(b, call)));
    const info = merge(answers.map(a => a.value));
    const failed = answers.find(a => a.status === 'rejected');
    if (!info) {
      if (had) return had;
      if (failed) throw failed.reason;
      missing.add(call);
      return null;
    }
    const rec = { call, info, at: Date.now() };
    if (!failed) await keep(rec); // a partial answer is asked again next time
    return rec;
  }

  /** The photo as a file, made smaller; kept with the answer. Null: its server does not let a page read it. */
  async function photo(rec) {
    if (rec.blob) return rec.blob;
    if (!rec.info.photo) return null;
    try {
      const r = await fetch(rec.info.photo, { credentials: 'omit', referrerPolicy: 'no-referrer' });
      if (!r.ok) return null;
      let blob = await r.blob();
      if (!/^image\/(jpeg|png|gif|webp|avif)/.test(blob.type)) return null;
      const bmp = await createImageBitmap(blob), k = Math.min(1, MAX_PHOTO / Math.max(bmp.width, bmp.height));
      if (k < 1 || blob.size > 400000) {
        const c = document.createElement('canvas');
        c.width = Math.round(bmp.width * k); c.height = Math.round(bmp.height * k);
        const g = c.getContext('2d');
        g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
        g.drawImage(bmp, 0, 0, c.width, c.height);
        blob = await new Promise(ok => c.toBlob(ok, 'image/jpeg', 0.85)) || blob;
      }
      rec.blob = blob;
      if (await cached(rec.call)) await keep(rec);
      return blob;
    } catch { return null; }
  }

  return { all, account, setAccount, check, lookup, cached, photo, prune, get on() { return all.some(isOn); } };
})();
