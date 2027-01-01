const SESSION_SECONDS = 60 * 60 * 24 * 30;
const LIMIT_WINDOW_SECONDS = 15 * 60;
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
      "access-control-allow-headers": "Content-Type, Authorization, Idempotency-Key",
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
    "SELECT users.id, users.username, users.player_nick, sessions.token_hash FROM sessions " +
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
  if (!(request.method === "POST" || (request.method === "GET" && ["/me", "/wallet", "/missions"].includes(url.pathname)))) return json({ error: "not_found" }, 404);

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
      "SELECT id, player_nick FROM users WHERE google_sub = ?"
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
      if (!user) user = { id, player_nick: null };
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
      user: { id: user.id, provider: "google", email: googleUser.email, name: googleUser.name, player_nick: user.player_nick || null, needs_nickname: !user.player_nick },
    });
  }

  if (request.method === "GET" && url.pathname === "/me") {
    const user = await authenticatedUser(request, env);
    if (!user) return json({ error: "Sessão inválida ou expirada." }, 401);
    const playerNick = user.player_nick || null;
    return json({ user: { id: user.id, player_nick: playerNick, needs_nickname: playerNick === null } });
  }


  if (request.method === "GET" && (url.pathname === "/wallet" || url.pathname === "/missions")) {
    const user = await authenticatedUser(request, env);
    if (!user) return json({ error: "Sessão inválida ou expirada." }, 401);
    const now = Math.floor(Date.now() / 1000);
    await env.AUTH_DB.prepare(
      "INSERT OR IGNORE INTO wallets (user_id, money, diamonds, updated_at) VALUES (?, 0, 0, ?)"
    ).bind(user.id, now).run();
    const wallet = await env.AUTH_DB.prepare(
      "SELECT money, diamonds FROM wallets WHERE user_id = ?"
    ).bind(user.id).first();
    if (url.pathname === "/wallet") return json({ money: wallet.money, diamonds: wallet.diamonds });
    const claim = await env.AUTH_DB.prepare(
      "SELECT claimed_at FROM mission_claims WHERE user_id = ? AND mission_id = ?"
    ).bind(user.id, "create_account").first();
    return json({ missions: [{
      id: "create_account", title: "Crie sua conta",
      description: "Crie uma conta no Tiro no Alvo.",
      progress: claim ? 1 : 0, target: 1, reward: { money: 5000, diamonds: 0 },
      completed: !!claim, claimed: !!claim, claimable: !claim
    }] });
  }

  if (request.method === "POST" && url.pathname === "/missions/claim") {
    const user = await authenticatedUser(request, env);
    if (!user) return json({ error: "Sessão inválida ou expirada." }, 401);
    const body = await readBody(request);
    if (body.mission_id !== "create_account") return json({ error: "Missão inválida." }, 404);
    const account = await env.AUTH_DB.prepare("SELECT created_at FROM users WHERE id = ?").bind(user.id).first();
    if (!account) return json({ error: "Conta não encontrada." }, 404);
    const now = Math.floor(Date.now() / 1000);
    const operationId = crypto.randomUUID();
    await env.AUTH_DB.prepare(
      "INSERT OR IGNORE INTO wallets (user_id, money, diamonds, updated_at) VALUES (?, 0, 0, ?)"
    ).bind(user.id, now).run();
    await env.AUTH_DB.batch([
      env.AUTH_DB.prepare(
        "INSERT OR IGNORE INTO mission_claims (user_id, mission_id, operation_id, claimed_at) VALUES (?, ?, ?, ?)"
      ).bind(user.id, "create_account", operationId, now),
      env.AUTH_DB.prepare(
        "UPDATE wallets SET money = money + 5000, updated_at = ? WHERE user_id = ? AND EXISTS (SELECT 1 FROM mission_claims WHERE user_id = ? AND mission_id = ? AND operation_id = ?)"
      ).bind(now, user.id, user.id, "create_account", operationId),
      env.AUTH_DB.prepare(
        "INSERT OR IGNORE INTO wallet_transactions (id, user_id, currency, amount, reason, reference_id, created_at) SELECT ?, ?, 'money', 5000, 'mission_reward', 'create_account', ? WHERE EXISTS (SELECT 1 FROM mission_claims WHERE user_id = ? AND mission_id = ? AND operation_id = ?)"
      ).bind(crypto.randomUUID(), user.id, now, user.id, "create_account", operationId)
    ]);
    const claimed = await env.AUTH_DB.prepare(
      "SELECT operation_id FROM mission_claims WHERE user_id = ? AND mission_id = ?"
    ).bind(user.id, "create_account").first();
    if (!claimed || claimed.operation_id !== operationId) {
      return json({ error: "Esta recompensa já foi resgatada." }, 409);
    }
    const wallet = await env.AUTH_DB.prepare(
      "SELECT money, diamonds FROM wallets WHERE user_id = ?"
    ).bind(user.id).first();
    return json({ ok: true, reward: { money: 5000, diamonds: 0 }, wallet });
  }

  if (request.method === "POST" && url.pathname === "/shop/purchase") {
    const user = await authenticatedUser(request, env);
    if (!user) return json({ error: "Sessão inválida ou expirada." }, 401);
    const body = await readBody(request);
    const itemId = typeof body.item_id === "string" ? body.item_id.trim() : "";
    const idempotencyKey = request.headers.get("Idempotency-Key") || "";
    if (!/^[A-Za-z0-9_-]{1,80}$/.test(itemId) ||
        !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(idempotencyKey)) {
      return json({ error: "Compra inválida ou sem chave de segurança." }, 400);
    }
    const previous = await env.AUTH_DB.prepare(
      "SELECT id, item_id, currency, price FROM purchases WHERE user_id = ? AND idempotency_key = ?"
    ).bind(user.id, idempotencyKey).first();
    if (previous) return json({ ok: true, duplicate: true, purchase: previous });
    const item = await env.AUTH_DB.prepare(
      "SELECT item_id, currency, price FROM shop_items WHERE item_id = ? AND active = 1"
    ).bind(itemId).first();
    if (!item) return json({ error: "Item indisponível." }, 404);
    const now = Math.floor(Date.now() / 1000);
    await env.AUTH_DB.prepare(
      "INSERT OR IGNORE INTO wallets (user_id, money, diamonds, updated_at) VALUES (?, 0, 0, ?)"
    ).bind(user.id, now).run();
    const wallet = await env.AUTH_DB.prepare(
      "SELECT money, diamonds FROM wallets WHERE user_id = ?"
    ).bind(user.id).first();
    if (wallet[item.currency] < item.price) return json({ error: "Saldo insuficiente." }, 409);
    const purchaseId = crypto.randomUUID();
    await env.AUTH_DB.batch([
      env.AUTH_DB.prepare(
        "INSERT OR IGNORE INTO purchases (id, user_id, item_id, currency, price, idempotency_key, created_at) SELECT ?, ?, item_id, currency, price, ?, ? FROM shop_items WHERE item_id = ? AND active = 1 AND EXISTS (SELECT 1 FROM wallets WHERE user_id = ? AND " + item.currency + " >= shop_items.price)"
      ).bind(purchaseId, user.id, idempotencyKey, now, itemId, user.id),
      env.AUTH_DB.prepare(
        "UPDATE wallets SET " + item.currency + " = " + item.currency + " - ?, updated_at = ? WHERE user_id = ? AND EXISTS (SELECT 1 FROM purchases WHERE id = ? AND user_id = ?)"
      ).bind(item.price, now, user.id, purchaseId, user.id),
      env.AUTH_DB.prepare(
        "INSERT INTO inventory (user_id, item_id, quantity, updated_at) SELECT ?, ?, 1, ? WHERE EXISTS (SELECT 1 FROM purchases WHERE id = ? AND user_id = ?) ON CONFLICT(user_id, item_id) DO UPDATE SET quantity = inventory.quantity + 1, updated_at = excluded.updated_at"
      ).bind(user.id, itemId, now, purchaseId, user.id),
      env.AUTH_DB.prepare(
        "INSERT INTO wallet_transactions (id, user_id, currency, amount, reason, reference_id, created_at) SELECT ?, ?, ?, ?, 'purchase', ?, ? WHERE EXISTS (SELECT 1 FROM purchases WHERE id = ? AND user_id = ?)"
      ).bind(crypto.randomUUID(), user.id, item.currency, -item.price, purchaseId, now, purchaseId, user.id)
    ]);
    const purchase = await env.AUTH_DB.prepare(
      "SELECT id, item_id, currency, price FROM purchases WHERE id = ? AND user_id = ?"
    ).bind(purchaseId, user.id).first();
    if (!purchase) return json({ error: "Saldo insuficiente ou compra já processada. Atualize a loja." }, 409);
    const updatedWallet = await env.AUTH_DB.prepare(
      "SELECT money, diamonds FROM wallets WHERE user_id = ?"
    ).bind(user.id).first();
    return json({ ok: true, purchase, wallet: updatedWallet });
  }

  if (request.method === "POST" && url.pathname === "/profile/nick") {
    const user = await authenticatedUser(request, env);
    if (!user) return json({ error: "Sessão inválida ou expirada." }, 401);

    const body = await readBody(request);
    const nickname = typeof body.nickname === "string" ? body.nickname.trim() : "";
    if (!/^[A-Za-z0-9_]{3,16}$/.test(nickname)) {
      return json({ error: "O nick deve ter de 3 a 16 caracteres: letras, números ou _." }, 400);
    }
    if (user.player_nick) {
      return json({ error: "Seu nick já foi definido nesta conta." }, 409);
    }

    try {
      await env.AUTH_DB.prepare(
        "UPDATE users SET player_nick = ? WHERE id = ? AND player_nick IS NULL"
      ).bind(nickname, user.id).run();
    } catch (error) {
      const message = error instanceof Error ? error.message : "";
      if (/unique constraint/i.test(message)) {
        return json({ error: "Esse nick já está em uso. Escolha outro." }, 409);
      }
      throw error;
    }

    const saved = await env.AUTH_DB.prepare(
      "SELECT player_nick FROM users WHERE id = ?"
    ).bind(user.id).first();
    if (!saved || saved.player_nick !== nickname) {
      return json({ error: "Não foi possível salvar esse nick. Tente outro." }, 409);
    }
    return json({ ok: true, player_nick: saved.player_nick });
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
