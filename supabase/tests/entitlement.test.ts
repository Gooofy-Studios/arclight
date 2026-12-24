import assert from "node:assert/strict";
import { test } from "node:test";
import { paidAccess, type Subscriber } from "../functions/_shared/entitlement.ts";

const now = new Date("2027-01-01T00:00:00Z");
const day = 24 * 60 * 60 * 1000;

function subscriber(expires: string | null, store = "app_store", grace: string | null = null): Subscriber {
  return {
    original_app_user_id: "customer",
    entitlements: { arclight_pro: { product_identifier: "pro", expires_date: expires, grace_period_expires_date: grace } },
    subscriptions: expires ? { pro: { store } } : {},
    non_subscriptions: expires ? {} : { pro: [{ store }] },
  };
}

test("a subscription lasts until it expires", () => {
  assert.deepEqual(paidAccess(subscriber("2027-01-05T00:00:00Z"), now, false)?.paidUntil, new Date("2027-01-05T00:00:00Z"));
});

test("long plans and lifetime are checked again after 30 days", () => {
  const lease = new Date(now.getTime() + 30 * day);
  assert.deepEqual(paidAccess(subscriber("2028-01-01T00:00:00Z"), now, false)?.paidUntil, lease);
  assert.deepEqual(paidAccess(subscriber(null), now, false)?.paidUntil, lease);
});

test("an expired plan has no access, unless it's in a grace period", () => {
  assert.equal(paidAccess(subscriber("2026-12-31T00:00:00Z"), now, false), null);
  assert.deepEqual(paidAccess(subscriber("2026-12-31T00:00:00Z", "app_store", "2027-01-03T00:00:00Z"), now, false)?.paidUntil, new Date("2027-01-03T00:00:00Z"));
});

test("no purchase means no access", () => {
  assert.equal(paidAccess({ ...subscriber(null), entitlements: {} }, now, false), null);
});

test("Test Store purchases only count where they're allowed", () => {
  assert.equal(paidAccess(subscriber(null, "test_store"), now, false), null);
  assert.ok(paidAccess(subscriber(null, "test_store"), now, true));
});
