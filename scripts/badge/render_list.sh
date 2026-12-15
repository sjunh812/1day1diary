#!/bin/bash
# list.txt 배지 앞뒤: 사용법 render_list.sh <출력 폴더> [배지 번호 정규식]
B=/opt/homebrew/bin/blender; H="$(cd "$(dirname "$0")" && pwd)"; O="$1"; P="${2:-k[0-9]+}"; mkdir -p "$O"
grep -E "^r ($P) " "$H/list.txt" | while read -r _ k rest; do
  $B -b -P "$H/apple3.py" -- "$O/$k.png" $rest tone=matte2 pal=app >/dev/null 2>&1 || echo "fail $k"
  $B -b -P "$H/apple3.py" -- "$O/${k}_back.png" $rest tone=matte2 pal=app side=back >/dev/null 2>&1 || echo "fail ${k}_back"
done
echo done
