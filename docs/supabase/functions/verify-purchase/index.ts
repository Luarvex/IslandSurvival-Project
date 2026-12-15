// Supabase Edge Function: verify-purchase (0.55.0)
//
// The app calls it right after Google Play says a purchase went through, signed in as the
// player. It asks Google whether the purchase is real (Play Developer API, with a service
// account), checks the price and discount rules, and records it in public.purchases. The app
// grants the product and lets Play sell it again (consume) only when this answers { ok: true };
// a purchase that is never consumed is refunded by Google after 3 days.
//
// 1.0.0: the 島主月卡 is an auto-renewing subscription. For it, Google's subscriptionsv2 answer
// gives the latest paid order and when it ends; each order (the first month, every renewal) is
// recorded once as "<token>#<order>", and the reply is { ok, orderId, expiresAt } so the app
// grants each paid month once.
//
// 1.0.1: the 群島月卡 (archipelago_card) is a subscription too; each order also records when its
// month ends (purchases.expires_at, from team_card_sub.sql), which activate_team_card uses.
//
// Secrets (Supabase → Edge Functions → Secrets; never in the repo):
//   GOOGLE_SERVICE_ACCOUNT_JSON  the service account's JSON key (with access to the app in Play Console)
//   PLAY_PACKAGE_NAME            optional, defaults to com.islandsurvival.app
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided by Supabase itself.
import { createClient } from "jsr:@supabase/supabase-js@2";
import { SUBSCRIPTIONS, discountAllowed, googleSaysPaid, parseProduct, priceOf, serviceAccountJwt, sha256Hex, subscriptionPaid, type SubscriptionV2 } from "./rules.ts";

const PACKAGE = Deno.env.get("PLAY_PACKAGE_NAME") ?? "com.islandsurvival.app";

function reply(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

let cachedToken: { value: string; until: number } | null = null;

async function googleAccessToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cachedToken && cachedToken.until > now + 60) return cachedToken.value;
  const sa = JSON.parse(Deno.env.get("GOOGLE_SERVICE_ACCOUNT_JSON") ?? "{}");
  const assertion = await serviceAccountJwt(sa, now);
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
  });
  const j = await r.json();
  if (!j.access_token) throw new Error("google_auth");
  cachedToken = { value: j.access_token, until: now + (j.expires_in ?? 3600) };
  return j.access_token;
}

/** A subscription: asks Google for its latest paid month and records that order once. */
async function verifySubscription(
  admin: ReturnType<typeof createClient>,
  userId: string,
  productId: string,
  token: string,
): Promise<Response> {
  let g: SubscriptionV2 | null = null;
  try {
    const r = await fetch(
      `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE}/purchases/subscriptionsv2/tokens/${encodeURIComponent(token)}`,
      { headers: { Authorization: `Bearer ${await googleAccessToken()}` } },
    );
    if (!r.ok) return reply({ ok: false, error: `google_${r.status}` });
    g = await r.json();
  } catch (_) {
    return reply({ ok: false, error: "google_unreachable" }, 502);
  }
  // Bought for this account (always set by the app for a subscription).
  const boundTo = g?.externalAccountIdentifiers?.obfuscatedExternalAccountId;
  if (!boundTo || boundTo !== (await sha256Hex(userId))) return reply({ ok: false, error: "other_account" });
  const paid = subscriptionPaid(g, productId, Date.now());
  if (!paid) return reply({ ok: false, error: "not_paid" });

  const key = `${token}#${paid.orderId}`;
  const { data: known } = await admin.from("purchases").select("user_id, status").eq("purchase_token", key).maybeSingle();
  if (known) {
    const ok = known.user_id === userId && known.status === "granted";
    return reply(ok ? { ok, orderId: paid.orderId, expiresAt: paid.expiresAt } : { ok: false });
  }
  const { error } = await admin.from("purchases").insert({
    user_id: userId,
    product_id: productId,
    price_twd: paid.priceTwd,
    store: "google_play",
    purchase_token: key,
    status: "granted",
    expires_at: new Date(paid.expiresAt).toISOString(),
  });
  if (error && error.code !== "23505") return reply({ ok: false, error: "db" }, 500);
  return reply({ ok: true, orderId: paid.orderId, expiresAt: paid.expiresAt });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return reply({ ok: false, error: "method" }, 405);
  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { persistSession: false },
  });

  // Who is asking: the player's own session.
  const jwt = (req.headers.get("Authorization") ?? "").replace(/^Bearer\s+/i, "");
  const { data: who, error: whoError } = await admin.auth.getUser(jwt);
  if (whoError || !who?.user) return reply({ ok: false, error: "not_signed_in" }, 401);
  const userId = who.user.id;

  const body = await req.json().catch(() => ({}));
  const productId = String(body.productId ?? "");
  const token = String(body.purchaseToken ?? "");
  const product = parseProduct(productId);
  if (!product || token.length < 10 || token.length > 1000) return reply({ ok: false, error: "bad_request" }, 400);
  if (SUBSCRIPTIONS.has(product.base)) return verifySubscription(admin, userId, productId, token);

  // Already recorded: fine for the same account and product (the app retries), never for anyone else.
  const { data: known } = await admin.from("purchases").select("user_id, product_id, status").eq("purchase_token", token).maybeSingle();
  if (known) return reply({ ok: known.user_id === userId && known.product_id === productId && known.status === "granted" });

  // The discount must be one this account can have.
  const { count } = await admin.from("purchases").select("id", { count: "exact", head: true }).eq("user_id", userId).eq("status", "granted");
  if (!discountAllowed(product.base, product.percent, count ?? 0)) return reply({ ok: false, error: "discount_not_allowed" });

  // Ask Google.
  let g: Record<string, unknown> | null = null;
  try {
    const r = await fetch(
      `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE}/purchases/products/${encodeURIComponent(productId)}/tokens/${encodeURIComponent(token)}`,
      { headers: { Authorization: `Bearer ${await googleAccessToken()}` } },
    );
    if (!r.ok) return reply({ ok: false, error: `google_${r.status}` });
    g = await r.json();
  } catch (_) {
    return reply({ ok: false, error: "google_unreachable" }, 502);
  }
  if (!googleSaysPaid(g as { purchaseState?: number })) return reply({ ok: false, error: "not_paid" });
  // Bought for this account (the app sets the obfuscated account id to sha256(user id)).
  const boundTo = (g as { obfuscatedExternalAccountId?: string }).obfuscatedExternalAccountId;
  if (boundTo && boundTo !== (await sha256Hex(userId))) return reply({ ok: false, error: "other_account" });

  const { error } = await admin.from("purchases").insert({
    user_id: userId,
    product_id: productId,
    price_twd: priceOf(product.base, product.percent),
    store: "google_play",
    purchase_token: token,
    status: "granted",
  });
  if (error && error.code !== "23505") return reply({ ok: false, error: "db" }, 500);
  return reply({ ok: true });
});
