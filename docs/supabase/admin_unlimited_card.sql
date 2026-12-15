-- 孤島求生 1.0.8：admin 開「無限資源」時，所在的團隊也有群島月卡（要先跑過 teams.sql 和 ops.sql；可重複執行）。
-- 島主月卡和豪華通行證是 App 自己給（無限資源開著時）；這份只處理要伺服器判斷的群島月卡。

-- 1.0.8: a team with an admin whose 無限資源 is on (管理後台 → App 設定) has the card too, kept 30
-- days ahead while it stays on (greatest() skips the null when there is no such admin).
create or replace function public.team_card_until(p_team bigint)
returns timestamptz language sql stable security definer set search_path = public as $$
  select greatest(
    (select max(c.ends_at) from public.team_cards c
      where c.team_id = p_team and c.ends_at > now()
        and (c.purchase_token is null or exists (
          select 1 from public.purchases p where p.purchase_token = c.purchase_token and p.status = 'granted'))),
    (select now() + interval '30 days'
      where exists (select 1 from public.team_members m
                      join public.profiles pr on pr.id = m.user_id and pr.role = 'admin'
                      join public.admin_prefs a on a.user_id = m.user_id and a.unlimited
                     where m.team_id = p_team)));
$$;
revoke all on function public.team_card_until(bigint) from public, anon, authenticated;
