// Pure rules for verify-purchase (no network), so they can be tested on their own:
//   node --experimental-strip-types docs/supabase/functions/verify-purchase/rules.test.ts
import catalog from "./catalog.json" with { type: "json" };

/** Base product id → full price in NT$ (written by the app's PlayProductsTest). */
export const CATALOG: Record<string, number> = catalog;

/** Diamond and coin top-ups: 島主月卡 members may buy them at 8 折. */
export const TOP_UPS = new Set(Object.keys(CATALOG).filter((id) => id.startsWith("diamonds_") || id.startsWith("coins_")));

/** Auto-renewing subscriptions (1.0.0: the 島主月卡; 1.0.1: the 群島月卡); everything else is a one-time product. */
export const SUBSCRIPTIONS = new Set(["island_membership", "archipelago_card"]);

/** The subscription offer with the first month at 75 percent (new subscribers only; Play checks). */
export const WELCOME_OFFER = "welcome";

/**
 * The new-subscriber offer set up in Play Console for both subscriptions (offer ID "intro"):
 * the first month at 75 percent, then the full price. (1.0.7 planned 80 percent for the second
 * month, but Play allows only one discounted phase per offer.)
 */
export const INTRO_OFFER = "intro";

/** Percent of the full price an order of a subscription paid: [renewal] null for its first order, 0 for the first renewal… */
export function subscriptionPercent(offerId: string | undefined, renewal: number | null): number {
  if (offerId === INTRO_OFFER || offerId === WELCOME_OFFER) return renewal === null ? 75 : 100;
  return 100;
}

/** "diamonds_330_off75" → { base: "diamonds_330", percent: 75 }; unknown products → null. */
export function parseProduct(productId: string): { base: string; percent: number } | null {
  if (typeof productId !== "string" || !/^[a-z0-9_]{1,60}$/.test(productId)) return null;
  const m = /^(.+)_off(75|80)$/.exec(productId);
  const base = m ? m[1] : productId;
  const percent = m ? Number(m[2]) : 100;
  if (!(base in CATALOG)) return null;
  // A subscription has no discounted copies: its welcome month is an offer inside it.
  if (SUBSCRIPTIONS.has(base) && percent !== 100) return null;
  return { base, percent };
}

/** The price that product is sold at in Play Console. */
export function priceOf(base: string, percent: number): number {
  return Math.max(1, Math.round((CATALOG[base] * percent) / 100));
}

/**
 * Whether this account may have bought [productId] at its discount, given how many purchases
 * it already has: 75 折 only for the first purchase; 8 折 for the second, or for any diamond or
 * coin top-up (the 島主月卡 discount, which the server can't check).
 */
export function discountAllowed(base: string, percent: number, earlierPurchases: number): boolean {
  if (percent === 100) return true;
  if (percent === 75) return earlierPurchases === 0;
  if (percent === 80) return earlierPurchases <= 1 || TOP_UPS.has(base);
  return false;
}

/** Google's answer for a one-time product (purchases.products.get): paid and not refunded. */
export function googleSaysPaid(g: { purchaseState?: number; productId?: string } | null): boolean {
  return !!g && g.purchaseState === 0;
}

/** What Google says about a subscription (purchases.subscriptionsv2.get), the parts we use. */
export type SubscriptionV2 = {
  subscriptionState?: string;
  latestOrderId?: string;
  lineItems?: {
    productId?: string;
    expiryTime?: string;
    latestSuccessfulOrderId?: string;
    offerDetails?: { basePlanId?: string; offerId?: string };
  }[];
  externalAccountIdentifiers?: { obfuscatedExternalAccountId?: string };
};

/** States in which the player has paid for the time up to expiryTime (a cancelled one still runs out its month). */
const PAID_STATES = new Set(["SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD", "SUBSCRIPTION_STATE_CANCELED"]);

/**
 * The paid month of [productId] in Google's answer, or null when nothing is paid for now:
 * its latest order (a renewal is a new order, "GPA.…..1"), when it ends (ms) and what it cost.
 */
export function subscriptionPaid(
  g: SubscriptionV2 | null,
  productId: string,
  nowMs: number,
): { orderId: string; expiresAt: number; priceTwd: number } | null {
  if (!g || !PAID_STATES.has(g.subscriptionState ?? "")) return null;
  const line = (g.lineItems ?? []).find((l) => l.productId === productId);
  if (!line) return null;
  const expiresAt = Date.parse(line.expiryTime ?? "");
  if (!Number.isFinite(expiresAt) || expiresAt <= nowMs) return null;
  const orderId = line.latestSuccessfulOrderId ?? g.latestOrderId ?? "";
  if (!/^[A-Za-z0-9.\-_]{4,80}$/.test(orderId)) return null;
  // Which order this is: GPA.x is the first, GPA.x..0 the first renewal, GPA.x..1 the second…
  // 1.0.7: with the "intro" offer the first month is 75%, the second 80%, then the full price.
  const m = orderId.match(/\.\.(\d+)$/);
  const renewal = m ? Number(m[1]) : null;
  const priceTwd = priceOf(productId, subscriptionPercent(line.offerDetails?.offerId, renewal));
  return { orderId, expiresAt, priceTwd };
}

export function base64Url(bytes: Uint8Array): string {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/** Lower-case hex SHA-256: the app sends sha256(user id) as the purchase's obfuscated account id. */
export async function sha256Hex(text: string): Promise<string> {
  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text)));
  return Array.from(digest, (b) => b.toString(16).padStart(2, "0")).join("");
}

/** A signed JWT asking Google for an access token for the Play Developer API (service account). */
export async function serviceAccountJwt(sa: { client_email: string; private_key: string }, nowSeconds: number): Promise<string> {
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
