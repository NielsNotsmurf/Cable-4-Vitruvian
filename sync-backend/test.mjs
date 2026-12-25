// Runs the Worker locally (Miniflare) and checks login, limits and sync. `npm test`.
// `node test.mjs serve` keeps it running on :8788 for the apps; login codes are printed.
import { Miniflare, convertV4MiniflareOptions } from "miniflare";
import { createHash } from "node:crypto";
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import assert from "node:assert/strict";

const out = path.join(fs.mkdtempSync(path.join(os.tmpdir(), "cable-")), "w.js");
execFileSync("npx", ["esbuild", "src/index.ts", "--bundle", "--format=esm", `--outfile=${out}`, "--log-level=error"]);
const mails = [];
const serve = process.argv[2] === "serve";
const mf = new Miniflare(convertV4MiniflareOptions({
  modules: true, script: fs.readFileSync(out, "utf8"), compatibilityDate: "2025-01-01", d1Databases: ["DB"], port: serve ? 8788 : 0,
  bindings: { ALLOWED_ORIGINS: "http://localhost:8080", MAIL_FROM: "Cable <a@b.c>", EMAIL_API_KEY: "x", REVIEW_EMAIL: "review@x.nl", REVIEW_CODE: "123456789" },
  // Stands in for the mail provider.
  outboundService: async (r) => { const m = await r.json(); mails.push(m); if (serve) console.log(m.to[0], m.subject); return new Response("{}"); },
}));
const db = await mf.getD1Database("DB");
for (const q of fs.readFileSync("schema.sql", "utf8").replace(/--.*$/gm, "").split(";").map((x) => x.replace(/\s+/g, " ").trim()).filter(Boolean)) await db.prepare(q).run();
if (serve) { console.log("ready"); await new Promise(() => {}); }

const sha = (s) => createHash("sha256").update(s).digest("hex");
function pow(email) {
  const t = Date.now();
  for (let n = 0; ; n++) if (sha(`${email}:${t}:${n}`).startsWith("0000")) return { t, n };
}
const call = async (method, p, body, token, ip = "1.1.1.1") => {
  const r = await mf.dispatchFetch("http://x" + p, {
    method, headers: { "content-type": "application/json", "cf-connecting-ip": ip, ...(token ? { authorization: "Bearer " + token } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  return [r.status, await r.json()];
};
const ask = (email, ip) => call("POST", "/auth/request", { email, pow: pow(email) }, null, ip);
const login = async (email) => {
  assert.equal((await ask(email, email))[0], 200);
  return (await call("POST", "/auth/verify", { email, code: mails.at(-1).subject.slice(-6) }))[1].token;
};
const push = (t, ...records) => call("POST", "/sync/push", { records }, t);
const pull = async (t, since = 0) => (await call("GET", "/sync/pull?since=" + since, null, t))[1];
const rec = (id, x, updatedAt, kind = "w") => ({ kind, id, data: { x }, updatedAt });

// Login
assert.equal((await call("POST", "/auth/request", { email: "a@a.nl" }))[1].error, "bot_check");
const a = await login("a@a.nl"), a2 = await login("a@a.nl"), b = await login("b@b.nl");
assert.ok(a && a2 && b);
assert.equal((await call("POST", "/auth/verify", { email: "a@a.nl", code: mails.at(-2).subject.slice(-6) }))[0], 401, "a code works once");

// Guessing in parallel: 5 tries, then even the right code is refused
await ask("c@c.nl", "c");
const right = mails.at(-1).subject.slice(-6);
await Promise.all(Array.from({ length: 40 }, () => call("POST", "/auth/verify", { email: "c@c.nl", code: "wrong!" })));
assert.equal((await call("POST", "/auth/verify", { email: "c@c.nl", code: right }))[0], 401);
const parallel = await Promise.all(Array.from({ length: 12 }, () => ask("d@d.nl", "d")));
assert.equal(parallel.filter(([s]) => s === 200).length, 5, "5 codes an hour per address, also in parallel");

// Store reviewer: fixed code, no mail
const before = mails.length;
await ask("review@x.nl", "r");
assert.equal(mails.length, before);
assert.ok((await call("POST", "/auth/verify", { email: "review@x.nl", code: "123456789" }))[1].token);
assert.equal((await call("POST", "/auth/verify", { email: "review@x.nl", code: "1" }))[0], 401);

// Sync
await push(a, rec("1", 1, 10), rec("2", 2, 10));
let p = await pull(a2);
assert.deepEqual(p.records.map((r) => [r.id, r.data]), [["1", '{"x":1}'], ["2", '{"x":2}']]);
assert.equal((await pull(b)).records.length, 0, "accounts can't see each other");
await push(a2, rec("1", 9, 20));
await push(a, rec("1", 0, 5));
p = await pull(a, p.cursor);
assert.deepEqual(p.records.map((r) => [r.id, r.data, r.updated_at]), [["1", '{"x":9}', 20]], "newest wins and is pulled again");
await push(b, rec("1", "b", 1));
await push(a, rec("1", 10, 30), { kind: "w", id: "2", deleted: true, updatedAt: 30 });
p = await pull(a2, p.cursor);
assert.deepEqual(p.records.map((r) => [r.id, r.data, r.deleted]), [["1", '{"x":10}', 0], ["2", null, 1]]);
assert.equal((await push(a))[0], 200);
assert.equal((await push(a, { kind: "w", id: "9", data: "z".repeat(70_000), updatedAt: 1 }))[0], 400);
await push(a, rec("future", 1, Date.now() + 1e12));
assert.ok((await pull(a, p.cursor)).records[0].updated_at < Date.now() + 120_000);
await push(a, ...Array.from({ length: 500 }, (_, i) => rec("m" + i, i, 1)));
let since = 0, n = 0;
for (let page; (page = await pull(a2, since)).records.length; since = page.cursor) n += page.records.length;
assert.equal(n, 503);

// Account deletion signs every device out and leaves the other account alone
assert.equal((await call("DELETE", "/account", null, a))[0], 200);
assert.equal((await call("GET", "/sync/pull", null, a2))[0], 401);
assert.equal((await db.prepare("SELECT COUNT(*) n FROM records").first()).n, 1);
assert.equal((await pull(b)).records.length, 1);
console.log("all backend checks passed");
await mf.dispose();
