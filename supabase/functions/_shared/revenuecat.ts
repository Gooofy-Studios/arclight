import { type PaidAccess, paidAccess } from "./entitlement.ts";

const secretKey = Deno.env.get("REVENUECAT_SECRET_KEY")!;
const allowTestStore = Deno.env.get("ALLOW_TEST_STORE") === "true";

export async function findPaidAccess(customer: string): Promise<PaidAccess | null> {
  const response = await fetch(`https://api.revenuecat.com/v1/subscribers/${encodeURIComponent(customer)}`, {
    headers: { Authorization: `Bearer ${secretKey}` },
  });
  if (!response.ok) throw new Error(`RevenueCat answered ${response.status}`);
  const { subscriber } = await response.json();
  return paidAccess(subscriber, new Date(), allowTestStore);
}
