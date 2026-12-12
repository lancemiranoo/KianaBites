// meal-photo: estimates the foods, portions and macros in a meal photo with Gemini Flash.
//
// The app uploads the photo to the private `meal-photos` bucket at <user id>/<file>.jpg and
// calls this function with {"path": "<user id>/<file>.jpg"}. The function:
//   1. checks the caller's Supabase sign-in,
//   2. enforces 20 AI requests per user per day in public.ai_usage,
//   3. downloads the photo and sends it to Gemini with a JSON schema,
//   4. returns {"items": [...], "note": "...", "remaining": n}.
//
// Secrets (set with `supabase secrets set`): GEMINI_API_KEY, and optionally GEMINI_MODEL.
// SUPABASE_URL, SUPABASE_ANON_KEY and SUPABASE_SERVICE_ROLE_KEY are provided by Supabase.

import { createClient } from "npm:@supabase/supabase-js@2";
import { encodeBase64 } from "jsr:@std/encoding@1/base64";

const DAILY_LIMIT = 20;
const MODEL = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.8-flash";
const GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/interactions";

const SCHEMA = {
  type: "object",
  properties: {
    items: {
      type: "array",
      description: "Each separate food or drink visible in the photo.",
      items: {
        type: "object",
        properties: {
          name: { type: "string", description: "Short, plain food name, e.g. 'Fried chicken thigh'." },
          portion: { type: "string", description: "The portion in everyday words, e.g. '2 pieces' or '1 cup'." },
          grams: { type: "number", description: "Estimated weight of the portion in grams." },
          calories: { type: "number", description: "Estimated kcal for the whole portion." },
          protein_g: { type: "number" },
          carbs_g: { type: "number" },
          fat_g: { type: "number" },
          fiber_g: { type: "number" },
          sugar_g: { type: "number", description: "Total sugars, natural and added." },
          sodium_mg: { type: "number" },
          potassium_mg: { type: "number" },
          calcium_mg: { type: "number" },
          iron_mg: { type: "number" },
          vitamin_c_mg: { type: "number" },
        },
        required: [
          "name", "portion", "grams", "calories", "protein_g", "carbs_g", "fat_g",
          "fiber_g", "sugar_g", "sodium_mg", "potassium_mg", "calcium_mg", "iron_mg", "vitamin_c_mg",
        ],
      },
    },
    note: {
      type: "string",
      description: "One short, friendly sentence about the meal or what was hard to judge. Empty if nothing to add.",
    },
  },
  required: ["items", "note"],
};

const PROMPT = `You are a nutrition assistant estimating a meal from a photo for a personal calorie log.
The user is in the Philippines, so expect Filipino and other Asian dishes as well as Western food.
Name dishes the way a local would (for example siomai, lumpia, adobo, sinigang, pancit, longganisa,
tapsilog, dumplings, ramen), and count pieces when food comes in pieces (for example "6 pieces siomai").
Include sauces, dips and rice served alongside, such as soy-calamansi sauce, chili garlic oil or a cup of rice.
List every distinct food or drink you can see, with your best estimate of the portion in grams,
calories, protein, carbs and fat for that whole portion, plus fiber, sugar, sodium, potassium,
calcium, iron and vitamin C (for example, a medium banana has about 420 mg potassium; soy sauce and
processed meats add a lot of sodium). Use typical recipes and cooking methods
(for example, account for oil in fried food). If something is hidden or unclear, make a sensible
estimate and mention it in the note. If the photo shows no food, return an empty items list and
say so in the note.`;

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", "Access-Control-Allow-Origin": "*" },
  });

