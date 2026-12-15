// node --experimental-strip-types docs/supabase/functions/verify-purchase/rules.test.ts
import assert from "node:assert/strict";
import { generateKeyPairSync, verify } from "node:crypto";
import { CATALOG, SUBSCRIPTIONS, TOP_UPS, discountAllowed, googleSaysPaid, parseProduct, priceOf, serviceAccountJwt, sha256Hex, subscriptionPaid } from "./rules.ts";

assert.deepEqual(parseProduct("diamonds_330_off75"), { base: "diamonds_330", percent: 75 });
assert.deepEqual(parseProduct("island_membership"), { base: "island_membership", percent: 100 });
assert.equal(parseProduct("island_membership_off75"), null); // the subscription's discount is its welcome offer
assert.ok(SUBSCRIPTIONS.has("island_membership") && !SUBSCRIPTIONS.has("gift_membership"));
assert.equal(parseProduct("diamonds_330_off50"), null);
assert.equal(parseProduct("nope"), null);
assert.equal(parseProduct("../../x"), null);
assert.equal(priceOf("diamonds_330", 75), 113);
assert.equal(priceOf("island_membership", 100), CATALOG.island_membership);

// Subscriptions (purchases.subscriptionsv2.get).
const now = Date.parse("2026-12-14T00:00:00Z");
const sub = (state: string, expiry: string, order: string, offerId?: string, productId = "island_membership") => ({
  subscriptionState: state,
  lineItems: [{ productId, expiryTime: expiry, latestSuccessfulOrderId: order, offerDetails: { basePlanId: "monthly", offerId } }],
});
assert.deepEqual(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234-5678-9012-34567", "welcome"), "island_membership", now),
  { orderId: "GPA.1234-5678-9012-34567", expiresAt: Date.parse("2027-01-14T00:00:00Z"), priceTwd: 188 });
// A renewal: a new order on the same token, at the full price.
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-02-14T00:00:00Z", "GPA.1234-5678-9012-34567..0", "welcome"), "island_membership", now)?.priceTwd, 250);
// Cancelled but still paid up: fine until it ends.
assert.ok(subscriptionPaid(sub("SUBSCRIPTION_STATE_CANCELED", "2026-12-20T00:00:00Z", "GPA.1"+"234"), "island_membership", now));
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_CANCELED", "2026-12-01T00:00:00Z", "GPA.1234"), "island_membership", now), null);
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ON_HOLD", "2027-01-14T00:00:00Z", "GPA.1234"), "island_membership", now), null);
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234"), "gift_membership", now), null);
assert.equal(subscriptionPaid(null, "island_membership", now), null);
assert.ok(TOP_UPS.has("coins_360") && !TOP_UPS.has("bundle_pouch"));

// 75 折 only the first time; 8 折 the second time, or any time for a top-up (member discount).
assert.ok(discountAllowed("bundle_pouch", 75, 0));
assert.ok(!discountAllowed("bundle_pouch", 75, 1));
assert.ok(discountAllowed("bundle_pouch", 80, 1));
assert.ok(!discountAllowed("bundle_pouch", 80, 2));
assert.ok(discountAllowed("diamonds_330", 80, 9));
assert.ok(discountAllowed("pass_premium", 100, 9));

assert.ok(googleSaysPaid({ purchaseState: 0 }));
assert.ok(!googleSaysPaid({ purchaseState: 1 }));
assert.ok(!googleSaysPaid({ purchaseState: 2 }));
assert.ok(!googleSaysPaid(null));

assert.equal((await sha256Hex("abc")).length, 64);
assert.equal(await sha256Hex("abc"), "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");

// The service-account JWT is signed with RS256 and verifies with the matching public key.
const { privateKey, publicKey } = generateKeyPairSync("rsa", { modulusLength: 2048 });
const pem = privateKey.export({ type: "pkcs8", format: "pem" }).toString();
const jwt = await serviceAccountJwt({ client_email: "bot@example.iam.gserviceaccount.com", private_key: pem }, 1_800_000_000);
const [h, c, s] = jwt.split(".");
const claims = JSON.parse(Buffer.from(c, "base64url").toString());
assert.equal(claims.iss, "bot@example.iam.gserviceaccount.com");
assert.equal(claims.scope, "https://www.googleapis.com/auth/androidpublisher");
assert.equal(claims.exp - claims.iat, 3600);
assert.ok(verify("RSA-SHA256", Buffer.from(`${h}.${c}`), publicKey, Buffer.from(s, "base64url")));

console.log("verify-purchase rules: all good");

// The "intro" offer: 75% the first month, then the full price (Play allows one discounted phase).
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234-5678-9012-34567", "intro"), "island_membership", now)?.priceTwd, 188);
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234-5678-9012-34567..0", "intro"), "island_membership", now)?.priceTwd, 250);
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234-5678-9012-34567..1", "intro"), "island_membership", now)?.priceTwd, 250);
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234-5678-9012-34567", "intro", "archipelago_card"), "archipelago_card", now)?.priceTwd, 300);
assert.equal(subscriptionPaid(sub("SUBSCRIPTION_STATE_ACTIVE", "2027-01-14T00:00:00Z", "GPA.1234-5678-9012-34567..0", "intro", "archipelago_card"), "archipelago_card", now)?.priceTwd, 400);
