// Supabase Edge Function: play-refunds (1.0.0)
//
// Once a day (Supabase → Integrations → Cron, or any scheduler) it asks Google Play for the
// purchases that were refunded, charged back or cancelled in the last 30 days (Voided Purchases
// API) and marks them in public.purchases: status = 'refunded', refunded_at = when it happened.
// It never takes anything back from a player: the admin site lists refunded purchases and an
// admin decides (管理後台 → 存檔健檢).
//
// Secrets (Supabase → Edge Functions → Secrets; never in the repo):
//   GOOGLE_SERVICE_ACCOUNT_JSON  the same service account as verify-purchase (needs 查看財務資料
//                                and 管理訂單和訂閱 for the app in Play Console)
//   REFUNDS_CRON_SECRET          any long random text; the scheduler sends it as the
//                                x-cron-secret header, so nobody else can run this
//   PLAY_PACKAGE_NAME            optional, defaults to com.islandsurvival.app
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided by Supabase itself.
import { createClient } from "jsr:@supabase/supabase-js@2";

// The same Google sign-in as verify-purchase/rules.ts, copied so this function is one file and
// can be pasted into the Supabase dashboard (no CLI needed).
function base64Url(bytes: Uint8Array): string {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}


async function serviceAccountJwt(sa: { client_email: string; private_key: string }, nowSeconds: number): Promise<string> {
  const enc = (o: unknown) => base64Url(new TextEncoder().encode(JSON.stringify(o)));
  const unsigned = `${enc({ alg: "RS256", typ: "JWT" })}.${enc({
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/androidpublisher",
    aud: "https://oauth2.googleapis.com/token",
    iat: nowSeconds,
    exp: nowSeconds + 3600,
  })}`;
  const pem = sa.private_key.replace(/-----[A-Z ]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  return `${unsigned}.${base64Url(sig)}`;
}

const PACKAGE = Deno.env.get("PLAY_PACKAGE_NAME") ?? "com.islandsurvival.app";
const DAY_MS = 24 * 3600 * 1000;

function reply(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

async function googleAccessToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const sa = JSON.parse(Deno.env.get("GOOGLE_SERVICE_ACCOUNT_JSON") ?? "{}");
  const assertion = await serviceAccountJwt(sa, now);
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
  });
  const j = await r.json();
  if (!j.access_token) throw new Error("google_auth");
  return j.access_token;
}

/**
 * Every voided purchase since [startMs] (one-time products and subscriptions): purchase token
 * → when it was voided. A subscription month is recorded as "<token>#<order>" (verify-purchase),
 * so it is listed under that key too.
 */
async function voided(startMs: number): Promise<Map<string, number>> {
  const access = await googleAccessToken();
  const out = new Map<string, number>();
  let page: string | undefined;
  for (let i = 0; i < 50; i++) {
    const q = new URLSearchParams({ startTime: String(startMs), maxResults: "1000", type: "1" });
    if (page) q.set("token", page);
    const r = await fetch(
      `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE}/purchases/voidedpurchases?${q}`,
      { headers: { Authorization: `Bearer ${access}` } },
    );
    if (!r.ok) throw new Error(`google_${r.status}`);
    const j = await r.json();
    for (const v of j.voidedPurchases ?? []) {
      if (!v.purchaseToken) continue;
      const at = Number(v.voidedTimeMillis) || Date.now();
      out.set(String(v.purchaseToken), at);
      if (v.orderId) out.set(`${v.purchaseToken}#${v.orderId}`, at);
    }
    page = j.tokenPagination?.nextPageToken;
    if (!page) break;
  }
  return out;
}

Deno.serve(async (req) => {
  const secret = Deno.env.get("REFUNDS_CRON_SECRET") ?? "";
  if (!secret || req.headers.get("x-cron-secret") !== secret) return reply({ ok: false, error: "forbidden" }, 403);
  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { persistSession: false },
  });
  try {
    const list = await voided(Date.now() - 30 * DAY_MS);
    let marked = 0;
    for (const [token, at] of list) {
      const { data } = await admin.from("purchases")
        .update({ status: "refunded", refunded_at: new Date(at).toISOString() })
        .eq("purchase_token", token).eq("status", "granted").select("id");
      marked += data?.length ?? 0;
    }
    return reply({ ok: true, voided: list.size, marked });
  } catch (e) {
    return reply({ ok: false, error: String((e as Error).message ?? e) }, 500);
  }
});
