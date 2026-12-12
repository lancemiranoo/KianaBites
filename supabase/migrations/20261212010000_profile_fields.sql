-- Profile details set during onboarding and editable on the Profile tab.
-- Run this after 20261212000000_init.sql.

alter table public.profiles
  add column if not exists username text
    check (username ~ '^[A-Za-z0-9_.]{3,20}$'),
  add column if not exists weight_kg numeric(5, 1)
    check (weight_kg between 20 and 400);

-- Usernames are unique regardless of letter case.
create unique index if not exists profiles_username_lower_idx
  on public.profiles (lower(username));

-- Age is never stored: the app works it out from birth_date.
alter table public.profiles
  add constraint profiles_birth_date_sane
    check (birth_date is null or birth_date between date '1900-01-01' and current_date);
