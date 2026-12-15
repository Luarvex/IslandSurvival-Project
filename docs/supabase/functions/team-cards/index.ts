// Supabase Edge Function: team-cards (1.0.1)
//
// Every hour (Supabase → Integrations → Cron) it keeps the 群島月卡 subscriptions
// (product archipelago_card) in step with Google Play:
//   1. Cancels the renewals of cards whose payer left the team, was kicked, or whose team was
//      disbanded (team_card_cancels, filled by the database). Google keeps the paid month; the
//      team's card runs out with it. Nothing is refunded.
//   2. Asks Google about cards that are about to run out or weren't checked for a day: a
//      renewal is recorded once in purchases ("<token>#<order>") and extends the card; a
//      cancelled or expired one stops renewing (team_card_sync decides).
// So renewals count even when the payer doesn't open the app.
//
// Secrets (Supabase → Edge Functions → Secrets; never in the repo):
//   GOOGLE_SERVICE_ACCOUNT_JSON  the same service account as verify-purchase (needs 管理訂單和訂閱)
//   REFUNDS_CRON_SECRET          the same random text as play-refunds; the scheduler sends it as
//                                the x-cron-secret header, so nobody else can run this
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
const PRODUCT = "archipelago_card";
/** Its monthly price in NT$ (PlayProducts.catalog / Teams.CARD_PRICE_TWD). */
const PRICE_TWD = 400;
const API = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE}/purchases`;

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

/** States in which the time up to expiryTime is paid for (a cancelled one still runs out its month). */
const PAID_STATES = new Set(["SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD", "SUBSCRIPTION_STATE_CANCELED"]);

type Line = { productId?: string; expiryTime?: string; latestSuccessfulOrderId?: string; autoRenewingPlan?: { autoRenewEnabled?: boolean } };

/** What Google says now: paid up to when, the latest order, and whether it renews. */
async function status(access: string, token: string) {
  const r = await fetch(`${API}/subscriptionsv2/tokens/${encodeURIComponent(token)}`, { headers: { Authorization: `Bearer ${access}` } });
  if (r.status === 404 || r.status === 410) return { paid: false, order: null, until: null, auto: false };
  if (!r.ok) throw new Error(`google_${r.status}`);
  const g = await r.json();
  const line: Line | undefined = (g.lineItems ?? []).find((l: Line) => l.productId === PRODUCT);
  const until = Date.parse(line?.expiryTime ?? "");
  const paid = PAID_STATES.has(g.subscriptionState ?? "") && Number.isFinite(until) && until > Date.now();
  const order = String(line?.latestSuccessfulOrderId ?? g.latestOrderId ?? "");
  return {
    paid,
    order: /^[A-Za-z0-9.\-_]{4,80}$/.test(order) ? order : null,
    until: Number.isFinite(until) ? new Date(until).toISOString() : null,
    auto: paid && g.subscriptionState === "SUBSCRIPTION_STATE_ACTIVE" && line?.autoRenewingPlan?.autoRenewEnabled !== false,
  };
}

Deno.serve(async (req) => {
  const secret = Deno.env.get("REFUNDS_CRON_SECRET") ?? "";
  if (!secret || req.headers.get("x-cron-secret") !== secret) return reply({ ok: false, error: "forbidden" }, 403);
  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { persistSession: false },
  });
  try {
    const access = await googleAccessToken();

    // 1. Stop the renewals of cards whose payer is gone from the team.
    const { data: cancels, error: e1 } = await admin.rpc("team_card_cancels_due");
    if (e1) throw new Error(`db_${e1.code}`);
    let cancelled = 0;
    for (const { sub_token } of cancels ?? []) {
      const r = await fetch(`${API}/subscriptions/${PRODUCT}/tokens/${encodeURIComponent(sub_token)}:cancel`, {
        method: "POST",
        headers: { Authorization: `Bearer ${access}` },
      });
      // 410/404: already over, nothing left to stop.
      const ok = r.ok || r.status === 404 || r.status === 410;
      if (ok) cancelled++;
      await admin.rpc("team_card_cancel_result", { p_sub: sub_token, p_ok: ok, p_error: ok ? null : `google_${r.status} ${(await r.text()).slice(0, 200)}` });
    }

    // 2. Renewals, cancellations and expiries.
    const { data: due, error: e2 } = await admin.rpc("team_card_due");
    if (e2) throw new Error(`db_${e2.code}`);
    const results: Record<string, number> = {};
    for (const { sub_token } of due ?? []) {
      const s = await status(access, sub_token);
      const { data, error } = await admin.rpc("team_card_sync", {
        p_sub: sub_token, p_paid: s.paid, p_order: s.order, p_paid_until: s.until, p_auto: s.auto, p_price: PRICE_TWD,
      });
      const key = error ? `db_${error.code}` : String(data);
      results[key] = (results[key] ?? 0) + 1;
    }
    return reply({ ok: true, cancelled, checked: due?.length ?? 0, results });
  } catch (e) {
    return reply({ ok: false, error: String((e as Error).message ?? e) }, 500);
  }
});
