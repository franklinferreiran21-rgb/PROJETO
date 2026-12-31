const SESSION_SECONDS = 60 * 60 * 24 * 30;
const LIMIT_WINDOW_SECONDS = 15 * 60;
const DUMMY_SALT = "c2VjdXJlLWR1bW15LXNhbHQ=";

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
      "referrer-policy": "no-referrer",
      "access-control-allow-origin": "*",
      "access-control-allow-methods": "GET, POST, OPTIONS",
      "access-control-allow-headers": "Content-Type, Authorization",
    },
  });
}

function b64url(bytes) {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}
function fromB64url(value) {
  const padded = value.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((value.length + 3) % 4);
  const binary = atob(padded);
  return Uint8Array.from(binary, c => c.charCodeAt(0));
}
async function sha256(value) {
  return b64url(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value))));
}
async function passwordHash(password, saltText) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({
    name: "PBKDF2",
    salt: fromB64url(saltText),
    iterations: 100000,
    hash: "SHA-256",
  }, key, 256);
  return b64url(new Uint8Array(bits));
}
function safeEqual(a, b) {
  const aa = new TextEncoder().encode(a);
  const bb = new TextEncoder().encode(b);
  let diff = aa.length ^ bb.length;
  for (let i = 0; i < Math.max(aa.length, bb.length); i++) diff |= (aa[i] || 0) ^ (bb[i] || 0);
  return diff === 0;
}
async function readBody(request) {
  if (!request.body) throw new Error("invalid_body");
  const reader = request.body.getReader();
  const chunks = [];
  let total = 0;
  while (true) {
    const part = await reader.read();
    if (part.done) break;
    total += part.value.byteLength;
    if (total > 4096) {
      await reader.cancel();
      throw new Error("invalid_body");
    }
    chunks.push(part.value);
  }
  const bytes = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    bytes.set(chunk, offset);
    offset += chunk.byteLength;
  }
  let value;
  try {
    value = JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(bytes));
  } catch (_) {
    throw new Error("invalid_body");
  }
  if (!value || typeof value !== "object" || Array.isArray(value)) throw new Error("invalid_body");
  return value;
}
async function rateLimit(request, env, username) {
  const now = Math.floor(Date.now() / 1000);
  await env.AUTH_DB.prepare("DELETE FROM auth_limits WHERE window_start < ?").bind(now - 86400).run();
  const ip = request.headers.get("cf-connecting-ip") || "unknown";
  const keys = [
    ["ip:" + await sha256(ip), 15],
    ["user:" + await sha256(username), 8],
  ];
  for (const [key, max] of keys) {
    await env.AUTH_DB.prepare(
      "INSERT INTO auth_limits (bucket_key, window_start, attempts) VALUES (?, ?, 1) " +
      "ON CONFLICT(bucket_key) DO UPDATE SET " +
      "attempts = CASE WHEN auth_limits.window_start <= ? THEN 1 ELSE auth_limits.attempts + 1 END, " +
      "window_start = CASE WHEN auth_limits.window_start <= ? THEN excluded.window_start ELSE auth_limits.window_start END"
    ).bind(key, now, now - LIMIT_WINDOW_SECONDS, now - LIMIT_WINDOW_SECONDS).run();
    const row = await env.AUTH_DB.prepare("SELECT attempts FROM auth_limits WHERE bucket_key = ?").bind(key).first();
    if (row && row.attempts > max) return false;
  }
  return true;
}
async function issueSession(env, userId) {
  const raw = new Uint8Array(32);
  crypto.getRandomValues(raw);
  const token = b64url(raw);
  const now = Math.floor(Date.now() / 1000);
  await env.AUTH_DB.prepare("DELETE FROM sessions WHERE expires_at <= ?").bind(now).run();
  await env.AUTH_DB.prepare(
    "INSERT INTO sessions (token_hash, user_id, expires_at, created_at) VALUES (?, ?, ?, ?)"
  ).bind(await sha256(token), userId, now + SESSION_SECONDS, now).run();
  return token;
}
async function authenticatedUser(request, env) {
  const header = request.headers.get("authorization") || "";
  if (!header.startsWith("Bearer ")) return null;
  const token = header.slice(7);
  if (token.length < 40 || token.length > 100) return null;
  const tokenHash = await sha256(token);
  const now = Math.floor(Date.now() / 1000);
  const row = await env.AUTH_DB.prepare(
    "SELECT users.id, users.username, sessions.token_hash FROM sessions " +
    "JOIN users ON users.id = sessions.user_id WHERE sessions.token_hash = ? AND sessions.expires_at > ?"
  ).bind(tokenHash, now).first();
  return row || null;
}
async function handle(request, env) {
  const url = new URL(request.url);
  if (request.method === "OPTIONS") return json({ ok: true });
  if (request.method === "GET" && url.pathname === "/health") return json({ status: "ok" });
  if (!(request.method === "POST" || (request.method === "GET" && url.pathname === "/me"))) return json({ error: "not_found" }, 404);

  if (request.method === "POST" && url.pathname === "/register") {
    const body = await readBody(request);
    const username = typeof body.username === "string" ? body.username.trim().toLowerCase() : "";
    const password = typeof body.password === "string" ? body.password : "";
    if (!/^[a-z0-9_]{3,24}$/.test(username)) return json({ error: "Nome de usuário deve ter 3 a 24 caracteres (letras, números e _)." }, 400);
    if (password.length < 10 || new TextEncoder().encode(password).length > 128) return json({ error: "A senha deve ter pelo menos 10 caracteres e no máximo 128 bytes." }, 400);
    if (!await rateLimit(request, env, username)) return json({ error: "Muitas tentativas. Aguarde 15 minutos." }, 429);
    const salt = new Uint8Array(16);
    crypto.getRandomValues(salt);
    const saltText = b64url(salt);
    const hash = await passwordHash(password, saltText);
    const id = crypto.randomUUID();
    const now = Math.floor(Date.now() / 1000);
    try {
      await env.AUTH_DB.prepare(
        "INSERT INTO users (id, username, password_salt, password_hash, created_at) VALUES (?, ?, ?, ?, ?)"
      ).bind(id, username, saltText, hash, now).run();
    } catch (_) {
      return json({ error: "Este nome de usuário já está em uso." }, 409);
    }
    const token = await issueSession(env, id);
    return json({ token, token_type: "Bearer", expires_in: SESSION_SECONDS, user: { id, username } }, 201);
  }

  if (request.method === "POST" && url.pathname === "/login") {
    const body = await readBody(request);
    const username = typeof body.username === "string" ? body.username.trim().toLowerCase() : "";
    const password = typeof body.password === "string" ? body.password : "";
    if (!/^[a-z0-9_]{3,24}$/.test(username) || password.length === 0 || new TextEncoder().encode(password).length > 128) {
      return json({ error: "Usuário ou senha inválidos." }, 400);
    }
    if (!await rateLimit(request, env, username)) return json({ error: "Muitas tentativas. Aguarde 15 minutos." }, 429);
    const user = await env.AUTH_DB.prepare(
      "SELECT id, username, password_salt, password_hash FROM users WHERE username = ?"
    ).bind(username).first();
    const candidate = await passwordHash(password, user ? user.password_salt : DUMMY_SALT);
    if (!user || !safeEqual(candidate, user.password_hash)) return json({ error: "Usuário ou senha inválidos." }, 401);
    const token = await issueSession(env, user.id);
    return json({ token, token_type: "Bearer", expires_in: SESSION_SECONDS, user: { id: user.id, username: user.username } });
  }

  if (request.method === "GET" && url.pathname === "/me") {
    const user = await authenticatedUser(request, env);
    if (!user) return json({ error: "Sessão inválida ou expirada." }, 401);
    return json({ user: { id: user.id, username: user.username } });
  }

  if (request.method === "POST" && url.pathname === "/logout") {
    const header = request.headers.get("authorization") || "";
    if (header.startsWith("Bearer ")) {
      await env.AUTH_DB.prepare("DELETE FROM sessions WHERE token_hash = ?").bind(await sha256(header.slice(7))).run();
    }
    return json({ ok: true });
  }
  return json({ error: "not_found" }, 404);
}

export default {
  async fetch(request, env) {
    try {
      return await handle(request, env);
    } catch (error) {
      console.error(JSON.stringify({ event: "auth_request_failed", message: error instanceof Error ? error.message : "unknown" }));
      if (error instanceof Error && error.message === "invalid_body") return json({ error: "Requisição inválida." }, 400);
      return json({ error: "Erro interno. Tente novamente." }, 500);
    }
  },
};
