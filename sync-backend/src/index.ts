// Optional login + sync API for Cable. Local data stays the source of truth; the app works without it.
export interface Env {
  DB: D1Database;
  ALLOWED_ORIGINS: string;
  MAIL_FROM: string;
  EMAIL?: { send(m: { from: { email: string; name: string }; to: string; subject: string; text: string }): Promise<unknown> };
  EMAIL_API_KEY?: string;
  /** Optional fixed login for app store reviewers (secrets). */
  REVIEW_EMAIL?: string;
  REVIEW_CODE?: string;
}

const MAX_BODY = 1_000_000; // 1 MB
const SESSION_DAYS = 90;
const CODE_MINUTES = 10;
const CODE_TRIES = 5;
/** Zero bits a login request's proof of work needs: under a second on a phone, costly in bulk. */
const POW_BITS = 16;
/** Stops a flood of code requests before it eats the account's mail quota (200 a day). */
const MAILS_PER_DAY = 150;
const MAX_RECORD = 64_000;

const enc = new TextEncoder();
async function sha256(s: string): Promise<string> {
  const h = await crypto.subtle.digest("SHA-256", enc.encode(s));
  return [...new Uint8Array(h)].map((b) => b.toString(16).padStart(2, "0")).join("");
}
const rand = (bytes: number) => {
  const a = crypto.getRandomValues(new Uint8Array(bytes));
  return [...a].map((b) => b.toString(16).padStart(2, "0")).join("");
};
const code6 = () => String(crypto.getRandomValues(new Uint32Array(1))[0] % 1_000_000).padStart(6, "0");

function cors(req: Request, env: Env): Record<string, string> {
  const o = req.headers.get("Origin") ?? "";
  const ok = env.ALLOWED_ORIGINS.split(",").includes(o);
  return {
    ...(ok ? { "Access-Control-Allow-Origin": o, Vary: "Origin" } : {}),
    "Access-Control-Allow-Headers": "authorization,content-type",
    "Access-Control-Allow-Methods": "GET,POST,DELETE,OPTIONS",
    "Strict-Transport-Security": "max-age=31536000",
    "X-Content-Type-Options": "nosniff",
  };
}
const json = (req: Request, env: Env, body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json", ...cors(req, env) } });

/** Counts one hit in a fixed window and says whether it went over [max]. One atomic statement, so parallel requests can't slip past. */
async function limited(env: Env, key: string, max: number, windowSec: number): Promise<boolean> {
  const now = Date.now();
  const row = await env.DB.prepare(
    `INSERT INTO limits (key, n, expires_at) VALUES (?1, 1, ?2)
     ON CONFLICT(key) DO UPDATE SET n = CASE WHEN expires_at <= ?3 THEN 1 ELSE n + 1 END,
       expires_at = CASE WHEN expires_at <= ?3 THEN ?2 ELSE expires_at END
     RETURNING n`).bind(key, now + windowSec * 1000, now).first<{ n: number }>();
  return row!.n > max;
}

/**
 * Bot check without a third party: the client looks for a nonce that gives sha256("email:time:nonce")
 * POW_BITS leading zero bits. Works the same in the Android app, the iOS app and the browser.
 */
async function provedWork(email: string, pow: { t?: number; n?: number } | undefined): Promise<boolean> {
  if (!pow || !Number.isInteger(pow.t) || !Number.isInteger(pow.n) || Math.abs(Date.now() - pow.t!) > 15 * 60_000) return false;
  return parseInt((await sha256(`${email}:${pow.t}:${pow.n}`)).slice(0, 8), 16) >>> (32 - POW_BITS) === 0;
}

async function sendCode(env: Env, email: string, code: string): Promise<void> {
  // Cloudflare Email Sending when the EMAIL binding exists, else Resend. MAIL_FROM must be on a verified domain.
  // Never log the address.
  const subject = `Your Cable code: ${code}`;
  const text = `Your Cable sign-in code is ${code}. It expires in 10 minutes. If you did not ask for it, ignore this email.`;
  if (env.EMAIL) {
    const sender = env.MAIL_FROM.match(/<(.+)>/)?.[1] ?? env.MAIL_FROM;
    await env.EMAIL.send({ from: { email: sender, name: "Cable" }, to: email, subject, text });
    return;
  }
  if (!env.EMAIL_API_KEY) throw new Error("email not configured");
  const r = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: { authorization: `Bearer ${env.EMAIL_API_KEY}`, "content-type": "application/json" },
    body: JSON.stringify({ from: env.MAIL_FROM, to: [email], subject, text }),
  });
  if (!r.ok) throw new Error("email failed");
}

