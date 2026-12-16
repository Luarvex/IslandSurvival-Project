#!/usr/bin/env bash
# Builds docs/supabase/release/1.0.0_all.sql: every SQL file 1.0.0 needs, in the order they
# depend on each other (this repo's and Luarvex-Admin's). Run from this repo's root, with
# Luarvex-Admin checked out next to it (../luarvex-admin) or at $ADMIN.
set -euo pipefail
ADMIN="${ADMIN:-../luarvex-admin}"
OUT=docs/supabase/release/1.0.0_all.sql
FILES=(
  docs/supabase/ops.sql
  docs/supabase/gift_topup.sql
  docs/supabase/study_rooms.sql
  docs/supabase/teams.sql
  "$ADMIN/sql/admin_web.sql"
  "$ADMIN/sql/admin_saves.sql"
  "$ADMIN/sql/live_events.sql"
  "$ADMIN/sql/pass_themes.sql"
  "$ADMIN/sql/pass_seasons.sql"
  "$ADMIN/sql/surveys.sql"
  "$ADMIN/sql/comeback.sql"
  "$ADMIN/sql/revenue.sql"
  "$ADMIN/sql/admin_by_id.sql"
  "$ADMIN/sql/study_rooms_admin.sql"
  "$ADMIN/sql/teams_admin.sql"
  "$ADMIN/sql/member_trial.sql"
  "$ADMIN/sql/test_bots.sql"
  "$ADMIN/sql/account_sweep.sql"
  docs/supabase/gift_member_fix.sql
  docs/supabase/glory.sql
  docs/supabase/google_only.sql
  docs/supabase/admin_no_limits.sql
  docs/supabase/focus_tags.sql
  docs/supabase/raid_join.sql
  docs/supabase/team_close_raids.sql
)
{
  echo "-- ====================================================================================="
  echo "-- 孤島求生 1.0.0：上架前要執行的全部 SQL，合成一個檔（Supabase → SQL Editor 貼上整份 → Run）"
  echo "-- 由 docs/supabase/release/build_1_0_0.sh 產生，不要直接改這個檔；改原本的檔再重新產生。"
  echo "-- 每一段都可以重複執行。前提：之前版本的 SQL（schema.sql、friends.sql、moderation.sql、"
  echo "-- gift_admin.sql…）都已經執行過。"
  echo "-- google_only.sql 的第 3 段（停用非 Google 帳號）是註解，不會執行：先看第 2 段列出的結果再決定。"
  echo "-- 內容："
  for f in "${FILES[@]}"; do echo "--   $(basename "$(dirname "$f")")/$(basename "$f")"; done
  echo "-- ====================================================================================="
  for f in "${FILES[@]}"; do
    echo
    echo
    echo "-- #####################################################################################"
    echo "-- ##### $(basename "$(dirname "$f")")/$(basename "$f")"
    echo "-- #####################################################################################"
    echo
    cat "$f"
  done
} > "$OUT"
echo "wrote $OUT ($(wc -l < "$OUT") lines)"
