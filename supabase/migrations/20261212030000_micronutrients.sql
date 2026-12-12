-- Fiber, sugar, minerals and vitamins on each food log entry.
-- Run this after 20261212020000_username_sign_in.sql. All columns are optional: a food database or
-- the photo scan may not know them, and an unknown value stays null rather than zero.

alter table public.meal_entries
  add column if not exists fiber_g numeric(7, 2) check (fiber_g >= 0),
  add column if not exists sugar_g numeric(7, 2) check (sugar_g >= 0),
  add column if not exists sodium_mg numeric(9, 2) check (sodium_mg >= 0),
  add column if not exists potassium_mg numeric(9, 2) check (potassium_mg >= 0),
  add column if not exists calcium_mg numeric(9, 2) check (calcium_mg >= 0),
  add column if not exists iron_mg numeric(7, 2) check (iron_mg >= 0),
  add column if not exists vitamin_c_mg numeric(7, 2) check (vitamin_c_mg >= 0);
