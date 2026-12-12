// username-sign-in: signs in with a username and password.
//
// Supabase Auth only signs in by email, so this function looks up the email for the username
// with the service role and signs in on the caller's behalf, returning the session tokens.
// Emails never leave the server, and a wrong username and a wrong password get the same answer,
// so the function can't be used to find out which usernames or emails exist.
//
// Deploy with JWT verification OFF (the caller isn't signed in yet):
//   dashboard: turn off "Enforce JWT verification" for this function
//   CLI:       supabase functions deploy username-sign-in --no-verify-jwt

import { createClient } from "npm:@supabase/supabase-js@2";

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", "Access-Control-Allow-Origin": "*" },
  });

const invalid = () => json({ error: "invalid_credentials", message: "Wrong username or password." }, 400);

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, {
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
      },
    });
  }
  if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);

  let username = "";
  let password = "";
  try {
    const body = await req.json();
    username = String(body.username ?? "").trim();
    password = String(body.password ?? "");
  } catch {
    return json({ error: "bad_request", message: "Send a username and password." }, 400);
  }
  if (!/^[A-Za-z0-9_.]{3,20}$/.test(username) || password.length === 0) return invalid();

  const url = Deno.env.get("SUPABASE_URL")!;
  const admin = createClient(url, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  // ilike with the name escaped, so the match ignores letter case like the unique index does.
  const pattern = username.replace(/[\\%_]/g, (c) => `\\${c}`);
  const { data: profile } = await admin.from("profiles").select("id").ilike("username", pattern).maybeSingle();
  if (!profile) return invalid();

  const { data: user } = await admin.auth.admin.getUserById(profile.id);
  const email = user?.user?.email;
  if (!email) return invalid();

  const anon = createClient(url, Deno.env.get("SUPABASE_ANON_KEY")!, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data, error } = await anon.auth.signInWithPassword({ email, password });
  if (error || !data.session) {
    if (error?.code === "email_not_confirmed") {
      return json({ error: "email_not_confirmed", message: "Confirm your email first." }, 400);
    }
    if (error?.status === 429) return json({ error: "rate_limited", message: "Too many tries." }, 429);
    return invalid();
  }

  return json({
    access_token: data.session.access_token,
    refresh_token: data.session.refresh_token,
  });
});