async function auth(req: Request, env: Env): Promise<string | null> {
  const t = (req.headers.get("authorization") ?? "").replace(/^Bearer /, "");
  if (!t) return null;
  const row = await env.DB.prepare("SELECT user_id, expires_at FROM sessions WHERE token_hash = ?")
    .bind(await sha256(t)).first<{ user_id: string; expires_at: number }>();
  if (!row || row.expires_at <= Date.now()) return null;
  // Someone who keeps using the app stays signed in.
  if (row.expires_at < Date.now() + (SESSION_DAYS / 2) * 86400_000)
    await env.DB.prepare("UPDATE sessions SET expires_at = ? WHERE token_hash = ?")
      .bind(Date.now() + SESSION_DAYS * 86400_000, await sha256(t)).run();
  return row.user_id;
}

const isReviewer = (env: Env, email: string) => !!env.REVIEW_EMAIL && !!env.REVIEW_CODE && email === env.REVIEW_EMAIL.toLowerCase();

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: cors(req, env) });
    const url = new URL(req.url);
    const ip = req.headers.get("cf-connecting-ip") ?? "unknown";
    if (req.method === "POST" && !(Number(req.headers.get("content-length") ?? NaN) <= MAX_BODY)) return json(req, env, { error: "too_large" }, 413);
    try {
      // 1. Ask for a login code
      if (url.pathname === "/auth/request" && req.method === "POST") {
        const b = (await req.json()) as { email?: string; pow?: { t: number; n: number } };
        const email = String(b.email ?? "").trim().toLowerCase();
        if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) || email.length > 254) return json(req, env, { error: "bad_email" }, 400);
        if (!(await provedWork(email, b.pow))) return json(req, env, { error: "bot_check" }, 400);
        if (isReviewer(env, email)) return json(req, env, { ok: true });
        const id = await sha256(email);
        if (await limited(env, `ip:${await sha256(ip)}`, 10, 3600) || await limited(env, `em:${id}`, 5, 3600)
          || await limited(env, "mail", MAILS_PER_DAY, 86400))
          return json(req, env, { error: "rate_limited" }, 429);
        const code = code6();
        await env.DB.batch([
          env.DB.prepare("DELETE FROM codes WHERE expires_at <= ?").bind(Date.now()),
          env.DB.prepare("DELETE FROM limits WHERE expires_at <= ?").bind(Date.now()),
          env.DB.prepare("DELETE FROM sessions WHERE expires_at <= ?").bind(Date.now()),
          env.DB.prepare("INSERT OR REPLACE INTO codes (email_hash, code_hash, tries, expires_at) VALUES (?,?,0,?)")
            .bind(id, await sha256(`${id}:${code}`), Date.now() + CODE_MINUTES * 60_000),
        ]);
        await sendCode(env, email, code);
        return json(req, env, { ok: true }); // same answer whether or not the account exists
      }
      // 2. Exchange code for a session
      if (url.pathname === "/auth/verify" && req.method === "POST") {
        const b = (await req.json()) as { email?: string; code?: string };
        const email = String(b.email ?? "").trim().toLowerCase();
        const code = String(b.code ?? "").trim();
        const id = await sha256(email);
        if (isReviewer(env, email)) {
          if (await limited(env, `v:${id}`, 20, 3600)) return json(req, env, { error: "rate_limited" }, 429);
          if (code !== env.REVIEW_CODE) return json(req, env, { error: "invalid_code" }, 401);
        } else {
          // Counting the try and reading the code is one statement, so guesses in parallel all count.
          const row = await env.DB.prepare("UPDATE codes SET tries = tries + 1 WHERE email_hash = ? AND expires_at > ? RETURNING code_hash, tries")
            .bind(id, Date.now()).first<{ code_hash: string; tries: number }>();
          if (!row || row.tries > CODE_TRIES || row.code_hash !== (await sha256(`${id}:${code}`)))
            return json(req, env, { error: "invalid_code" }, 401);
          // Single use: only the request that removes it gets a session.
          const used = await env.DB.prepare("DELETE FROM codes WHERE email_hash = ? AND code_hash = ? RETURNING email_hash")
            .bind(id, row.code_hash).first();
          if (!used) return json(req, env, { error: "invalid_code" }, 401);
        }
        await env.DB.prepare("INSERT OR IGNORE INTO users (id, email, created_at) VALUES (?,?,?)")
          .bind(crypto.randomUUID(), email, Date.now()).run();
        const u = (await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first<{ id: string }>())!;
        const token = rand(32);
        await env.DB.prepare("INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?,?,?,?)")
          .bind(await sha256(token), u.id, Date.now(), Date.now() + SESSION_DAYS * 86400_000).run();
        return json(req, env, { token, user: u.id });
      }

      const uid = await auth(req, env);
      if (!uid) return json(req, env, { error: "unauthorized" }, 401);

      if (url.pathname === "/auth/logout" && req.method === "POST") {
        await env.DB.prepare("DELETE FROM sessions WHERE token_hash = ?")
          .bind(await sha256((req.headers.get("authorization") ?? "").replace(/^Bearer /, ""))).run();
        return json(req, env, { ok: true });
      }
      // Account deletion: wipes user, sessions and all records (ON DELETE CASCADE).
      if (url.pathname === "/account" && req.method === "DELETE") {
        await env.DB.batch([
          env.DB.prepare("DELETE FROM records WHERE user_id = ?").bind(uid),
          env.DB.prepare("DELETE FROM sessions WHERE user_id = ?").bind(uid),
          env.DB.prepare("DELETE FROM users WHERE id = ?").bind(uid),
        ]);
        return json(req, env, { ok: true });
      }
      // Push: last write wins per record (client updatedAt)
      if (url.pathname === "/sync/push" && req.method === "POST") {
        const b = (await req.json()) as { records: { kind: string; id: string; data: unknown; updatedAt: number; deleted?: boolean }[] };
        if (!Array.isArray(b.records) || b.records.length > 500) return json(req, env, { error: "bad_batch" }, 400);
        if (b.records.length === 0) return json(req, env, { ok: true });
        if (await limited(env, `push:${uid}`, 1000, 3600)) return json(req, env, { error: "rate_limited" }, 429);
        // A phone with its clock in the future must not win forever.
        const latest = Date.now() + 60_000;
        const rows = [];
        for (const r of b.records) {
          const data = r.deleted ? null : JSON.stringify(r.data ?? null);
          if (typeof r.kind !== "string" || typeof r.id !== "string" || !r.kind || !r.id || r.kind.length > 40 || r.id.length > 200
            || !Number.isFinite(r.updatedAt) || (data?.length ?? 0) > MAX_RECORD) return json(req, env, { error: "bad_record" }, 400);
          rows.push({ k: r.kind, i: r.id, d: data, u: Math.min(Math.trunc(r.updatedAt), latest), x: r.deleted ? 1 : 0 });
        }
        // One statement for the whole batch. REPLACE gives the row a new seq, so every device pulls it again.
        await env.DB.prepare(
          `INSERT OR REPLACE INTO records (user_id, kind, id, data, updated_at, deleted)
           SELECT ?1, j.value ->> 'k', j.value ->> 'i', j.value ->> 'd', j.value ->> 'u', j.value ->> 'x'
           FROM json_each(?2) j
           LEFT JOIN records r ON r.user_id = ?1 AND r.kind = j.value ->> 'k' AND r.id = j.value ->> 'i'
           WHERE r.id IS NULL OR j.value ->> 'u' > r.updated_at`).bind(uid, JSON.stringify(rows)).run();
        return json(req, env, { ok: true });
      }
      // Pull everything changed since cursor
      if (url.pathname === "/sync/pull" && req.method === "GET") {
        const since = parseInt(url.searchParams.get("since") ?? "0", 10) || 0;
        const rows = await env.DB.prepare(
          "SELECT kind, id, data, updated_at, deleted, seq FROM records WHERE user_id = ? AND seq > ? ORDER BY seq LIMIT 500")
          .bind(uid, since).all();
        const list = rows.results as { seq: number }[];
        return json(req, env, { records: rows.results, cursor: list.length ? list[list.length - 1].seq : since });
      }
      return json(req, env, { error: "not_found" }, 404);
    } catch {
      return json(req, env, { error: "server_error" }, 500); // never leak internals
    }
  },
};
