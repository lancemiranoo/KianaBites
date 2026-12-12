-- Username sign-in. Run this after 20261212010000_profile_fields.sql.
--
-- 1. Sign-up sends the chosen username in the user's metadata; the sign-up trigger now copies it
--    into profiles.username, so onboarding no longer asks for it.
-- 2. username_available() lets the sign-up form check a name before creating the account.
-- Signing in with a username happens in the `username-sign-in` Edge Function, which looks up the
-- email with the service role, so emails are never readable by the app.

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = '' as $$
declare
  wanted text := nullif(trim(new.raw_user_meta_data ->> 'username'), '');
begin
  if wanted is not null
     and wanted ~ '^[A-Za-z0-9_.]{3,20}$'
     and not exists (select 1 from public.profiles p where lower(p.username) = lower(wanted)) then
    insert into public.profiles (id, username) values (new.id, wanted);
  else
    -- An invalid or taken name is left empty; onboarding then asks for one.
    insert into public.profiles (id) values (new.id);
  end if;
  return new;
end;
$$;

-- True when nobody has this username yet (letter case ignored).
create or replace function public.username_available(name text)
returns boolean language sql stable security definer set search_path = '' as $$
  select name ~ '^[A-Za-z0-9_.]{3,20}$'
     and not exists (select 1 from public.profiles p where lower(p.username) = lower(name));
$$;

revoke all on function public.username_available(text) from public;
grant execute on function public.username_available(text) to anon, authenticated;
