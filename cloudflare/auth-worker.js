const SESSION_SECONDS = 60 * 60 * 24 * 30;
const LIMIT_WINDOW_SECONDS = 15 * 60;
const DUMMY_SALT = "c2VjdXJlLWR1bW15LXNhbHQ=";
const GOOGLE_CLIENT_ID = "842770173252-od00acupo6o5m4g6liiaasgd7qgqksh6.apps.googleusercontent.com";
let googleJwksCache = null;
let googleJwksExpiresAt = 0;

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
async function googleSigningKey(kid) {
  const now = Date.now();
  if (!googleJwksCache || now >= googleJwksExpiresAt) {
    const response = await fetch("https://www.googleapis.com/oauth2/v3/certs", {
      headers: { "accept": "application/json" },
    });
    if (!response.ok) throw new Error("google_keys_unavailable");
    const data = await response.json();
    googleJwksCache = Array.isArray(data.keys) ? data.keys : [];
    const cacheControl = response.headers.get("cache-control") || "";
    const match = cacheControl.match(/max-age=(\d+)/i);
    googleJwksExpiresAt = now + Math.min(match ? Number(match[1]) : 3600, 21600) * 1000;
  }
  return googleJwksCache.find(key => key.kid === kid && key.kty === "RSA" && key.use === "sig") || null;
}

async function verifyGoogleIdToken(idToken) {
  if (typeof idToken !== "string" || idToken.length < 100 || idToken.length > 8192) return null;
  const parts = idToken.split(".");
  if (parts.length !== 3) return null;
  let header, claims;
  try {
    header = JSON.parse(new TextDecoder().decode(fromB64url(parts[0])));
    claims = JSON.parse(new TextDecoder().decode(fromB64url(parts[1])));
  } catch (_) {
    return null;
  }
  if (header.alg !== "RS256" || typeof header.kid !== "string") return null;
  const keyData = await googleSigningKey(header.kid);
  if (!keyData) return null;
  let validSignature = false;
  try {
    const publicKey = await crypto.subtle.importKey(
      "jwk", keyData, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]
    );
    validSignature = await crypto.subtle.verify(
      "RSASSA-PKCS1-v1_5", publicKey, fromB64url(parts[2]),
      new TextEncoder().encode(parts[0] + "." + parts[1])
    );
  } catch (_) {
    return null;
  }
  if (!validSignature) return null;
  const now = Math.floor(Date.now() / 1000);
  const issuerValid = claims.iss === "https://accounts.google.com" || claims.iss === "accounts.google.com";
  const audienceValid = claims.aud === GOOGLE_CLIENT_ID ||
    (Array.isArray(claims.aud) && claims.aud.includes(GOOGLE_CLIENT_ID));
  if (!issuerValid || !audienceValid || !Number.isFinite(claims.exp) || claims.exp <= now ||
      !Number.isFinite(claims.iat) || claims.iat > now + 300 ||
      typeof claims.sub !== "string" || claims.sub.length < 1 || claims.sub.length > 255) return null;
  if (claims.email_verified !== true && claims.email_verified !== "true") return null;
  return {
    sub: claims.sub,
    email: typeof claims.email === "string" ? claims.email.slice(0, 320) : null,
    name: typeof claims.name === "string" ? claims.name.slice(0, 160) : null,
  };
}

async function handle(request, env) {
  const url = new URL(request.url);
  if (request.method === "OPTIONS") return json({ ok: true });
  if (request.method === "GET" && url.pathname === "/health") return json({ status: "ok" });
  if (!(request.method === "POST" || (request.method === "GET" && url.pathname === "/me"))) return json({ error: "not_found" }, 404);

  if (request.method === "POST" && url.pathname === "/google") {
    const body = await readBody(request);
    let googleUser;
    try {
      googleUser = await verifyGoogleIdToken(body.id_token);
    } catch (_) {
      console.error(JSON.stringify({ event: "google_token_validation_failed" }));
      return json({ error: "Não foi possível validar a conta Google agora." }, 503);
    }
    if (!googleUser) return json({ error: "Token Google inválido ou expirado." }, 401);
    if (!await rateLimit(request, env, googleUser.sub)) {
      return json({ error: "Muitas tentativas. Aguarde 15 minutos." }, 429);
    }

    let user = await env.AUTH_DB.prepare(
      "SELECT id, username FROM users WHERE google_sub = ?"
    ).bind(googleUser.sub).first();

    if (!user) {
      const id = crypto.randomUUID();
      const now = Math.floor(Date.now() / 1000);
      const username = "google_" + googleUser.sub;
      const unusableSalt = b64url(crypto.getRandomValues(new Uint8Array(16)));
      const unusablePasswordHash = b64url(crypto.getRandomValues(new Uint8Array(32)));
      try {
        await env.AUTH_DB.prepare(
          "INSERT INTO users (id, username, password_salt, password_hash, created_at, google_sub, email, display_name) " +
          "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
        ).bind(id, username, unusableSalt, unusablePasswordHash, now,
          googleUser.sub, googleUser.email, googleUser.name).run();
      } catch (error) {
        user = await env.AUTH_DB.prepare(
          "SELECT id, username FROM users WHERE google_sub = ?"
        ).bind(googleUser.sub).first();
        if (!user) throw error;
      }
      if (!user) user = { id, username };
    } else {
      await env.AUTH_DB.prepare(
        "UPDATE users SET email = ?, display_name = ? WHERE id = ?"
      ).bind(googleUser.email, googleUser.name, user.id).run();
    }

    const token = await issueSession(env, user.id);
    return json({
      token,
      token_type: "Bearer",
      expires_in: SESSION_SECONDS,
      user: { id: user.id, provider: "google", email: googleUser.email, name: googleUser.name },
    });
  }

  if (request.method === "POST" && url.pathname === "/register") {
    const body = await readBody(request);
    const username = typeof body.username === "string" ? body.username.trim() : "";
    const password = typeof body.password === "string" ? body.password : "";
    if (!/^[A-Za-z0-9_]{3,24}$/.test(username)) return json({ error: "Nome de usuário deve ter 3 a 24 caracteres (letras, números e _)." }, 400);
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
    const username = typeof body.username === "string" ? body.username.trim() : "";
    const password = typeof body.password === "string" ? body.password : "";
    if (!/^[A-Za-z0-9_]{3,24}$/.test(username) || password.length === 0 || new TextEncoder().encode(password).length > 128) {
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
