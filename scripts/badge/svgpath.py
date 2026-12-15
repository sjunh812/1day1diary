# SVG path d → 다각형 고리 목록 (viewBox 256 → -1..1, y 위로)
import math, re

TOK = re.compile(r"[MmLlHhVvCcSsQqTtAaZz]|-?(?:\d+\.?\d*|\.\d+)(?:e-?\d+)?")


def _arc(x1, y1, rx, ry, phi, fa, fs, x2, y2, n=24):
    if rx == 0 or ry == 0:
        return [(x2, y2)]
    cp, sp = math.cos(phi), math.sin(phi)
    dx, dy = (x1 - x2) / 2, (y1 - y2) / 2
    x1p, y1p = cp * dx + sp * dy, -sp * dx + cp * dy
    lam = x1p ** 2 / rx ** 2 + y1p ** 2 / ry ** 2
    if lam > 1:
        rx *= math.sqrt(lam); ry *= math.sqrt(lam)
    num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
    den = rx * rx * y1p * y1p + ry * ry * x1p * x1p
    co = math.sqrt(max(0, num / den)) * (-1 if fa == fs else 1)
    cxp, cyp = co * rx * y1p / ry, -co * ry * x1p / rx
    cx = cp * cxp - sp * cyp + (x1 + x2) / 2
    cy = sp * cxp + cp * cyp + (y1 + y2) / 2
    ang = lambda ux, uy, vx, vy: math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)
    t1 = ang(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry)
    dt = ang((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry)
    if not fs and dt > 0:
        dt -= 2 * math.pi
    elif fs and dt < 0:
        dt += 2 * math.pi
    k = max(4, int(abs(dt) / (2 * math.pi) * n * 2))
    out = []
    for i in range(1, k + 1):
        t = t1 + dt * i / k
        out.append((cx + rx * math.cos(t) * cp - ry * math.sin(t) * sp, cy + rx * math.cos(t) * sp + ry * math.sin(t) * cp))
    return out


def parse(d, n=16):
    t = TOK.findall(d)
    i = 0; cmd = None; loops = []; cur = []
    x = y = sx = sy = 0.0; lc = None

    def num():
        nonlocal i
        v = float(t[i]); i += 1; return v

    while i < len(t):
        if re.match(r"[A-Za-z]", t[i]):
            cmd = t[i]; i += 1
            if cmd in "Zz":
                if cur:
                    loops.append(cur)
                cur = []; x, y = sx, sy; lc = None
                continue
        rel = cmd.islower(); C = cmd.upper()
        ox, oy = (x, y) if rel else (0, 0)
        if C == "M":
            if cur:
                loops.append(cur)
            x, y = ox + num(), oy + num(); sx, sy = x, y; cur = [(x, y)]
            cmd = "l" if rel else "L"; lc = None
        elif C == "L":
            x, y = ox + num(), oy + num(); cur.append((x, y)); lc = None
        elif C == "H":
            x = ox + num(); cur.append((x, y)); lc = None
        elif C == "V":
            y = (y if rel else 0) + num(); cur.append((x, y)); lc = None
        elif C in "CS":
            if C == "C":
                c1 = (ox + num(), oy + num())
            else:
                c1 = (2 * x - lc[0], 2 * y - lc[1]) if lc else (x, y)
            c2 = (ox + num(), oy + num()); p = (ox + num(), oy + num())
            for k in range(1, n + 1):
                s = k / n; a = (1 - s)
                cur.append((a ** 3 * x + 3 * a * a * s * c1[0] + 3 * a * s * s * c2[0] + s ** 3 * p[0],
                            a ** 3 * y + 3 * a * a * s * c1[1] + 3 * a * s * s * c2[1] + s ** 3 * p[1]))
            lc = c2; x, y = p
        elif C in "QT":
            c1 = (ox + num(), oy + num()) if C == "Q" else ((2 * x - lc[0], 2 * y - lc[1]) if lc else (x, y))
            p = (ox + num(), oy + num())
            for k in range(1, n + 1):
                s = k / n; a = 1 - s
                cur.append((a * a * x + 2 * a * s * c1[0] + s * s * p[0], a * a * y + 2 * a * s * c1[1] + s * s * p[1]))
            lc = c1; x, y = p
        elif C == "A":
            rx, ry, rot = num(), num(), num(); fa, fs = int(num()), int(num())
            p = (ox + num(), oy + num())
            cur += _arc(x, y, abs(rx), abs(ry), math.radians(rot), fa, fs, p[0], p[1])
            x, y = p; lc = None
    if cur:
        loops.append(cur)
    out = []
    for L in loops:
        L2 = []
        for p in L:
            if not L2 or math.hypot(p[0] - L2[-1][0], p[1] - L2[-1][1]) > 1e-3:
                L2.append(p)
        if len(L2) > 2 and math.hypot(L2[0][0] - L2[-1][0], L2[0][1] - L2[-1][1]) < 1e-3:
            L2.pop()
        out.append([((px - 128) / 128, (128 - py) / 128) for px, py in L2])
    return out


def icon(name, root):
    import os
    s = open(os.path.join(root, name + "-fill.svg")).read()
    ds = re.findall(r' d="([^"]+)"', s)
    loops = []
    for d in ds:
        loops += parse(d)
    vb = re.search(r'viewBox="([^"]+)"', s)
    w = float(vb.group(1).split()[2]) if vb else 256.0
    if abs(w - 256) > 1e-6:
        # 다른 크기 viewBox는 256 기준으로 맞춤
        k = 256.0 / w
        loops = [[(((x * 128 + 128) * k - 128) / 128, (128 - (128 - y * 128) * k) / 128) for x, y in l] for l in loops]
    return loops
