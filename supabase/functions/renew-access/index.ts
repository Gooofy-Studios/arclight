import { saveAccess, signedInUser } from "../_shared/admin.ts";
import { findPaidAccess } from "../_shared/revenuecat.ts";

Deno.serve(async (request) => {
  if (request.method !== "POST") return Response.json({ result: "method_not_allowed" }, { status: 405 });

  const userId = await signedInUser(request);
  if (!userId) return Response.json({ result: "not_signed_in" }, { status: 401 });

  try {
    const access = await findPaidAccess(userId);
    if (!access) return Response.json({ result: "payment_required" }, { status: 402 });
    if (!await saveAccess(userId, access)) return Response.json({ result: "purchase_in_use" }, { status: 403 });
    return Response.json({ paid_until: access.paidUntil.getTime() });
  } catch (error) {
    console.error(error);
    return Response.json({ result: "renew_failed" }, { status: 502 });
  }
});
