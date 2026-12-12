# KianaBites
Reach for the Moon, One Meal at a Time.

An Android app for tracking meals and workouts, with AI meal-photo logging and a coach. See [plan.md](plan.md) for the roadmap and [docs/spec.md](docs/spec.md) for the v1 spec.

## Stack

Kotlin, Jetpack Compose (Material 3), Hilt, Navigation Compose, Room, kotlinx.serialization, and Supabase (Auth, Postgres with row-level security, Storage, Edge Functions) through supabase-kt.

## Setup

1. Open the folder in Android Studio (JDK 21, Android SDK platform 37.2).
2. Create a Supabase project, then run [`supabase/migrations/20261212000000_init.sql`](supabase/migrations/20261212000000_init.sql) in its SQL editor, or `supabase db push` with the Supabase CLI.
3. Add your project's keys to `local.properties` (git ignores this file):

   ```properties
   SUPABASE_URL=https://<your-project>.supabase.co
   SUPABASE_ANON_KEY=<your publishable / anon key>
   ```

4. Run the app on a device: `./gradlew installDebug`.

Without keys the app still builds and launches; the sign-in screen says Supabase isn't configured.

Run every file in `supabase/migrations` in date order. Each schema change gets a new file.

## Username sign-in

Sign-up asks for an email (for the confirmation link), a username and a password. Sign-in takes the username and password. Supabase Auth only signs in by email, so the `username-sign-in` Edge Function ([`supabase/functions/username-sign-in/index.ts`](supabase/functions/username-sign-in/index.ts)) looks up the email on the server and returns a session. Emails never reach the app.

1. Run `supabase/migrations/20261212020000_username_sign_in.sql`.
2. Deploy `username-sign-in` the same way as `meal-photo` below, with **Enforce JWT verification turned off** (the person isn't signed in yet). With the CLI, add `--no-verify-jwt`.

Until it's deployed, typing an email in the username box still signs in.

## Meal photo scan (Gemini)

The scan uploads the photo to the private `meal-photos` bucket and calls the `meal-photo` Edge Function ([`supabase/functions/meal-photo/index.ts`](supabase/functions/meal-photo/index.ts)), which asks Gemini Flash for the foods and macros. The Gemini key lives only in Supabase.

1. Get a free key at [Google AI Studio](https://aistudio.google.com/apikey): **Create API key**.
2. Deploy the function, with either option:
   - **Dashboard:** Edge Functions → **Deploy a new function** → **Via Editor**, name it `meal-photo`, paste `index.ts`, and deploy. Then Edge Functions → **Secrets** → add `GEMINI_API_KEY`.
   - **CLI** (Node is enough, no install):

     ```powershell
     npx supabase login
     npx supabase link --project-ref <your-project-ref>
     npx supabase secrets set GEMINI_API_KEY=<your key>
     npx supabase functions deploy meal-photo --use-api
     ```

   The project ref is the part before `.supabase.co` in your project URL.
3. Optional: set a `GEMINI_MODEL` secret to switch models without redeploying. The default is `gemini-3.8-flash`.

Each user gets 20 AI requests a day, counted in `ai_usage`.

## CI

GitHub Actions builds the debug APK and runs unit tests on every push. Add `SUPABASE_URL` and `SUPABASE_ANON_KEY` as repository secrets if you want CI builds that can sign in.

## Mascot

Mascot name, art and lines live only in `app/src/main/java/com/kianabites/app/ui/mascot/Mascot.kt`, so the character can be swapped without touching screens.
