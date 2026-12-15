# 배지 그림(작은 앞면)이 오른쪽 위로 닿는 끝과 투명한 옆 여백을 재 BadgeArtReach.kt를 만든다
# 새 배지 점을 그림에서 같은 거리에 두고, 칩의 보이는 좌우 여백과 글 사이를 맞추려고 쓴다. 그림이 좌우 대칭이라 왼쪽만 잰다. 그림을 바꾸면 다시 돌린다
# 쓰는 법: python3 -I scripts/badge/reach.py  (macOS sips로 WebP를 푼다)
import math
import os
import struct
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
ART = os.path.join(ROOT, 'shared/core/ui/src/commonMain/composeResources/drawable')
OUT = os.path.join(ROOT, 'shared/core/ui/src/commonMain/kotlin/org/sjhstudio/diary/core/ui/badge/BadgeArtReach.kt')

# 점이 놓이는 45°에서 양옆 15°까지. 별 모양 테의 뾰족한 끝이 점 옆으로 오지 않게
DEGREES = range(30, 61, 2)
EDGE_ALPHA = 128


def measure(path, tmp):
    bmp = os.path.join(tmp, 'a.bmp')
    subprocess.run(['sips', '-s', 'format', 'bmp', path, '--out', bmp], check=True, capture_output=True)
    d = open(bmp, 'rb').read()
    off = struct.unpack('<I', d[10:14])[0]
    w, h = struct.unpack('<ii', d[18:26])
    bpp = struct.unpack('<H', d[28:30])[0] // 8
    if bpp != 4:
        sys.exit(f'알파 없는 그림: {path}')
    row = (w * bpp + 3) & ~3
    flip = h > 0
    h = abs(h)

    def alpha(x, y):
        x, y = int(x), int(y)
        if x < 0 or y < 0 or x >= w or y >= h:
            return 0
        yy = h - 1 - y if flip else y
        return d[off + yy * row + x * bpp + 3]

    c = w / 2
    best = 0.0
    for deg in DEGREES:
        t = math.radians(deg)
        r = c
        while r > 0 and alpha(c + r * math.cos(t), c - r * math.sin(t)) < EDGE_ALPHA:
            r -= 1
        best = max(best, r)
    left = next(x for x in range(w) if any(alpha(x, y) >= EDGE_ALPHA for y in range(h)))
    return best / w, left / w


def table(comment, name, rows):
    body = [f'        "{n}" to {v:.3f}f{"," if i < len(rows) - 1 else ""}' for i, (n, v) in enumerate(rows)]
    return ['', f'/** {comment} */', f'internal val {name}: Map<String, Float> =', '    mapOf(', *body, '    )']


def main():
    names = sorted(
        f[:-5] for f in os.listdir(ART)
        if f.startswith('badge_') and f.endswith('.webp') and not f.endswith(('_back.webp', '_large.webp'))
    )
    with tempfile.TemporaryDirectory() as tmp:
        rows = [(n, *measure(os.path.join(ART, n + '.webp'), tmp)) for n in names]
    lines = [
        '// scripts/badge/reach.py로 만듦. 배지 그림을 바꾸면 다시 돌림',
        'package org.sjhstudio.diary.core.ui.badge',
        *table('그림 칸 가운데에서 오른쪽 위로 그림이 닿는 끝(칸 폭 대비). 작은 앞면 그림 이름별', 'artReach', [(n, r) for n, r, _ in rows]),
        *table('그림 칸 안의 투명한 옆 여백(칸 폭 대비). 작은 앞면 그림 이름별', 'artMargin', [(n, m) for n, _, m in rows]),
        '',
    ]
    open(OUT, 'w').write('\n'.join(lines))
    print(f'{len(rows)}개 → {os.path.relpath(OUT, ROOT)}')


main()
