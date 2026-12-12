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

## CI

GitHub Actions builds the debug APK and runs unit tests on every push. Add `SUPABASE_URL` and `SUPABASE_ANON_KEY` as repository secrets if you want CI builds that can sign in.

## Mascot

Mascot name, art and lines live only in `app/src/main/java/com/kianabites/app/ui/mascot/Mascot.kt`, so the character can be swapped without touching screens.
