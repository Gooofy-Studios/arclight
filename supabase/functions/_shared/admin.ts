import { createClient } from "npm:@supabase/supabase-js@2";
import type { PaidAccess } from "./entitlement.ts";

export const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

export const admin = createClient(Deno.env.get("SUPABASE_URL")!, serviceKey, {
  auth: { persistSession: false, autoRefreshToken: false },
});

export async function signedInUser(request: Request): Promise<string | null> {
  const token = request.headers.get("authorization")?.replace(/^Bearer /i, "");
  if (!token) return null;
  const { data } = await admin.auth.getUser(token);
  return data.user?.id ?? null;
}

/** False when the purchase already belongs to another account. */
export async function saveAccess(accountId: string, access: PaidAccess): Promise<boolean> {
  const { data, error } = await admin.rpc("set_account_access", {
    account_id: accountId,
    customer_id: access.customerId,
    paid_until: access.paidUntil.toISOString(),
  });
  if (error) throw error;
  return data;
}
