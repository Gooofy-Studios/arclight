const ENTITLEMENT = "arclight_pro";
const LEASE_MS = 30 * 24 * 60 * 60 * 1000;

type Purchase = { store: string };

export type Subscriber = {
  original_app_user_id: string;
  entitlements: Record<string, { product_identifier: string; expires_date: string | null; grace_period_expires_date?: string | null }>;
  subscriptions: Record<string, Purchase>;
  non_subscriptions: Record<string, Purchase[]>;
};

export type PaidAccess = { customerId: string; paidUntil: Date };

/** Access is granted for at most 30 days at a time, so a refund ends it without a webhook. */
export function paidAccess(subscriber: Subscriber, now: Date, allowTestStore: boolean): PaidAccess | null {
  const entitlement = subscriber.entitlements[ENTITLEMENT];
  if (!entitlement) return null;

  const store = storeOf(subscriber, entitlement.product_identifier);
  if (!store || (store === "test_store" && !allowTestStore)) return null;

  const expiry = Math.max(time(entitlement.expires_date), time(entitlement.grace_period_expires_date ?? entitlement.expires_date));
  if (expiry <= now.getTime()) return null;
  return {
    customerId: subscriber.original_app_user_id,
    paidUntil: new Date(Math.min(expiry, now.getTime() + LEASE_MS)),
  };
}

function storeOf(subscriber: Subscriber, product: string): string | undefined {
  return subscriber.subscriptions[product]?.store ?? subscriber.non_subscriptions[product]?.at(-1)?.store;
}

function time(date: string | null): number {
  return date === null ? Infinity : Date.parse(date);
}
