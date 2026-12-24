import { createClient } from "npm:@supabase/supabase-js@2";

const EMAIL = /^[0-9a-f]{32}@accounts\.gooofystudios\.com$/;
const LOGIN_KEY = /^[0-9a-f]{64}$/;
const ACCOUNTS_PER_ADDRESS_PER_HOUR = 5;

const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const admin = createClient(Deno.env.get("SUPABASE_URL")!, serviceKey, {
  auth: { persistSession: false, autoRefreshToken: false },
});

Deno.serve(async (request) => {
  if (request.method !== "POST") return reply(405, "method_not_allowed");

  const { email, password } = await request.json().catch(() => ({}));
  if (!EMAIL.test(email ?? "") || !LOGIN_KEY.test(password ?? "")) return reply(400, "invalid_request");

  const allowed = await allowFrom(request);
  if (allowed === null) return reply(500, "create_failed");
  if (!allowed) return reply(429, "too_many_attempts");

  const { error } = await admin.auth.admin.createUser({ email, password, email_confirm: true });
  if (error?.code === "email_exists") return reply(409, "account_exists");
  if (error) return reply(500, "create_failed");
  return reply(201, "created");
});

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
