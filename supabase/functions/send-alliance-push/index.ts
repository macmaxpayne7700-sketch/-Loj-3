import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(status: number, payload: Record<string, unknown>) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function base64Url(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

function pemToBytes(pem: string): Uint8Array {
  const encoded = pem.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const binary = atob(encoded);
  return Uint8Array.from(binary, (char) => char.charCodeAt(0));
}

async function getFirebaseAccessToken(serviceAccount: Record<string, string>): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = base64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64Url(JSON.stringify({
    iss: serviceAccount.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const unsigned = `${header}.${claims}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToBytes(serviceAccount.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = new Uint8Array(await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(unsigned),
  ));
  const assertion = `${unsigned}.${base64Url(signature)}`;
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
    signal: AbortSignal.timeout(10_000),
  });
  const result = await response.json();
  if (!response.ok || typeof result.access_token !== "string") {
    throw new Error("Unable to obtain Firebase access token");
  }
  return result.access_token;
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "POST") return jsonResponse(405, { error: "Method not allowed" });

  try {
    const authorization = request.headers.get("Authorization");
    if (!authorization?.startsWith("Bearer ")) {
      return jsonResponse(401, { error: "Authentication required" });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const publishableKeys = JSON.parse(Deno.env.get("SUPABASE_PUBLISHABLE_KEYS") ?? "{}");
    const publishableKey = Deno.env.get("SUPABASE_ANON_KEY") ?? publishableKeys.default;
    const secretKeys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? secretKeys.default;
    const serviceAccountText = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
    if (!supabaseUrl || !publishableKey || !serviceRoleKey || !serviceAccountText) {
      return jsonResponse(503, { error: "Push service is not configured" });
    }

    const userClient = createClient(supabaseUrl, publishableKey, {
      global: { headers: { Authorization: authorization } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: userData, error: userError } = await userClient.auth.getUser(authorization.slice(7));
    if (userError || !userData.user) return jsonResponse(401, { error: "Invalid session" });
    const userId = userData.user.id;

    const input = await request.json().catch(() => ({}));
    const messageId = typeof input.message_id === "string" ? input.message_id : "";
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(messageId)) {
      return jsonResponse(400, { error: "Invalid message_id" });
    }

    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const { data: source, error: sourceError } = await admin
      .from("alliance_messages")
      .select("id,alliance_id,author_user_id")
      .eq("id", messageId)
      .eq("author_user_id", userId)
      .maybeSingle();
    if (sourceError || !source) return jsonResponse(404, { error: "Announcement not found" });

    const { data: membership, error: membershipError } = await admin
      .from("alliance_members")
      .select("game_rank")
      .eq("alliance_id", source.alliance_id)
      .eq("user_id", userId)
      .maybeSingle();
    if (membershipError || !["R4", "R5"].includes(membership?.game_rank ?? "")) {
      return jsonResponse(403, { error: "Only alliance officers may send announcements" });
    }

    const { data: notifications, error: notificationError } = await admin
      .from("alliance_member_notifications")
      .select("recipient_user_id")
      .eq("source_message_id", messageId)
      .eq("author_user_id", userId);
    if (notificationError) throw notificationError;
    if (!notifications?.length) return jsonResponse(200, { sent: 0, skipped: true });

    const recipients = [...new Set(notifications.map((row) => row.recipient_user_id))];
    // Inbox rows may outlive an alliance departure. Never send a stale announcement
    // to a device whose owner is no longer an active member of the source alliance.
    const { data: activeMembers, error: memberError } = await admin
      .from("alliance_members")
      .select("user_id")
      .eq("alliance_id", source.alliance_id)
      .in("user_id", recipients);
    if (memberError) throw memberError;
    const activeRecipientIds = [...new Set((activeMembers ?? []).map((row) => row.user_id))];
    if (!activeRecipientIds.length) return jsonResponse(200, { sent: 0, skipped: true });

    const { data: registrations, error: tokenError } = await admin
      .from("alliance_push_tokens")
      .select("id,user_id,fcm_token")
      .in("user_id", activeRecipientIds);
    if (tokenError) throw tokenError;
    if (!registrations?.length) return jsonResponse(200, { sent: 0, registered_devices: 0 });

    const serviceAccount = JSON.parse(serviceAccountText);
    if (!serviceAccount.project_id || !serviceAccount.client_email || !serviceAccount.private_key) {
      return jsonResponse(503, { error: "Firebase service account is incomplete" });
    }
    const accessToken = await getFirebaseAccessToken(serviceAccount);
    const results: { ok: boolean; invalid: boolean }[] = [];
    // Keep FCM fan-out bounded even if stale or duplicated registrations accumulate.
    for (let offset = 0; offset < registrations.length; offset += 5) {
      const batch = registrations.slice(offset, offset + 5);
      results.push(...await Promise.all(batch.map(async (registration) => {
      if (!notifications.some((row) => row.recipient_user_id === registration.user_id)) {
        return { ok: false, invalid: false };
      }
      const response = await fetch(
        `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          signal: AbortSignal.timeout(12_000),
          body: JSON.stringify({
            message: {
              token: registration.fcm_token,
              data: {
                // Pushes contain no announcement text: membership can change between
                // the server check and FCM delivery. The RLS-protected inbox is authoritative.
                recipient_user_id: registration.user_id,
                message_id: messageId,
                screen: "alliance_notifications",
              },
              android: { priority: "HIGH" },
            },
          }),
        },
      );
      const payload = await response.json().catch(() => ({}));
      const errorCode = payload?.error?.details?.find?.((detail: { errorCode?: string }) => detail.errorCode)?.errorCode;
      // Remove a registration only when FCM explicitly identifies that token as unregistered.
      // A generic 404 can also indicate a project/resource routing problem and must not
      // silently unregister every device affected by a configuration error.
      const invalid = errorCode === "UNREGISTERED";
      if (invalid) {
        await admin.from("alliance_push_tokens").delete().eq("id", registration.id);
      }
      return { ok: response.ok, invalid };
      })));
    }

    return jsonResponse(200, {
      sent: results.filter((result) => result.ok).length,
      invalid_tokens_removed: results.filter((result) => result.invalid).length,
      failed: results.filter((result) => !result.ok && !result.invalid).length,
    });
  } catch (_error) {
    return jsonResponse(500, { error: "Push delivery failed" });
  }
});
