# KianaBites v1 spec

_Phase 0 output. Draft as of 2026-12-12. Items marked **(default)** were chosen so work could start; change them here if you disagree._

Tagline: "Reach for the Moon, One Meal at a Time."

## 1. v1 features

In scope:

1. Email sign-in and sign-up (Supabase Auth). Google sign-in is a later add-on.
2. Onboarding: height, weight, age, sex, activity level and goal (lose, maintain, gain). Calculates calorie and macro targets with Mifflin-St Jeor.
3. Food search (USDA FoodData Central) with portion sizes, and barcode scan (CameraX + ML Kit, looked up in Open Food Facts).
4. Meal log by day, split into breakfast, lunch, dinner and snacks, with edit and delete.
5. Custom foods and saved meals.
6. Workout log: strength (exercise, sets, reps, weight) and cardio (time, distance).
7. Today dashboard: calories left, macro rings, water, steps (Health Connect).
8. Weekly trends: weight and calories (Vico charts).
9. AI meal photo logging, with a review screen before anything is saved.
10. AI coach chat that reads recent logs and goals.

Cut from v1: social features, meal plans, recipes import, wearables beyond Health Connect, paid tiers, languages other than English, iOS.

## 2. AI choices

- **Features: both meal photo logging and coach chat (default).** Photo logging is the headline feature; the coach is cheap to add once the Edge Function proxy exists.
- **Provider: Google Gemini Flash (Lance's choice, Dec 12 2026).** Called only from Supabase Edge Functions (`meal-photo`, `coach-chat`) through the Gemini Interactions API; the `GEMINI_API_KEY` is a Supabase secret and never ships in the app.
  - Model: `gemini-3.8-flash`, the newest stable Flash model in Google AI Studio as of Dec 2026, on the free tier. It can be changed without a redeploy by setting the `GEMINI_MODEL` secret.
  - Meal photo: one image plus a prompt, structured JSON output (items with portion, grams, kcal, protein, carbs, fat, plus a note).
  - Coach chat: the same Flash model.
  - Photos are taken in the app with CameraX, shrunk to 1024 px, and uploaded to the private `meal-photos` bucket before the function reads them.
- **Daily limit:** 20 AI requests per user per day, counted in the `ai_usage` table and enforced inside the Edge Function.

## 3. Offline

**Room first, sync later (default).** Every write goes to Room, then a WorkManager job pushes unsynced rows to Supabase. Rows carry a client-generated UUID and `updated_at`, so sync is a simple upsert with last-write-wins. Phase 1 wires Room in; the sync job lands in Phase 2.

## 4. Screens

| Screen | Contents |
| --- | --- |
| Sign in / Sign up | Email, password, switch between modes, error text |
| Onboarding (3 steps) | Body stats, activity level, goal; shows calculated targets |
| Today | Calories left ring, protein/carbs/fat rings, water counter, steps, quick-add buttons |
| Food | Date switcher, four meal sections, add via search / barcode / photo |
| Food search | Search box, results with calories per portion, portion picker |
| Photo review | Photo, detected items with editable portions and macros, Log button |
| Workouts | Date switcher, list of workouts, add strength or cardio |
| Coach | Chat with mascot avatar, streaming replies, daily-limit indicator |
| Profile | Stats, goals, units, trends charts, sign out, delete account |

Navigation: bottom bar with Today, Food, Workouts, Coach, Profile. Auth and onboarding sit outside the bottom bar.

## 5. Data model

All tables live in Postgres with row-level security (`user_id = auth.uid()`). The SQL is in `supabase/migrations/`.

| Table | Key columns |
| --- | --- |
| `profiles` | `id` (= auth user), display_name, sex, birth_date, height_cm, activity_level, unit_system |
| `goals` | user_id, goal_type, target_weight_kg, calories, protein_g, carbs_g, fat_g, water_ml, effective_from |
| `weight_entries` | user_id, date, weight_kg |
| `foods` | user_id (null for cached public foods), name, brand, barcode, source (usda/off/custom/ai), serving_size, serving_unit, calories, protein_g, carbs_g, fat_g per serving |
| `saved_meals` / `saved_meal_items` | a named group of foods with quantities |
| `meal_entries` | user_id, date, meal_type, food_id, food_name snapshot, servings, calories, protein_g, carbs_g, fat_g, photo_path |
| `water_entries` | user_id, date, amount_ml |
| `workouts` | user_id, date, name, type (strength/cardio), duration_min, distance_km, calories_burned, notes |
| `exercise_sets` | workout_id, user_id, exercise_name, set_index, reps, weight_kg |
| `chat_messages` | user_id, role (user/assistant), content, created_at |
| `ai_usage` | user_id, date, count |

Meal entries copy the food's name and macros at log time, so editing or deleting a food never rewrites history.

## 6. Mascot and colors

- **Mascot (decided 2026-12-12):** the app is personal only and won't be published, so it uses Lance's Kiana Kaslana chibi art (HoYoverse IP). The name, poses and lines live only in `Mascot.kt` (`MascotMood`) and `res/drawable-nodpi/mascot_*.png`, so an original character could replace them if the app is ever published. The launcher icon is Kiana eating fried chicken.

  | Pose | Where it shows |
  | --- | --- |
  | Thumbs up | Food and Today screens (daytime), after logging a meal |
  | Happy | Sign-in, Coach and Profile screens; calories within 10% of target; streaks |
  | Sad | Calories more than 25% over target |
  | Sleepy | Today screen from 10 PM to 5 AM; rest days and long inactivity |
  | Surprised | New personal record or a big swing in weight or calories |
  | Thinking | App start while the session loads; AI coach and meal-photo analysis loading |
  | Fired up | Workouts screen; right after a workout is logged |

  Rows that mention features from later phases (logging, streaks, records, AI) are wired in when those features are built.
- **Colors:** night-sky navy primary (`#1B2A4A`), moon gold accent (`#F2C14E`), soft lavender secondary (`#9C8CD9`), with Material 3 dynamic color off so the brand holds. Dark theme is the default look.
