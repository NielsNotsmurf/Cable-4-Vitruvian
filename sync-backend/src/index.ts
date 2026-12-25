// Optional login + sync API for Cable. Local data stays the source of truth; the app works without it.
export interface Env {
  DB: D1Database;
  CODES: KVNamespace;
  ALLOWED_ORIGINS: string;
  MAIL_FROM: string;
  EMAIL?: { send(m: { from: { email: string; name: string }; to: string; subject: string; text: string }): Promise<unknown> };
  EMAIL_API_KEY?: string;
  TURNSTILE_SECRET?: string;
}

const MAX_BODY = 1_000_000; // 1 MB
const SESSION_DAYS = 90;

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

// Simple fixed-window rate limit in KV (swap for the Workers Rate Limiting binding once deployed).
async function limited(env: Env, key: string, max: number, windowSec: number): Promise<boolean> {
  const k = `rl:${key}:${Math.floor(Date.now() / 1000 / windowSec)}`;
  const n = parseInt((await env.CODES.get(k)) ?? "0", 10);
  if (n >= max) return true;
  await env.CODES.put(k, String(n + 1), { expirationTtl: windowSec * 2 });
  return false;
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

async function verifyTurnstile(env: Env, token: string | undefined, ip: string): Promise<boolean> {
  if (!env.TURNSTILE_SECRET) return true; // dev only
  if (!token) return false;
  const r = await fetch("https://challenges.cloudflare.com/turnstile/v0/siteverify", {
    method: "POST",
    body: new URLSearchParams({ secret: env.TURNSTILE_SECRET, response: token, remoteip: ip }),
  });
  return ((await r.json()) as { success: boolean }).success;
}

async function auth(req: Request, env: Env): Promise<string | null> {
  const t = (req.headers.get("authorization") ?? "").replace(/^Bearer /, "");
  if (!t) return null;
  const row = await env.DB.prepare("SELECT user_id, expires_at FROM sessions WHERE token_hash = ?")
    .bind(await sha256(t)).first<{ user_id: string; expires_at: number }>();
  return row && row.expires_at > Date.now() ? row.user_id : null;
}

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: cors(req, env) });
    const url = new URL(req.url);
    const ip = req.headers.get("cf-connecting-ip") ?? "unknown";
    if (Number(req.headers.get("content-length") ?? 0) > MAX_BODY) return json(req, env, { error: "too_large" }, 413);
    try {
      // 1. Ask for a login code
      if (url.pathname === "/auth/request" && req.method === "POST") {
        const b = (await req.json()) as { email?: string; turnstile?: string };
        const email = (b.email ?? "").trim().toLowerCase();
        if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) || email.length > 254) return json(req, env, { error: "bad_email" }, 400);
        if (await limited(env, `ip:${ip}`, 10, 3600) || await limited(env, `em:${await sha256(email)}`, 5, 3600))
          return json(req, env, { error: "rate_limited" }, 429);
        if (!(await verifyTurnstile(env, b.turnstile, ip))) return json(req, env, { error: "captcha" }, 400);
        const code = code6();
        await env.CODES.put(`code:${await sha256(email)}`, await sha256(code), { expirationTtl: 600 });
        await sendCode(env, email, code);
        return json(req, env, { ok: true }); // same answer whether or not the account exists
      }
      // 2. Exchange code for a session
      if (url.pathname === "/auth/verify" && req.method === "POST") {
        const b = (await req.json()) as { email?: string; code?: string };
        const email = (b.email ?? "").trim().toLowerCase();
        if (await limited(env, `v:${await sha256(email)}`, 10, 600)) return json(req, env, { error: "rate_limited" }, 429);
        const key = `code:${await sha256(email)}`;
        const stored = await env.CODES.get(key);
        if (!stored || stored !== (await sha256(b.code ?? ""))) return json(req, env, { error: "invalid_code" }, 401);
        await env.CODES.delete(key); // single use
        let u = await env.DB.prepare("SELECT id FROM users WHERE email = ?").bind(email).first<{ id: string }>();
        if (!u) {
          u = { id: crypto.randomUUID() };
          await env.DB.prepare("INSERT INTO users (id, email, created_at) VALUES (?,?,?)").bind(u.id, email, Date.now()).run();
        }
        const token = rand(32);
        await env.DB.prepare("INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?,?,?,?)")
          .bind(await sha256(token), u.id, Date.now(), Date.now() + SESSION_DAYS * 86400_000).run();
        return json(req, env, { token });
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
        await env.DB.batch(b.records.map((r) =>
          env.DB.prepare(
            `INSERT INTO records (user_id, kind, id, data, updated_at, deleted) VALUES (?,?,?,?,?,?)
             ON CONFLICT(user_id, kind, id) DO UPDATE SET data=excluded.data, updated_at=excluded.updated_at,
               deleted=excluded.deleted, seq=(SELECT COALESCE(MAX(seq),0)+1 FROM records)
             WHERE excluded.updated_at > records.updated_at`)
            .bind(uid, String(r.kind).slice(0, 40), String(r.id).slice(0, 80),
              r.deleted ? null : JSON.stringify(r.data), r.updatedAt, r.deleted ? 1 : 0)));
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
