#!/bin/bash
# 단계·해·같은 숫자 그림: 사용법 render_extra.sh <출력 폴더>
B=/opt/homebrew/bin/blender; H="$(cd "$(dirname "$0")" && pwd)"; O="$1"; mkdir -p "$O"
r() { $B -b -P "$H/apple3.py" -- "$@" tone=matte2 pal=app >/dev/null 2>&1 || echo "fail $1"; }
for tn in "1 7" "2 30" "3 100" "4 365" "5 1000"; do set -- $tn
  r "$O/k02_t$1.png" $1 flame2 orange $2 numbig=1 numdy=-0.133 shape=seal12
  r "$O/k02_t$1_back.png" $1 flame2 orange $2 numbig=1 numdy=-0.133 shape=seal12 side=back
done
for tn in "1 10" "2 50" "3 100" "4 500" "5 1000"; do set -- $tn
  r "$O/k03_t$1.png" $1 bookstack blue $2 shape=octagon numbig=1 numdy=-0.089
  r "$O/k03_t$1_back.png" $1 bookstack blue $2 shape=octagon numbig=1 numdy=-0.089 side=back
done
# 함께한 해: 1~4년 금, 5~9년 백금, 10년부터 무지개. 31은 30년이 넘었을 때 쓰는 숫자 없는 그림
rim() { if [ "$1" -lt 5 ]; then echo 3; elif [ "$1" -lt 10 ]; then echo 4; else echo 5; fi; }
for y in $(seq 1 30); do r "$O/k04_y$y.png" "$(rim "$y")" cake rose $y shape=rosette numbig=1 numdy=-0.133; done
r "$O/k04_y31.png" 5 cake rose - shape=rosette
for y in 5 10; do r "$O/k04_y${y}_back.png" "$(rim "$y")" cake rose $y shape=rosette numbig=1 numdy=-0.133 side=back; done
for m in 1 2 3 4 5 6 7 8 9 10 11 12; do r "$O/k23_m$m.png" 3 none green "$m·$m·$m" shape=squircle numbig=1 tdy=0.03; done
echo done
