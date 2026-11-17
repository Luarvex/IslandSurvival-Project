-- 孤島求生：排行榜「繁榮度」和「本月成長」（競賽版 0.84.0）。在 Supabase SQL Editor 執行一次
-- （要先執行過 schema.sql、social.sql、friends.sql、leaderboard_land.sql）；可重複執行。
--
-- 繁榮度：島上建築的價值加上土地（App 的 domain/Prosperity.kt 算好，0.84.0 起放在雲端存檔的
--   data->'prosperity'）。觸發器在每次上傳時把它抄到 saves.prosperity，但不超過存檔本身的島
--   最多值多少（每棟建築最多 100、每格土地 5），只改數字的存檔衝不上榜；還沒用 0.84.0 上傳過的
--   存檔先以「土地格數 × 5」計算。
-- 本月成長：這個月（台灣時間）繁榮度漲了多少。每個月第一次上傳時，把「上傳前」的繁榮度記在
--   prosperity_months 當起點；成長 = 現在的繁榮度 − 起點（不會小於 0）。舊存檔第一次用 0.84.0
--   上傳時，起點就是那次上傳的值，所以換算方式改變不會被算成成長。
-- leaderboard(p_by) 多了 'prosperity' 和 'month'；舊版 App 用的 'level'、'focus'、'land' 照舊。

do $$ begin
  if not exists (select 1 from information_schema.columns
                  where table_schema = 'public' and table_name = 'saves' and column_name = 'land') then
    raise exception '請先執行 leaderboard_land.sql';
  end if;
end $$;

alter table public.saves add column if not exists prosperity int not null default 0;

-- The score in a save file; without one (uploaded before 0.84.0), the land counts 5 a tile.
-- It can't be more than the save's own island could be worth: no building is worth over 100
-- (domain/Prosperity.kt; ProsperityTest checks it) and a tile is 5. So a file that only changes
-- the number can't top the board; it would have to carry the buildings too.
create or replace function public.save_prosperity(p_data jsonb, p_land int)
returns int language sql immutable set search_path = public as $$
  select least(greatest(
    case when jsonb_typeof(p_data->'prosperity') = 'number'
              and (p_data->>'prosperity')::numeric < 2147483647
         then floor((p_data->>'prosperity')::numeric)::int
         else coalesce(p_land, 0) * 5 end, 0),
    coalesce(p_land, 0) * 5
      + 100 * coalesce(jsonb_array_length(case when jsonb_typeof(p_data->'tables'->'building') = 'array'
                                               then p_data->'tables'->'building' else '[]'::jsonb end), 0),
    1000000);
$$;

-- Where each player's 繁榮度 stood when the month began (their first upload that month).
create table if not exists public.prosperity_months (
  user_id     uuid not null references auth.users (id) on delete cascade,
  month       date not null,
  start_value int  not null,
  primary key (user_id, month)
);
alter table public.prosperity_months enable row level security;
revoke all on public.prosperity_months from anon, authenticated;

create or replace function public.saves_set_prosperity()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  this_month date := date_trunc('month', now() at time zone 'Asia/Taipei')::date;
begin
  -- After saves_set_land (triggers run in name order), so new.land is already counted.
  new.prosperity := public.save_prosperity(new.data, new.land);
  insert into public.prosperity_months (user_id, month, start_value)
  values (
    new.user_id, this_month,
    case when tg_op = 'UPDATE' and old.data ? 'prosperity' then old.prosperity else new.prosperity end
  )
  on conflict (user_id, month) do nothing;
  return new;
end;
$$;

drop trigger if exists saves_set_prosperity on public.saves;
create trigger saves_set_prosperity before insert or update of data on public.saves
  for each row execute function public.saves_set_prosperity();

-- Saves uploaded before this script (no prosperity in them yet: land × 5).
update public.saves set prosperity = public.save_prosperity(data, land) where prosperity = 0;

create index if not exists saves_prosperity_rank on public.saves (prosperity desc, level desc);

-- Top 500 by level, focus minutes, land, 繁榮度 or this month's growth (ties share a place), plus
-- the caller's own row. Admins and flagged saves are left out, as before. The month board lists
-- only those who grew this month.
drop function if exists public.leaderboard(text);
create or replace function public.leaderboard(p_by text default 'level')
returns table (place bigint, name text, username text, island_name text, level int, focus_minutes bigint,
               is_me boolean, land int, prosperity int, month_gain int)
language plpgsql stable security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  this_month date := date_trunc('month', now() at time zone 'Asia/Taipei')::date;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  if p_by not in ('level', 'focus', 'land', 'prosperity', 'month') then raise exception 'bad_kind'; end if;
  return query
    with base as (
      select s.user_id, s.level, s.focus_minutes, s.land, s.prosperity,
             greatest(s.prosperity - coalesce(m.start_value, s.prosperity), 0) as gain,
             coalesce(s.island_name, p.island_name) as island
        from public.saves s
        join public.profiles p on p.id = s.user_id
        left join public.prosperity_months m on m.user_id = s.user_id and m.month = this_month
       where p.role <> 'admin' and not s.flagged
    )
    , ranked as (
      select b.*,
             case p_by
               when 'focus'      then rank() over (order by b.focus_minutes desc, b.level desc)
               when 'land'       then rank() over (order by b.land desc, b.level desc)
               when 'prosperity' then rank() over (order by b.prosperity desc, b.level desc)
               when 'month'      then rank() over (order by b.gain desc, b.prosperity desc)
               else rank() over (order by b.level desc, b.focus_minutes desc) end as r
        from base b
    )
    , top as (
      select * from ranked k where p_by <> 'month' or k.gain > 0 order by k.r, k.user_id limit 500
    )
    select k.r, public.player_name(k.user_id), p.username::text, k.island, k.level, k.focus_minutes, k.user_id = me,
           k.land, k.prosperity, k.gain
      from top k join public.profiles p on p.id = k.user_id
    union all
    select k.r, public.player_name(k.user_id), p.username::text, k.island, k.level, k.focus_minutes, true,
           k.land, k.prosperity, k.gain
      from ranked k join public.profiles p on p.id = k.user_id
     where k.user_id = me and not exists (select 1 from top t where t.user_id = me);
end;
$$;

revoke all on function public.leaderboard(text) from public, anon;
grant execute on function public.leaderboard(text) to authenticated;
