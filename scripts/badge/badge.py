# 배지 렌더 (blender -b -P badge.py -- out.png style shape icon palette)
import bpy, sys, math, glob
from mathutils import Vector

a = sys.argv[sys.argv.index("--") + 1:]
OUT, STYLE, SHAPE, ICON, PAL = a[:5]
TEXT = a[5] if len(a) > 5 else ""
CUTE = STYLE == "cute"
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene


def lin(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(((x + 0.055) / 1.055) ** 2.4 if x > 0.04045 else x / 12.92 for x in c) + (1,)


# ---------- 2D 도형 ----------
def chaikin(p, it=3, closed=True):
    for _ in range(it):
        q = []
        n = len(p)
        for i in range(n if closed else n - 1):
            a_, b_ = p[i], p[(i + 1) % n]
            q += [(0.75 * a_[0] + 0.25 * b_[0], 0.75 * a_[1] + 0.25 * b_[1]),
                  (0.25 * a_[0] + 0.75 * b_[0], 0.25 * a_[1] + 0.75 * b_[1])]
        p = q
    return p


def rpoly(pts, rr, k=12):
    out = []
    n = len(pts)
    for i in range(n):
        p0, p1, p2 = pts[i - 1], pts[i], pts[(i + 1) % n]
        v1 = (p0[0] - p1[0], p0[1] - p1[1]); v2 = (p2[0] - p1[0], p2[1] - p1[1])
        l1, l2 = math.hypot(*v1), math.hypot(*v2)
        v1 = (v1[0] / l1, v1[1] / l1); v2 = (v2[0] / l2, v2[1] / l2)
        a = (p1[0] + v1[0] * rr, p1[1] + v1[1] * rr); b = (p1[0] + v2[0] * rr, p1[1] + v2[1] * rr)
        for j in range(k + 1):
            t = j / k
            out.append(((1 - t) ** 2 * a[0] + 2 * (1 - t) * t * p1[0] + t * t * b[0], (1 - t) ** 2 * a[1] + 2 * (1 - t) * t * p1[1] + t * t * b[1]))
    return out


def circle(r=1, n=128, cx=0, cy=0):
    return [(cx + r * math.cos(2 * math.pi * i / n), cy + r * math.sin(2 * math.pi * i / n)) for i in range(n)]


def poly(n, r=1, rot=90):
    return [(r * math.cos(math.radians(rot + 360 * i / n)), r * math.sin(math.radians(rot + 360 * i / n))) for i in range(n)]


def scale(p, s, dx=0, dy=0):
    return [(x * s + dx, y * s + dy) for x, y in p]


def shape_loop(name, s=1.0):
    if name == "circle":
        return circle(s)
    if name == "hex":
        return scale(rpoly(poly(6, 1.08, 90), 0.22), s)
    if name == "shield":
        # 아래는 꺾임 없이 곡선 두 개가 끝에서 둥글게 만남
        def bez(p0, p1, p2, p3, n):
            return [tuple((1 - t) ** 3 * a + 3 * (1 - t) ** 2 * t * b + 3 * (1 - t) * t * t * c + t ** 3 * d for a, b, c, d in zip(p0, p1, p2, p3)) for t in [i / n for i in range(n)]]
        tip = 0.07
        right = bez((0.86, 0.12), (0.86, -0.42), (0.42, -0.78), (tip, -0.99), 40)
        bottom = [(tip * math.cos(math.pi * (0.5 - i / 12) - math.pi / 2) * 1, -0.99 - 0.035 * math.sin(math.pi * i / 12)) for i in range(13)]
        bottom = [(tip - 2 * tip * i / 12, -0.99 - 0.03 * math.sin(math.pi * i / 12)) for i in range(13)]
        left = [(-x, y) for x, y in reversed(right)]
        top = rpoly([(-0.86, 0.92), (0.86, 0.92), (0.86, 0.12), (-0.86, 0.12)], 0.16)
        # 위 두 모서리만 쓰고 옆선 아래는 곡선으로 잇기
        n = len(top) // 4
        tl, tr = top[:n], top[n:2 * n]
        return scale(tl + tr + [(0.86, 0.2)] + right + bottom[1:-1] + left + [(-0.86, 0.2)], s)
    if name == "rosette":
        return [(s * (1 + 0.055 * math.cos(16 * t)) * math.cos(t) * 0.97, s * (1 + 0.055 * math.cos(16 * t)) * math.sin(t) * 0.97)
                for t in [2 * math.pi * i / 512 for i in range(512)]]
    if name == "squircle":
        return [(s * math.copysign(abs(math.cos(t)) ** 0.5, math.cos(t)) * 0.92, s * math.copysign(abs(math.sin(t)) ** 0.5, math.sin(t)) * 0.92)
                for t in [2 * math.pi * i / 256 for i in range(256)]]
    if name == "star":
        pts = []
        for i in range(10):
            r = 1.02 if i % 2 == 0 else 0.62
            t = math.radians(90 + 36 * i)
            pts.append((r * math.cos(t), r * math.sin(t)))
        return scale(rpoly(pts, 0.12), s)
    raise ValueError(name)


def stroke(pts, w):
    L, R = [], []
    for i, p in enumerate(pts):
        q0 = pts[max(i - 1, 0)]
        q1 = pts[min(i + 1, len(pts) - 1)]
        dx, dy = q1[0] - q0[0], q1[1] - q0[1]
        d = math.hypot(dx, dy) or 1
        nx, ny = -dy / d * w / 2, dx / d * w / 2
        L.append((p[0] + nx, p[1] + ny))
        R.append((p[0] - nx, p[1] - ny))
    # 둥근 끝
    def cap(c, ang0):
        return [(c[0] + w / 2 * math.cos(ang0 + math.pi * k / 8), c[1] + w / 2 * math.sin(ang0 + math.pi * k / 8)) for k in range(1, 8)]
    e = pts[-1]; e0 = pts[-2]
    a1 = math.atan2(e[1] - e0[1], e[0] - e0[0]) + math.pi / 2
    s_ = pts[0]; s1 = pts[1]
    a0 = math.atan2(s_[1] - s1[1], s_[0] - s1[0]) + math.pi / 2
    return L + cap(e, a1 - math.pi) [::-1][::-1] + R[::-1] + cap(s_, a0 - math.pi)


def crescent():
    R, r, c = 0.5, 0.43, (0.22, 0.14)
    outer = [p for p in circle(R, 720) if math.hypot(p[0] - c[0], p[1] - c[1]) > r]
    # 연속되도록 회전
    idx = max(range(len(outer)), key=lambda i: math.hypot(outer[i][0] - outer[i - 1][0], outer[i][1] - outer[i - 1][1]))
    outer = outer[idx:] + outer[:idx]
    inner = [p for p in circle(r, 720, *c) if math.hypot(*p) < R]
    idx = max(range(len(inner)), key=lambda i: math.hypot(inner[i][0] - inner[i - 1][0], inner[i][1] - inner[i - 1][1]))
    inner = inner[idx:] + inner[:idx]
    loop = outer + inner[::-1]
    return [scale(loop, 1.25, -0.06, 0)]


def flame(s=1.0, dy=0.0):
    pts = []
    for i in range(240):
        t = 2 * math.pi * i / 240
        x = 0.48 * math.sin(t) * abs(math.sin(t / 2)) ** 1.1
        y = 0.55 * math.cos(t)
        x += 0.06 * math.sin(t / 2) ** 6 * math.cos(t) * 0
        pts.append((x * s, y * s + dy))
    return pts


def rrect(w, h, r, cx=0, cy=0):
    return rpoly([(cx - w / 2, cy - h / 2), (cx + w / 2, cy - h / 2), (cx + w / 2, cy + h / 2), (cx - w / 2, cy + h / 2)][::-1], r)


def icon_loops(name, cute=False):
    """(main, overlay)"""
    if name == "moon":
        return crescent(), []
    if name == "flame":
        F = [(0, -0.56), (0.33, -0.47), (0.47, -0.17), (0.41, 0.13), (0.24, 0.33), (0.17, 0.64), (0.01, 0.42),
             (-0.13, 0.5), (-0.21, 0.24), (-0.42, 0.06), (-0.46, -0.2), (-0.33, -0.47)]
        F = chaikin(F[::-1], 3)
        return [scale(F, 1.05)], [scale(F, 0.5, 0, -0.26)]
    if name == "sun":
        L = [circle(0.27)]
        for k in range(8):
            t = 2 * math.pi * k / 8
            if cute:
                L.append(circle(0.065, 48, 0.44 * math.cos(t), 0.44 * math.sin(t)))
            else:
                L.append(stroke([(0.37 * math.cos(t), 0.37 * math.sin(t)), (0.5 * math.cos(t), 0.5 * math.sin(t))], 0.1))
        return L, []
    if name == "umbrella":
        can = [(0.55 * math.cos(math.pi * i / 64), 0.55 * math.sin(math.pi * i / 64)) for i in range(65)]
        bottom = []
        for k in range(3):
            x0, x1 = -0.55 + k * 0.3667, -0.55 + (k + 1) * 0.3667
            for i in range(1, 17):
                t = math.pi * i / 16
                bottom.append((x0 + (x1 - x0) * (1 - math.cos(t)) / 2, 0.08 * math.sin(t)))
        if cute:
            bottom = [(-0.55 + 1.1 * i / 20, 0.0) for i in range(1, 20)]
        canopy = [(x, y + 0.12) for x, y in can + bottom]
        handle = stroke([(0, 0.14), (0, -0.38)] + [(0.1 - 0.1 * math.cos(math.pi * i / 10), -0.38 - 0.1 * math.sin(math.pi * i / 10)) for i in range(1, 11)], 0.09)
        return ([canopy], [handle]) if cute else ([canopy, handle], [])
    if name == "camera":
        body = rrect(1.02, 0.66, 0.16, 0, -0.06)
        hole = circle(0.24, 96, 0.02, -0.08)[::-1]
        dot = circle(0.05, 32, 0.36, 0.14)[::-1]
        bump = rrect(0.26, 0.12, 0.05, -0.28, 0.35)
        return [body, hole, dot, bump], [circle(0.15, 96, 0.02, -0.08)]
    if name == "leaf":
        up = [(0.58 - 1.16 * i / 64, 0.34 * (1 - ((0.58 - 1.16 * i / 64) / 0.58) ** 2)) for i in range(65)]
        dn = [(-0.58 + 1.16 * i / 64, -0.34 * (1 - ((-0.58 + 1.16 * i / 64) / 0.58) ** 2)) for i in range(1, 64)]
        up = chaikin(up + dn, 1)
        dn = []
        rot = math.radians(40)
        R = lambda p: [(x * math.cos(rot) - y * math.sin(rot), x * math.sin(rot) + y * math.cos(rot)) for x, y in p]
        main = [R(up + dn)]
        if not cute:
            main.append(R(stroke([(-0.5, 0), (-0.72, -0.08)], 0.08)))

        return main, []
    if name == "snow":
        L = [circle(0.1)]
        for k in range(6):
            t = math.pi / 2 + 2 * math.pi * k / 6
            c, s_ = math.cos(t), math.sin(t)
            L.append(stroke([(0.17 * c, 0.17 * s_), (0.52 * c, 0.52 * s_)], 0.09))
        return L, []
    if name == "heart":
        pts = []
        for i in range(48):
            t = 2 * math.pi * i / 48
            x = 16 * math.sin(t) ** 3
            y = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
            pts.append((x / 30, y / 30 + 0.05))
        return [chaikin(pts, 3)], []
    return [], []


def curve_obj(name, loops, depth, bevel, z, mat, res=6):
    cd = bpy.data.curves.new(name, "CURVE")
    cd.dimensions = "2D"
    cd.fill_mode = "BOTH"
    cd.extrude = depth
    cd.bevel_depth = bevel
    cd.bevel_resolution = res
    cd.resolution_u = 2
    for loop in loops:
        sp = cd.splines.new("POLY")
        sp.points.add(len(loop) - 1)
        for p, (x, y) in zip(sp.points, loop):
            p.co = (x, y, 0, 1)
        sp.use_cyclic_u = True
    o = bpy.data.objects.new(name, cd)
    sc.collection.objects.link(o)
    o.location.z = z
    o.data.materials.append(mat)
    o.parent = ROOT
    return o


def text_obj(txt, size, z, depth, bevel, mat, dy=0):
    cd = bpy.data.curves.new("t", "FONT")
    cd.body = txt
    cd.align_x = "CENTER"; cd.align_y = "CENTER"
    cd.size = size
    cd.extrude = depth
    cd.bevel_depth = bevel
    cd.bevel_resolution = 4
    f = glob.glob("/System/Library/Fonts/SFNSRounded.ttf") or glob.glob("/System/Library/Fonts/Supplemental/Arial Rounded Bold.ttf")
    if f:
        try:
            cd.font = bpy.data.fonts.load(f[0])
        except Exception:
            pass
    o = bpy.data.objects.new("t", cd)
    sc.collection.objects.link(o)
    o.location = (0, dy, z)
    o.data.materials.append(mat)
    o.parent = ROOT
    return o


def M(name, col, metal=0.0, rough=0.3, coat=0.0, sss=0.0, emit=None):
    m = bpy.data.materials.new(name)
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = lin(col)
    b.inputs["Metallic"].default_value = metal
    b.inputs["Roughness"].default_value = rough
    b.inputs["Coat Weight"].default_value = coat
    b.inputs["Coat Roughness"].default_value = 0.05
    b.inputs["Subsurface Weight"].default_value = sss
    b.inputs["Subsurface Scale"].default_value = 0.03
    return m


ROOT = bpy.data.objects.new("root", None)
sc.collection.objects.link(ROOT)

# 팔레트: metal, field, icon
PALS = {
    "gold": ("#E6A21C", "#2B3A8C", None),
    "silver": ("#D9DEE6", "#1E5FA8", None),
    "bronze": ("#C98652", "#7A3B2E", None),
    "lav": ("#A893F7", "#3B2A86", None),
    "rose": ("#E8A0A8", "#7D2E4A", None),
    "mint": ("#9FD8C2", "#1F6B5A", None),
}
CUTEPAL = {  # base, icon, accent
    "sky": ("#BFE2FF", "#5AAEF2", "#2F86D6"),
    "lemon": ("#FFE08A", "#FFB84D", "#FF8A3D"),
    "peach": ("#FFD3C2", "#FF7A6B", "#FFB199"),
    "night": ("#4A4FA8", "#FFD45C", "#FFE89A"),
    "leaf": ("#CDEFC1", "#5DBE6E", "#8FD88F"),
    "lilac": ("#E4DAFF", "#9B7BF0", "#C7B4FF"),
    "pink": ("#FFD6E3", "#FF6F9A", "#FF9DB8"),
}

main, over = icon_loops(ICON, CUTE)
loops = main + over
if not CUTE:
    metal_hex, field_hex, _ = PALS[PAL]
    MET = M("metal", metal_hex, metal=1.0, rough=0.24)
    MET2 = M("metal2", metal_hex, metal=1.0, rough=0.35)
    ENA = M("enamel", field_hex, rough=0.55)
    ENA.node_tree.nodes["Principled BSDF"].inputs["Specular IOR Level"].default_value = 0.15
    RAY = M("ray", field_hex, rough=0.5)
    nodes = RAY.node_tree.nodes["Principled BSDF"]
    nodes.inputs["Base Color"].default_value = tuple(min(1, c * 1.18) for c in lin(field_hex)[:3]) + (1,)
    # 헤어라인 금속결
    def brushed(m, scale_=900.0, amt=0.06):
        nt_ = m.node_tree; b_ = nt_.nodes["Principled BSDF"]
        tc = nt_.nodes.new("ShaderNodeTexCoord"); mp = nt_.nodes.new("ShaderNodeMapping")
        mp.inputs["Scale"].default_value = (1.0, scale_, 1.0)
        nz = nt_.nodes.new("ShaderNodeTexNoise"); nz.inputs["Scale"].default_value = 3.0; nz.inputs["Detail"].default_value = 8
        bp = nt_.nodes.new("ShaderNodeBump"); bp.inputs["Strength"].default_value = amt
        nt_.links.new(tc.outputs["Object"], mp.inputs[0]); nt_.links.new(mp.outputs[0], nz.inputs[0])
        nt_.links.new(nz.outputs[0], bp.inputs["Height"]); nt_.links.new(bp.outputs[0], b_.inputs["Normal"])
    brushed(MET2, 600.0, 0.05)
    DARK = M("dark", field_hex, rough=0.6)
    DARK.node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = tuple(c * 0.45 for c in lin(field_hex)[:3]) + (1,)
    curve_obj("base", [shape_loop(SHAPE, 1.0)], 0.09, 0.035, 0, MET2)
    curve_obj("rim", [shape_loop(SHAPE, 1.0), shape_loop(SHAPE, 0.84)[::-1]], 0.04, 0.03, 0.17, MET)
    curve_obj("field", [shape_loop(SHAPE, 0.86)], 0.02, 0.0, 0.14, ENA)
    # 안쪽 그늘 띠와 가는 돋을 선
    curve_obj("inner", [shape_loop(SHAPE, 0.845), shape_loop(SHAPE, 0.8)[::-1]], 0.004, 0.0, 0.162, DARK)
    curve_obj("line", [shape_loop(SHAPE, 0.72), shape_loop(SHAPE, 0.70)[::-1]], 0.006, 0.004, 0.165, MET, res=2)
    # 테두리 구슬
    ring = shape_loop(SHAPE, 0.92)
    per = [0.0]
    for a_, b2 in zip(ring, ring[1:] + ring[:1]):
        per.append(per[-1] + math.dist(a_, b2))
    n_b = 34
    bpy.ops.mesh.primitive_uv_sphere_add(radius=0.032, segments=16, ring_count=8)
    proto = bpy.context.active_object; bpy.ops.object.shade_smooth(); proto.data.materials.append(MET)
    j = 0
    for k in range(n_b):
        tgt = per[-1] * k / n_b
        while per[j + 1] < tgt:
            j += 1
        a_, b2 = ring[j], ring[(j + 1) % len(ring)]
        f_ = (tgt - per[j]) / max(1e-6, per[j + 1] - per[j])
        o_ = proto if k == 0 else proto.copy()
        if k:
            sc.collection.objects.link(o_)
        o_.location = (a_[0] + (b2[0] - a_[0]) * f_, a_[1] + (b2[1] - a_[1]) * f_, 0.245)
        o_.parent = ROOT
    if loops:
        curve_obj("icon", [scale(l, 0.95) for l in loops], 0.035, 0.022, 0.21, MET, res=4)
    if TEXT and not loops:
        text_obj(TEXT, 0.62 if len(TEXT) < 3 else 0.5, 0.21, 0.035, 0.02, MET, dy=-0.02)
    elif TEXT:
        # 아래 리본에 숫자
        rw, rh = 0.66 + 0.14 * len(TEXT), 0.38
        rib = rrect(rw, rh, 0.13, 0, -0.92)
        curve_obj("ribbon", [rib], 0.05, 0.025, 0.24, MET2)
        curve_obj("ribbon_in", [rrect(rw - 0.1, rh - 0.1, 0.08, 0, -0.92)], 0.01, 0.0, 0.33, ENA)
        text_obj(TEXT, 0.27, 0.345, 0.025, 0.01, MET, dy=-0.93)
else:
    base_hex, icon_hex, acc_hex = CUTEPAL[PAL]
    WHITE = M("white", "#FFFFFF", rough=0.35, sss=0.1)
    BASE = M("base", base_hex, rough=0.32, coat=0.4, sss=0.1)
    ICO = M("ico", icon_hex, rough=0.28, coat=0.6, sss=0.1)
    ACC = M("acc", acc_hex, rough=0.3, coat=0.5, sss=0.1)
    INK = M("ink", "#231F2E", rough=0.1, coat=1.0)
    PINK = M("pink", "#FF8FAA", rough=0.5)
    curve_obj("border", [shape_loop(SHAPE, 1.0)], 0.04, 0.05, 0, WHITE)
    curve_obj("base", [shape_loop(SHAPE, 0.88)], 0.03, 0.09, 0.06, BASE, res=8)
    if main:
        curve_obj("icon", main, 0.04, 0.08, 0.2, ICO, res=8)
    if over:
        curve_obj("icon2", over, 0.03, 0.05, 0.27, ACC, res=6)
    if TEXT:
        text_obj(TEXT, 0.55, 0.22, 0.05, 0.05, M("num", "#FF9A1F", rough=0.28, coat=0.6), dy=-0.02)
    # 얼굴
    FACE = {"moon": (-0.18, -0.02, 0.14), "sun": (0, 0, 0.11), "flame": (0, -0.12, 0.13), "drop": (0, -0.1, 0.13),
            "heart": (0, 0.02, 0.13), "leaf": (-0.05, 0.0, 0.1), "umbrella": (0, 0.28, 0.12), "snow": (0, 0.0, 0.08),
            "camera": None, "book": None, "pen": None}
    f = FACE.get(ICON)
    if f:
        fx, fy, g = f
        for s in (-1, 1):
            bpy.ops.mesh.primitive_uv_sphere_add(radius=0.048, location=(fx + s * g, fy + 0.02, 0.36))
            e = bpy.context.active_object; e.scale = (1, 1.25, 0.6); bpy.ops.object.shade_smooth()
            e.data.materials.append(INK); e.parent = ROOT
            bpy.ops.mesh.primitive_uv_sphere_add(radius=0.04, location=(fx + s * (g + 0.07), fy - 0.06, 0.34))
            b_ = bpy.context.active_object; b_.scale = (1.3, 0.8, 0.3); bpy.ops.object.shade_smooth()
            b_.data.materials.append(PINK); b_.parent = ROOT
        cd = bpy.data.curves.new("m", "CURVE"); cd.dimensions = "3D"; cd.bevel_depth = 0.012; cd.use_fill_caps = True
        sp = cd.splines.new("BEZIER"); sp.bezier_points.add(1)
        p0, p1 = sp.bezier_points
        p0.co = (fx - 0.04, fy - 0.05, 0.36); p1.co = (fx + 0.04, fy - 0.05, 0.36)
        p0.handle_right = (fx - 0.02, fy - 0.1, 0.36); p0.handle_left = p0.co
        p1.handle_left = (fx + 0.02, fy - 0.1, 0.36); p1.handle_right = p1.co
        mo = bpy.data.objects.new("m", cd); sc.collection.objects.link(mo); mo.data.materials.append(INK); mo.parent = ROOT

# 세우기
ROOT.rotation_euler = (math.radians(90 - 12), 0, math.radians(-16 if not CUTE else -8))
ROOT.location = (0, 0, 1.15)

# 세계와 조명
w = bpy.data.worlds.new("w"); sc.world = w
nt = w.node_tree
env = nt.nodes.new("ShaderNodeTexEnvironment")
env.image = bpy.data.images.load(glob.glob("/Applications/Blender.app/Contents/Resources/*/datafiles/studiolights/world/studio.exr")[0])
nt.links.new(env.outputs[0], nt.nodes["Background"].inputs[0])
nt.nodes["Background"].inputs[1].default_value = 0.9 if not CUTE else 1.1


def area(loc, size, power, col="#FFFFFF"):
    ld = bpy.data.lights.new("l", "AREA"); ld.size = size; ld.energy = power; ld.color = lin(col)[:3]
    o = bpy.data.objects.new("l", ld); sc.collection.objects.link(o); o.location = loc
    o.rotation_euler = (Vector((0, 0, 1.1)) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()


area((-3, -5, 4.5), 3, 500, "#FFF4E6")
area((4, -3, 2), 4, 220, "#E8EEFF")
area((0, 3, 4), 3, 300)


cd = bpy.data.cameras.new("c"); cd.lens = 170
cam = bpy.data.objects.new("c", cd); sc.collection.objects.link(cam)
cam.location = (0, -15, 1.35)
cam.rotation_euler = (Vector((0, 0, 1.12)) - cam.location).to_track_quat("-Z", "Y").to_euler()
sc.camera = cam

sc.render.engine = "CYCLES"; sc.cycles.samples = 192; sc.cycles.use_denoising = True
sc.render.film_transparent = True
sc.render.resolution_x = sc.render.resolution_y = 640
sc.view_settings.view_transform = "Standard" if CUTE else "AgX"
if not CUTE:
    sc.view_settings.look = "AgX - Medium High Contrast"
else:
    sc.view_settings.exposure = -0.35
sc.render.image_settings.color_mode = "RGBA"
sc.render.filepath = OUT
bpy.ops.render.render(write_still=True)
