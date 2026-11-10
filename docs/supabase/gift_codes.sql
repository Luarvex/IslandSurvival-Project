-- 孤島求生: 禮包碼 (0.56.0)
-- Run after schema.sql. Safe to run again.
--
-- You make codes here (SQL Editor or Table Editor → gift_codes); players type them in the app
-- (設定 → 帳號與雲端存檔 → 兌換禮包碼). Each account can use a code once.
--
-- Making a code:
--   insert into public.gift_codes (code, reward, max_uses, ends_at, note) values
--     ('WELCOME2026', '{"coins": 500, "diamonds": 30, "items": {"POTION_SMALL": 3}}', null, '2026-12-31 23:59+08', '上架慶祝');
-- reward keys (all optional): coins, diamonds, flags, items {ShopItem name: n}, buildings {BuildingType name: n}
-- 競賽版 (App 0.60.4+) also reads: shopSaleHours (hours of half price in the shop) and
-- coinMultiplier (the coins the player has now times this, e.g. 1.5). See test_codes.sql.
-- max_uses: how many accounts in all (null = no limit). starts_at / ends_at: when it works (null = always).
-- Turning a code off: update public.gift_codes set active = false where code = 'WELCOME2026';
-- Who used it: select * from public.gift_code_redemptions where code = 'WELCOME2026';

create extension if not exists citext;

create table if not exists public.gift_codes (
  code       citext primary key check (char_length(code) between 4 and 32 and code ~ '^[A-Za-z0-9_-]+$'),
  reward     jsonb not null check (jsonb_typeof(reward) = 'object'),
  max_uses   int check (max_uses is null or max_uses > 0),
  uses       int not null default 0,
  starts_at  timestamptz,
  ends_at    timestamptz,
  active     boolean not null default true,
  note       text,
  created_at timestamptz not null default now()
);

create table if not exists public.gift_code_redemptions (
  code        citext not null references public.gift_codes (code) on delete cascade,
  user_id     uuid   not null references auth.users (id) on delete cascade,
  redeemed_at timestamptz not null default now(),
  primary key (code, user_id)
);

alter table public.gift_codes            enable row level security;
alter table public.gift_code_redemptions enable row level security;
-- No policies: players never read the codes; only redeem_gift_code() below touches them.

create table if not exists public.gift_code_misses (user_id uuid not null, at timestamptz not null default now());
create index if not exists gift_code_misses_user on public.gift_code_misses (user_id, at);
alter table public.gift_code_misses enable row level security;

-- Uses a code for the caller and returns its reward. A wrong code returns {"error":
-- "code_not_found"}; other problems raise not_signed_in, code_expired, code_used_up,
-- code_already_used or code_too_many_tries.
create or replace function public.redeem_gift_code(p_code text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  c public.gift_codes;
begin
  if me is null then raise exception 'not_signed_in'; end if;
  -- Guessing codes: at most 10 wrong tries an hour per account.
  if (select count(*) from public.gift_code_misses where user_id = me and at > now() - interval '1 hour') >= 10 then
    raise exception 'code_too_many_tries';
  end if;
  select * into c from public.gift_codes where code = trim(p_code)::citext for update;
  if c.code is null or not c.active then
    -- Returned, not raised: an error would also undo the miss being counted.
    insert into public.gift_code_misses (user_id) values (me);
    return jsonb_build_object('error', 'code_not_found');
  end if;
  if (c.starts_at is not null and now() < c.starts_at) or (c.ends_at is not null and now() > c.ends_at) then
    raise exception 'code_expired';
  end if;
  if exists (select 1 from public.gift_code_redemptions r where r.code = c.code and r.user_id = me) then
    raise exception 'code_already_used';
  end if;
  if c.max_uses is not null and c.uses >= c.max_uses then raise exception 'code_used_up'; end if;
  insert into public.gift_code_redemptions (code, user_id) values (c.code, me);
  update public.gift_codes set uses = uses + 1 where code = c.code;
  return jsonb_build_object('code', c.code::text) || c.reward;
end;
$$;

revoke all on function public.redeem_gift_code(text) from public, anon;
grant execute on function public.redeem_gift_code(text) to authenticated;
