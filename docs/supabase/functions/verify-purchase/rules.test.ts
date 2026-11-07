// node --experimental-strip-types docs/supabase/functions/verify-purchase/rules.test.ts
import assert from "node:assert/strict";
import { generateKeyPairSync, verify } from "node:crypto";
import { CATALOG, TOP_UPS, discountAllowed, googleSaysPaid, parseProduct, priceOf, serviceAccountJwt, sha256Hex } from "./rules.ts";

assert.deepEqual(parseProduct("diamonds_330_off75"), { base: "diamonds_330", percent: 75 });
assert.deepEqual(parseProduct("membership_monthly"), { base: "membership_monthly", percent: 100 });
assert.equal(parseProduct("diamonds_330_off50"), null);
assert.equal(parseProduct("nope"), null);
assert.equal(parseProduct("../../x"), null);
assert.equal(priceOf("diamonds_330", 75), 113);
assert.equal(priceOf("membership_monthly", 100), CATALOG.membership_monthly);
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
