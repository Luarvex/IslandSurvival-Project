-- =====================================================================================
-- 孤島求生 · 重新下發新手教學（競賽版 0.80.0）
-- Run after schema.sql (Supabase → SQL Editor). Safe to run again.
-- =====================================================================================
-- Each player has a tutorial "generation" (0 by default). The app remembers the last one it
-- showed; when the server's number is higher, the app plays the tutorial again (with its
-- practice focus) the next time it opens, signed in as that player.
--
-- Re-issue it from the SQL Editor (these functions are not callable from the app):
--   select public.reissue_tutorial('player_id');                       -- one player, by 玩家 ID
--   select public.reissue_tutorial_many(array['id_a', 'id_b', 'id_c']); -- several; returns how many
-- See who has a re-issued tutorial:
--   select p.username, t.generation, t.reissued_at from public.tutorial_reissues t
--     join public.profiles p on p.id = t.user_id order by t.reissued_at desc;

create table if not exists public.tutorial_reissues (
  user_id     uuid primary key references auth.users (id) on delete cascade,
  generation  int not null default 0,
  reissued_at timestamptz not null default now()
);
alter table public.tutorial_reissues enable row level security;
drop policy if exists "tutorial: mine" on public.tutorial_reissues;
create policy "tutorial: mine" on public.tutorial_reissues for select to authenticated
  using (auth.uid() = user_id);

-- The caller's generation (0 when never re-issued).
create or replace function public.my_tutorial_generation()
returns int language sql stable security definer set search_path = public as $$
  select coalesce((select generation from public.tutorial_reissues where user_id = auth.uid()), 0);
$$;
revoke all on function public.my_tutorial_generation() from public, anon;
grant execute on function public.my_tutorial_generation() to authenticated;

-- Admin tools, SQL Editor only. Returns the new generation, or null when the ID is unknown.
create or replace function public.reissue_tutorial(p_username text)
returns int language plpgsql security definer set search_path = public as $$
declare
  them uuid;
  gen int;
begin
  select id into them from public.profiles where username = lower(trim(p_username));
  if them is null then return null; end if;
  insert into public.tutorial_reissues (user_id, generation) values (them, 1)
  on conflict (user_id) do update set generation = public.tutorial_reissues.generation + 1, reissued_at = now()
  returning generation into gen;
  return gen;
end;
$$;

create or replace function public.reissue_tutorial_many(p_usernames text[])
returns int language plpgsql security definer set search_path = public as $$
declare
  n int := 0;
  u text;
begin
  foreach u in array coalesce(p_usernames, array[]::text[]) loop
    if public.reissue_tutorial(u) is not null then n := n + 1; end if;
  end loop;
  return n;
end;
$$;
revoke all on function public.reissue_tutorial(text) from public, anon, authenticated;
revoke all on function public.reissue_tutorial_many(text[]) from public, anon, authenticated;
