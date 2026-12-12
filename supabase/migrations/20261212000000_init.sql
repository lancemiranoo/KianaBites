-- KianaBites initial schema (Phase 1).
-- Every user-owned table has row-level security so a user can only touch their own rows.
-- Ids are uuids generated on the device so rows can be written to Room offline and upserted later.

create extension if not exists "pgcrypto";

-- Keeps updated_at current for last-write-wins sync.
create or replace function public.set_updated_at()
returns trigger language plpgsql as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- ---------------------------------------------------------------- profiles
create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  display_name text,
  sex text check (sex in ('female', 'male')),
  birth_date date,
  height_cm numeric(5, 1) check (height_cm between 50 and 280),
  activity_level text check (activity_level in ('sedentary', 'light', 'moderate', 'active', 'very_active')),
  unit_system text not null default 'metric' check (unit_system in ('metric', 'imperial')),
  onboarded boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- Create an empty profile whenever someone signs up.
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id) values (new.id);
  return new;
end;
$$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ---------------------------------------------------------------- goals
create table public.goals (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  goal_type text not null check (goal_type in ('lose', 'maintain', 'gain')),
  target_weight_kg numeric(5, 1),
  calories integer not null check (calories > 0),
  protein_g integer not null check (protein_g >= 0),
  carbs_g integer not null check (carbs_g >= 0),
  fat_g integer not null check (fat_g >= 0),
  water_ml integer not null default 2000,
  effective_from date not null default current_date,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index goals_user_idx on public.goals (user_id, effective_from desc);

-- ---------------------------------------------------------------- weight_entries
create table public.weight_entries (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  date date not null,
  weight_kg numeric(5, 1) not null check (weight_kg > 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false,
  unique (user_id, date)
);

-- ---------------------------------------------------------------- foods
-- user_id is null for foods cached from USDA / Open Food Facts, which everyone can read.
create table public.foods (
  id uuid primary key default gen_random_uuid(),
  user_id uuid references auth.users (id) on delete cascade,
  name text not null,
  brand text,
  barcode text,
  source text not null check (source in ('usda', 'off', 'custom', 'ai')),
  source_id text,
  serving_size numeric(8, 2) not null default 100,
  serving_unit text not null default 'g',
  calories numeric(8, 2) not null,
  protein_g numeric(8, 2) not null default 0,
  carbs_g numeric(8, 2) not null default 0,
  fat_g numeric(8, 2) not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);
create index foods_barcode_idx on public.foods (barcode);
create index foods_user_idx on public.foods (user_id);

-- ---------------------------------------------------------------- saved meals
create table public.saved_meals (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  name text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);

create table public.saved_meal_items (
  id uuid primary key default gen_random_uuid(),
  saved_meal_id uuid not null references public.saved_meals (id) on delete cascade,
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  food_id uuid not null references public.foods (id),
  servings numeric(6, 2) not null default 1,
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);

-- ---------------------------------------------------------------- meal_entries
-- Name and macros are copied at log time so editing a food never rewrites history.
create table public.meal_entries (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  date date not null,
  meal_type text not null check (meal_type in ('breakfast', 'lunch', 'dinner', 'snack')),
  food_id uuid references public.foods (id) on delete set null,
  food_name text not null,
  servings numeric(6, 2) not null default 1,
  calories numeric(8, 2) not null,
  protein_g numeric(8, 2) not null default 0,
  carbs_g numeric(8, 2) not null default 0,
  fat_g numeric(8, 2) not null default 0,
  photo_path text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);
create index meal_entries_user_date_idx on public.meal_entries (user_id, date);

-- ---------------------------------------------------------------- water_entries
create table public.water_entries (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  date date not null,
  amount_ml integer not null check (amount_ml > 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);
create index water_entries_user_date_idx on public.water_entries (user_id, date);

-- ---------------------------------------------------------------- workouts
create table public.workouts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  date date not null,
  name text not null,
  type text not null check (type in ('strength', 'cardio')),
  duration_min integer,
  distance_km numeric(6, 2),
  calories_burned integer,
  notes text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);
create index workouts_user_date_idx on public.workouts (user_id, date);

create table public.exercise_sets (
  id uuid primary key default gen_random_uuid(),
  workout_id uuid not null references public.workouts (id) on delete cascade,
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  exercise_name text not null,
  set_index integer not null,
  reps integer,
  weight_kg numeric(6, 2),
  updated_at timestamptz not null default now(),
  deleted boolean not null default false
);
create index exercise_sets_workout_idx on public.exercise_sets (workout_id);

-- ---------------------------------------------------------------- chat + AI usage
create table public.chat_messages (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  role text not null check (role in ('user', 'assistant')),
  content text not null,
  created_at timestamptz not null default now()
);
create index chat_messages_user_idx on public.chat_messages (user_id, created_at);

-- Written only by Edge Functions (service role); users may read their own counts.
create table public.ai_usage (
  user_id uuid not null references auth.users (id) on delete cascade,
  date date not null default current_date,
  count integer not null default 0,
  primary key (user_id, date)
);

-- ---------------------------------------------------------------- updated_at triggers
do $$
declare t text;
begin
  foreach t in array array[
    'profiles', 'goals', 'weight_entries', 'foods', 'saved_meals', 'saved_meal_items',
    'meal_entries', 'water_entries', 'workouts', 'exercise_sets'
  ] loop
    execute format(
      'create trigger set_updated_at before update on public.%I for each row execute function public.set_updated_at()', t);
  end loop;
end;
$$;

-- ---------------------------------------------------------------- row-level security
alter table public.profiles enable row level security;
alter table public.goals enable row level security;
alter table public.weight_entries enable row level security;
alter table public.foods enable row level security;
alter table public.saved_meals enable row level security;
alter table public.saved_meal_items enable row level security;
alter table public.meal_entries enable row level security;
alter table public.water_entries enable row level security;
alter table public.workouts enable row level security;
alter table public.exercise_sets enable row level security;
alter table public.chat_messages enable row level security;
alter table public.ai_usage enable row level security;

create policy "own profile" on public.profiles
  for all to authenticated
  using ((select auth.uid()) = id) with check ((select auth.uid()) = id);

-- Same "own rows" policy on every user_id table.
do $$
declare t text;
begin
  foreach t in array array[
    'goals', 'weight_entries', 'saved_meals', 'saved_meal_items',
    'meal_entries', 'water_entries', 'workouts', 'exercise_sets', 'chat_messages'
  ] loop
    execute format(
      'create policy "own rows" on public.%I for all to authenticated
         using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id)', t);
  end loop;
end;
$$;

-- Foods: read shared (user_id is null) and your own; write only your own custom foods.
create policy "read shared and own foods" on public.foods
  for select to authenticated
  using (user_id is null or (select auth.uid()) = user_id);
create policy "write own foods" on public.foods
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy "update own foods" on public.foods
  for update to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "delete own foods" on public.foods
  for delete to authenticated
  using ((select auth.uid()) = user_id);

create policy "read own ai usage" on public.ai_usage
  for select to authenticated
  using ((select auth.uid()) = user_id);

-- ---------------------------------------------------------------- storage: meal photos
-- Photos live at meal-photos/<user id>/<file>.
insert into storage.buckets (id, name, public)
values ('meal-photos', 'meal-photos', false)
on conflict (id) do nothing;

create policy "own meal photos read" on storage.objects
  for select to authenticated
  using (bucket_id = 'meal-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "own meal photos write" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'meal-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy "own meal photos delete" on storage.objects
  for delete to authenticated
  using (bucket_id = 'meal-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
