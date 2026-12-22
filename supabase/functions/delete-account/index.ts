import { createClient } from "npm:@supabase/supabase-js@2";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
};

const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
  auth: { persistSession: false, autoRefreshToken: false },
});

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });
  if (request.method !== "POST") return reply(405, "method_not_allowed");

  const userId = await signedInUser(request);
  if (!userId) return reply(401, "not_signed_in");

  const { error } = await admin.auth.admin.deleteUser(userId);
  if (error) return reply(500, "delete_failed");
  return reply(200, "deleted");
});

async function signedInUser(request: Request): Promise<string | null> {
  const token = request.headers.get("authorization")?.replace(/^Bearer /i, "");
  if (!token) return null;
  const { data } = await admin.auth.getUser(token);
  return data.user?.id ?? null;
}

function reply(status: number, result: string) {
  return Response.json({ result }, { status, headers: CORS });
}
