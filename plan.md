# KianaBites Android app build plan

_As of 2026-12-12_

KianaBites is an Android app for tracking meals and workouts. Its AI logs meals from a photo and coaches you. The plan builds it in five phases, from spec to Play Store.

## Overview

### Stack

| Layer | Choice | Why |
| --- | --- | --- |
| Language and UI | Kotlin + Jetpack Compose | Native, current Android standard |
| App structure | MVVM, Hilt for dependency injection, Navigation Compose | Keeps screens, logic and data separate |
| Local storage | Room | Offline logging, synced to Supabase later |
| Backend | Supabase (Auth, Postgres, Storage, Edge Functions) via supabase-kt | One service for sign-in, data, photos and the AI proxy |
| Food data | USDA FoodData Central, Open Food Facts | Free nutrition lookups and barcodes |
| Camera and barcodes | CameraX + ML Kit barcode scanning | On-device, free |
| Activity data | Health Connect | Steps and workouts from other apps and watches |
| AI | A vision-capable model (Gemini Flash) called from an Edge Function | Meal photo estimates and coach chat; the key never ships in the app |

### Architecture

```mermaid
flowchart LR
  subgraph App["Android app (Kotlin)"]
    UI[Compose screens] --> VM[ViewModels] --> Repo[Repository] --> Room[(Room offline cache)]
  end
  subgraph Supabase
    Auth[Auth]
    DB[(Postgres + RLS)]
    Storage[Storage: meal photos]
    Fn[Edge Functions]
  end
  Repo -->|supabase-kt| Supabase
  Fn -->|API key lives here| AI[AI model: vision + chat]
```

The app talks only to Supabase. Edge Functions are the only part that calls the AI model.

### Assumptions

- You build mostly solo, so each phase ends with something that runs on your phone.
- v1 is Android only, English only, and free to use.

### Open decisions

- Whether v1 needs offline logging, or can start online-only.
- Whether the app is just for you or published, which decides the mascot (Phase 3).

## Phase 0: Spec and design

Phase 0 decides exactly what v1 does, so later phases don't change direction halfway.

- [x] List the v1 features and cut anything not needed for daily use (draft list below)
- [x] Pick the AI features for v1: meal photo logging, a coach chat, or both
- [x] Choose the AI provider and check its pricing per request (Gemini Flash, free tier)
- [ ] Sketch the main screens: onboarding, today's dashboard, food log, workout log, coach, profile
- [x] Define the data model: profiles, goals, foods, meal entries, workouts, exercise sets, chat messages
- [x] Decide the mascot direction and app colors

Draft v1 features: sign-in, profile and goals (calorie and macro targets from height, weight, age and activity), food search and barcode scan, meal log by day, workout log, daily dashboard with progress rings, weekly trends.

**Done when** you have a one-page spec and rough screen sketches you're happy with.

## Phase 1: Project setup and Supabase

Phase 1 gives you an app that installs on your phone, signs you in, and talks to your own Supabase project.

- [x] Install Android Studio and create a Kotlin + Compose project (min SDK 26)
- [x] Create a GitHub repo with a .gitignore that keeps keys out of version control
- [x] Add Hilt, Navigation Compose, Room, Kotlin serialization and supabase-kt
- [ ] Create the Supabase project and the tables from the Phase 0 data model
- [x] Turn on row-level security so each user can only read and write their own rows
- [x] Add email sign-in (Google sign-in optional) with Supabase Auth
- [x] Build the app shell: bottom navigation with empty Today, Food, Workouts, Coach and Profile screens
- [x] Set up GitHub Actions to build the app on every push

**Done when** you can sign up, sign in and move between empty screens on a real device.

## Phase 2: Core tracking features

Phase 2 makes the app useful every day without any AI.

- [x] Onboarding: collect height, weight, age, sex and activity level, then calculate calorie and macro targets (Mifflin-St Jeor formula)
- [x] Food search with portion sizes (Open Food Facts, no key needed; USDA can come later), plus quick add and recent foods
- [ ] Barcode scanning with CameraX and ML Kit, looked up in Open Food Facts
- [x] Meal log by day and meal (breakfast, lunch, dinner, snacks), with edit and delete
- [ ] Custom foods and saved meals for things you eat often
- [ ] Workout log: exercises, sets, reps and weight, plus cardio by time and distance
- [ ] Read steps and workouts from Health Connect
- [ ] Today dashboard: calories left, macro rings, water, steps
- [ ] Weekly trends: weight and calorie charts (Vico library)
- [x] Save to Room first and sync to Supabase in the background (meals done; workouts next)

**Done when** you have used it for a full week to log real meals and workouts.

## Phase 3: AI features and mascot

Phase 3 adds the AI and the mascot. Every AI call goes through a Supabase Edge Function so the API key stays on the server.

- [x] Edge Function that takes a meal photo from Supabase Storage and returns foods, portions and estimated calories and macros as JSON
- [x] Review screen so the user confirms or corrects the AI estimate before it is logged
- [ ] Coach chat Edge Function that reads the user's recent logs and goals and gives advice, with streaming replies
- [x] Daily request limit per user to keep AI costs predictable
- [ ] Mascot art: app icon, onboarding, empty states and coach avatar
- [ ] Mascot moments: greetings, streak celebrations and gentle reminders

**Mascot:** Kiana Kaslana belongs to HoYoverse (Honkai Impact 3rd). She is fine in an app only you use. A published app needs an original character, for example a moon-themed mascot that fits "Reach for the Moon, One Meal at a Time".

**Done when** a photo of a real meal produces a sensible estimate you can log in under 30 seconds.

## Phase 4: Polish, testing and release

Phase 4 makes the app solid enough for other people, and covers the Play Store if you publish.

- [ ] Unit tests for target calculations, sync and data parsing; UI tests for logging a meal
- [ ] Crash reporting and basic analytics
- [ ] Dark mode, accessibility labels and large-text checks
- [ ] Reminders with notifications (log lunch, drink water)
- [ ] Account deletion and data export, which the Play Store requires for apps with accounts
- [ ] Privacy policy and a health disclaimer that the AI estimates are not medical advice
- [ ] Google Play developer account, store listing, screenshots, and a closed test with friends before production

**Done when** testers use it for two weeks without crashes, or you are happy using it yourself if it stays personal.
