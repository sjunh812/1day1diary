#!/bin/sh
# 렌더(960px)를 앱 그림(WebP)으로
# 작은 앞면 352px(모음 88dp × 4배), 큰 앞면·뒷면 736px(상세 184dp × 4배)
# 작은 앞면 q85, 뒷면 q80. 큰 앞면은 오래 보는 상세라 q95와 선명한 색 변환(테두리 색 번짐 없음)
# 쓰는 법: sh scripts/badge/export_webp.sh <렌더 폴더> <단계·해·달 렌더 폴더>
set -eu
HERE=$(cd "$(dirname "$0")" && pwd)
OUT="$HERE/../../shared/core/ui/src/commonMain/composeResources/drawable"
RENDERS=$1
EXTRA=$2
webp() {
  src=$1 name=$2 side=$3 quality=$4
  shift 4
  cwebp -quiet -q "$quality" "$@" -crop 90 78 780 780 -resize "$side" "$side" -alpha_q 90 "$src" -o "$OUT/$name.webp"
}
front() {
  webp "$1" "$2" 352 85
  webp "$1" "$2_large" 736 95 -sharp_yuv
}
back() { webp "$1" "$2_back" 736 80; }
while read -r k id; do
  front "$RENDERS/$k.png" "badge_$id"
  back "$RENDERS/${k}_back.png" "badge_$id"
done < "$HERE/ids.txt"
for t in 1 2 3 4 5; do
  front "$EXTRA/k02_t$t.png" "badge_daily_streak_$t"
  back "$EXTRA/k02_t${t}_back.png" "badge_daily_streak_$t"
  front "$EXTRA/k03_t$t.png" "badge_entry_count_$t"
  back "$EXTRA/k03_t${t}_back.png" "badge_entry_count_$t"
done
for y in $(seq 1 31); do front "$EXTRA/k04_y$y.png" "badge_years_together_$y"; done
for y in 5 10; do back "$EXTRA/k04_y${y}_back.png" "badge_years_together_$y"; done
for m in 1 2 3 4 5 6 7 8 9 10 11 12; do front "$EXTRA/k23_m$m.png" "badge_same_number_$m"; done
