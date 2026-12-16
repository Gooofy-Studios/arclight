import { createClient } from "npm:@supabase/supabase-js@2";

const EMAIL = /^[0-9a-f]{32}@accounts\.arclight\.app$/;
const LOGIN_KEY = /^[0-9a-f]{64}$/;

const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
  auth: { persistSession: false, autoRefreshToken: false },
});

Deno.serve(async (request) => {
  if (request.method !== "POST") return reply(405, "method_not_allowed");

  const { email, password } = await request.json().catch(() => ({}));
  if (!EMAIL.test(email ?? "") || !LOGIN_KEY.test(password ?? "")) return reply(400, "invalid_request");

  const { error } = await admin.auth.admin.createUser({ email, password, email_confirm: true });
  if (error?.code === "email_exists") return reply(409, "account_exists");
  if (error) return reply(500, "create_failed");
  return reply(201, "created");
});

function reply(status: number, result: string) {
  return Response.json({ result }, { status });
}
