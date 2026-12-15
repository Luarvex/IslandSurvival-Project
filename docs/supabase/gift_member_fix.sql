-- 1.0.1：後台「送會員／通行證」、系統信件和禮包碼可以附島主月卡（memberDays）和豪華通行證（passes）。
-- 之前伺服器不認得這兩個欄位，寄信會失敗（bad_reward）。重複執行沒關係。
create or replace function public.admin_gift_reward_ok(r jsonb)
returns boolean language plpgsql immutable set search_path = public as $$
declare
  k text;
  v jsonb;
begin
  if r is null or jsonb_typeof(r) <> 'object' or r = '{}'::jsonb then return false; end if;
  for k, v in select * from jsonb_each(r) loop
    if k in ('coins', 'diamonds', 'flags', 'shopSaleHours') then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> trunc((v #>> '{}')::numeric) then return false; end if;
      if (v #>> '{}')::numeric < 0
         or (k = 'coins' and (v #>> '{}')::numeric > 10000000)
         or (k = 'diamonds' and (v #>> '{}')::numeric > 100000)
         or (k = 'flags' and (v #>> '{}')::numeric > 1000)
         or (k = 'shopSaleHours' and (v #>> '{}')::numeric > 720) then return false; end if;
    elsif k = 'coinMultiplier' then
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric not between 1 and 10 then return false; end if;
    elsif k in ('memberDays', 'passes') then
      -- 1.0.0：島主月卡天數（1～365）、豪華通行證個月（1～12）。
      if jsonb_typeof(v) <> 'number' or (v #>> '{}')::numeric <> trunc((v #>> '{}')::numeric) then return false; end if;
      if (v #>> '{}')::numeric < 1
         or (k = 'memberDays' and (v #>> '{}')::numeric > 365)
         or (k = 'passes' and (v #>> '{}')::numeric > 12) then return false; end if;
    elsif k in ('items', 'buildings') then
      if jsonb_typeof(v) <> 'object' then return false; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[A-Z0-9_]{1,40}$' or jsonb_typeof(e.value) <> 'number'
                     or (e.value #>> '{}')::numeric not between 1 and 999
                     or (e.value #>> '{}')::numeric <> trunc((e.value #>> '{}')::numeric)) then return false; end if;
    elsif k = 'raids' then
      -- 1.0.0：副本（App 的副本代號，小寫），每種 1～10 個，放進背包。
      if jsonb_typeof(v) <> 'object' then return false; end if;
      if exists (select 1 from jsonb_each(v) e
                  where e.key !~ '^[a-z][a-z_]{0,40}$' or jsonb_typeof(e.value) <> 'number'
                     or (e.value #>> '{}')::numeric not between 1 and 10
                     or (e.value #>> '{}')::numeric <> trunc((e.value #>> '{}')::numeric)) then return false; end if;
    else
      return false;
    end if;
  end loop;
  return true;
end;
$$;