const fail = (status: number, error: string, message: string) => json({ error, message }, status);

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, {
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
      },
    });
  }
  if (req.method !== "POST") return fail(405, "method_not_allowed", "Use POST.");

  const apiKey = Deno.env.get("GEMINI_API_KEY");
  if (!apiKey) return fail(500, "not_configured", "GEMINI_API_KEY is not set for this function.");

  // 1. Who is calling? The user's own token, so storage rules apply to the download too.
  const authHeader = req.headers.get("Authorization") ?? "";
  const userClient = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
    global: { headers: { Authorization: authHeader } },
  });
  const { data: userData, error: userError } = await userClient.auth.getUser();
  if (userError || !userData.user) return fail(401, "not_authenticated", "Sign in again.");
  const userId = userData.user.id;

  let path: string;
  try {
    path = String((await req.json()).path ?? "");
  } catch {
    return fail(400, "bad_request", "Send {\"path\": \"<user id>/<file>.jpg\"}.");
  }
  if (!path.startsWith(`${userId}/`) || path.includes("..")) {
    return fail(403, "forbidden_path", "That photo isn't in your folder.");
  }

  // 2. Daily limit, counted with the service role because users can only read ai_usage.
  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const today = new Date().toISOString().slice(0, 10);
  const { data: usage, error: usageError } = await admin
    .from("ai_usage").select("count").eq("user_id", userId).eq("date", today).maybeSingle();
  if (usageError) return fail(500, "usage_lookup_failed", "Couldn't check today's AI requests.");
  const used = usage?.count ?? 0;
  if (used >= DAILY_LIMIT) {
    return fail(429, "daily_limit", `You've used all ${DAILY_LIMIT} AI requests for today. They reset at midnight UTC.`);
  }

  // 3. The photo.
  const { data: photo, error: downloadError } = await userClient.storage.from("meal-photos").download(path);
  if (downloadError || !photo) return fail(404, "photo_not_found", "Couldn't find the uploaded photo.");
  const image = encodeBase64(new Uint8Array(await photo.arrayBuffer()));

  // 4. Ask Gemini.
  const gemini = await fetch(GEMINI_URL, {
    method: "POST",
    headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey },
    body: JSON.stringify({
      model: MODEL,
      input: [
        { type: "text", text: PROMPT },
        { type: "image", data: image, mime_type: photo.type || "image/jpeg" },
      ],
      response_format: { type: "text", mime_type: "application/json", schema: SCHEMA },
    }),
  });
  if (gemini.status === 429) return fail(503, "ai_busy", "The AI is busy right now. Try again in a minute.");
  if (!gemini.ok) {
    console.error("Gemini error", gemini.status, await gemini.text());
    return fail(502, "ai_failed", "The AI couldn't read this photo. Try again.");
  }

  const text = outputText(await gemini.json());
  let result: { items: unknown[]; note?: string };
  try {
    result = JSON.parse(text ?? "");
    if (!Array.isArray(result.items)) throw new Error("no items");
  } catch {
    console.error("Unexpected Gemini output", text);
    return fail(502, "ai_bad_output", "The AI gave an answer I couldn't read. Try again.");
  }

  // Count the request only once it produced something usable.
  const { error: countError } = await admin
    .from("ai_usage").upsert({ user_id: userId, date: today, count: used + 1 }, { onConflict: "user_id,date" });
  if (countError) console.error("Couldn't record AI usage", countError);

  return json({ items: result.items, note: result.note ?? "", remaining: DAILY_LIMIT - used - 1 });
});

/** Finds the model's text in an Interactions API response (steps schema, with older shapes as fallbacks). */
// deno-lint-ignore no-explicit-any
function outputText(body: any): string | undefined {
  if (typeof body?.output_text === "string") return body.output_text;
  for (const step of body?.steps ?? []) {
    if (step?.type !== "model_output") continue;
    for (const part of step.content ?? []) if (part?.type === "text" && typeof part.text === "string") return part.text;
  }
  const outputs = body?.outputs ?? [];
  for (let i = outputs.length - 1; i >= 0; i--) if (typeof outputs[i]?.text === "string") return outputs[i].text;
  return undefined;
}
