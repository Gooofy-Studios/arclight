import { admin, saveAccess, serviceKey } from "../_shared/admin.ts";
import type { PaidAccess } from "../_shared/entitlement.ts";
import { findPaidAccess } from "../_shared/revenuecat.ts";

const EMAIL = /^[0-9a-f]{32}@accounts\.gooofystudios\.com$/;
const LOGIN_KEY = /^[0-9a-f]{64}$/;
const CUSTOMER = /^(\$RCAnonymousID:[0-9a-f]{32}|[0-9a-f-]{36})$/;
const ACCOUNTS_PER_ADDRESS_PER_HOUR = 10;

Deno.serve(async (request) => {
  if (request.method !== "POST") return reply(405, "method_not_allowed");

  const { email, password, customer } = await request.json().catch(() => ({}));
  if (!EMAIL.test(email ?? "") || !LOGIN_KEY.test(password ?? "")) return reply(400, "invalid_request");
  if (!CUSTOMER.test(customer ?? "")) return reply(402, "payment_required");

  const allowed = await allowFrom(request);
  if (allowed === null) return reply(500, "create_failed");
  if (!allowed) return reply(429, "too_many_attempts");

  try {
    const access = await findPaidAccess(customer);
    if (!access) return reply(402, "payment_required");
    return await createAccount(email, password, access);
  } catch (error) {
    console.error(error);
    return reply(500, "create_failed");
  }
});

async function createAccount(email: string, password: string, access: PaidAccess) {
  const { data, error } = await admin.auth.admin.createUser({ email, password, email_confirm: true });
  if (error?.code === "email_exists") return reply(409, "account_exists");
  if (error) throw error;

  const saved = await saveAccess(data.user.id, access).catch(() => null);
  if (saved) return reply(201, "created");
  await admin.auth.admin.deleteUser(data.user.id);
  return saved === false ? reply(403, "purchase_in_use") : reply(500, "create_failed");
}

async function allowFrom(request: Request): Promise<boolean | null> {
  const address = request.headers.get("x-forwarded-for")?.split(",")[0].trim() ?? "unknown";
  const { data, error } = await admin.rpc("allow_account_creation", {
    address_hash: await hash(address),
    max_per_hour: ACCOUNTS_PER_ADDRESS_PER_HOUR,
  });
  return error ? null : data;
}

async function hash(address: string) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(serviceKey), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const signature = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(address));
  return Array.from(new Uint8Array(signature), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function reply(status: number, result: string) {
  return Response.json({ result }, { status });
}
