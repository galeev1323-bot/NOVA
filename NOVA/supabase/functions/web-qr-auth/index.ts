import { createClient } from "npm:@supabase/supabase-js@2";

const SITE_ORIGIN = "https://galeev1323-bot.github.io";
const encoder = new TextEncoder();
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function headersFor(origin: string | null) {
  const headers: Record<string, string> = {
    "Access-Control-Allow-Headers": "authorization, apikey, content-type",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Content-Type": "application/json",
    "Vary": "Origin",
    "Cache-Control": "no-store",
  };
  if (origin === SITE_ORIGIN) headers["Access-Control-Allow-Origin"] = SITE_ORIGIN;
  return headers;
}
function reply(body: unknown, status = 200, origin: string | null = null) {
  return new Response(JSON.stringify(body), { status, headers: headersFor(origin) });
}
const hex = (bytes: Uint8Array) => [...bytes].map((b) => b.toString(16).padStart(2, "0")).join("");
const randomSecret = () => {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return btoa(String.fromCharCode(...bytes)).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
};
async function digest(value: string) {
  return hex(new Uint8Array(await crypto.subtle.digest("SHA-256", encoder.encode(value))));
}
function safeEqual(a: string, b: string) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

const secretKeys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}");
const serviceKey = secretKeys.default ?? Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
if (!serviceKey) throw new Error("Supabase server secret is not configured");
const admin = createClient(Deno.env.get("SUPABASE_URL")!, serviceKey, {
  auth: { autoRefreshToken: false, persistSession: false },
});

Deno.serve(async (req: Request) => {
  const origin = req.headers.get("Origin");
  if (origin && origin !== SITE_ORIGIN) {
    return new Response("Origin not allowed", { status: 403, headers: { "Vary": "Origin" } });
  }
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: headersFor(origin) });
  if (req.method !== "POST") return reply({ error: "Method not allowed" }, 405, origin);
  if (!req.headers.get("content-type")?.toLowerCase().includes("application/json")) {
    return reply({ error: "Content-Type must be application/json" }, 415, origin);
  }

  try {
    const body = await req.json();
    if (!body || typeof body !== "object" || Array.isArray(body)) return reply({ error: "Invalid request" }, 400, origin);
    const action = String(body.action ?? "");

    if (action === "start") {
      await admin.from("web_login_sessions")
        .delete()
        .lt("expires_at", new Date(Date.now() - 86_400_000).toISOString());
      const id = crypto.randomUUID();
      const browserSecret = randomSecret();
      const scanSecret = randomSecret();
      const expiresAt = new Date(Date.now() + 120_000).toISOString();
      const { error } = await admin.from("web_login_sessions").insert({
        id,
        browser_secret_hash: await digest(browserSecret),
        scan_secret_hash: await digest(scanSecret),
        expires_at: expiresAt,
      });
      if (error) throw error;
      return reply({ id, browser_secret: browserSecret, qr: { v: 1, id, secret: scanSecret }, expires_at: expiresAt }, 200, origin);
    }

    if (action === "status" || action === "complete") {
      const id = String(body.id ?? "");
      const browserSecret = String(body.browser_secret ?? "");
      if (!uuid.test(id) || browserSecret.length < 32 || browserSecret.length > 128) return reply({ error: "Invalid session" }, 400, origin);
      const { data: row, error } = await admin.from("web_login_sessions")
        .select("id,browser_secret_hash,status,magic_token_hash,expires_at")
        .eq("id", id).maybeSingle();
      if (error) throw error;
      if (!row || !safeEqual(row.browser_secret_hash, await digest(browserSecret))) return reply({ error: "Invalid session" }, 404, origin);
      if (new Date(row.expires_at).getTime() <= Date.now()) {
        if (row.status !== "consumed" && row.status !== "expired") {
          await admin.from("web_login_sessions").update({ status: "expired", magic_token_hash: null })
            .eq("id", id).eq("status", row.status);
        }
        return reply({ status: "expired" }, 200, origin);
      }
      if (action === "status") return reply({ status: row.status }, 200, origin);
      if (row.status !== "approved" || !row.magic_token_hash) return reply({ error: "Session is not approved" }, 409, origin);

      const tokenHash = row.magic_token_hash;
      const { data: consumed, error: consumeError } = await admin.from("web_login_sessions")
        .update({ status: "consumed", magic_token_hash: null, completed_at: new Date().toISOString() })
        .eq("id", id).eq("status", "approved").eq("magic_token_hash", tokenHash)
        .gt("expires_at", new Date().toISOString()).select("id").maybeSingle();
      if (consumeError) throw consumeError;
      if (!consumed) return reply({ error: "Login token was already used or expired" }, 409, origin);
      return reply({ token_hash: tokenHash, type: "magiclink" }, 200, origin);
    }

    if (action === "confirm") {
      const authHeader = req.headers.get("Authorization") ?? "";
      const accessToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7) : "";
      if (!accessToken || accessToken.length > 8192) return reply({ error: "Sign in to NOVA first" }, 401, origin);
      const { data: authData, error: authError } = await admin.auth.getUser(accessToken);
      const user = authData.user;
      if (authError || !user?.id || !user.email) return reply({ error: "QR sign-in currently requires a NOVA account with a confirmed email address" }, 401, origin);
      if (!user.email_confirmed_at) return reply({ error: "Confirm the email address on your NOVA account before using QR sign-in" }, 403, origin);

      const id = String(body.id ?? "");
      const scanSecret = String(body.secret ?? "");
      if (!uuid.test(id) || scanSecret.length < 32 || scanSecret.length > 128) return reply({ error: "Invalid QR code" }, 400, origin);
      const { data: row, error } = await admin.from("web_login_sessions")
        .select("id,scan_secret_hash,status,expires_at").eq("id", id).maybeSingle();
      if (error) throw error;
      if (!row || !safeEqual(row.scan_secret_hash, await digest(scanSecret))) return reply({ error: "QR code is invalid" }, 404, origin);
      if (row.status !== "pending" || new Date(row.expires_at).getTime() <= Date.now()) return reply({ error: "QR code has expired or was already used" }, 409, origin);

      const { data: linkData, error: linkError } = await admin.auth.admin.generateLink({ type: "magiclink", email: user.email });
      const tokenHash = linkData?.properties?.hashed_token;
      if (linkError || !tokenHash) throw linkError ?? new Error("Could not create a one-time login token");

      const { data: updated, error: updateError } = await admin.from("web_login_sessions")
        .update({ status: "approved", user_id: user.id, magic_token_hash: tokenHash, approved_at: new Date().toISOString() })
        .eq("id", id).eq("status", "pending").gt("expires_at", new Date().toISOString())
        .select("id").maybeSingle();
      if (updateError) throw updateError;
      if (!updated) return reply({ error: "QR code was already confirmed or expired" }, 409, origin);
      return reply({ status: "approved" }, 200, origin);
    }

    return reply({ error: "Unknown action" }, 400, origin);
  } catch (error) {
    console.error("web-qr-auth error", error);
    return reply({ error: "QR sign-in temporarily unavailable" }, 500, origin);
  }
});