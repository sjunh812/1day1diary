# 애플 어워드풍 배지 v2: 얇은 몸체, 등급별 모양·금속, Phosphor 아이콘
# blender -b -P apple2.py -- out tier icon face num(or -) [spin_frames] [px]
import bpy, sys, math, glob, os
from mathutils import Vector

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import svgpath

argv = sys.argv[sys.argv.index("--") + 1:]
KW = dict(x.split("=", 1) for x in argv if "=" in x)
a = [x for x in argv if "=" not in x]
OUT, TIER, ICON, FACE = a[0], int(a[1]), a[2], a[3]
NUM = a[4] if len(a) > 4 and a[4] != "-" else ""
SPIN = int(a[5]) if len(a) > 5 else 0
PX = int(KW.get("px", a[6] if len(a) > 6 else 960))
ICONS = os.path.join(HERE, "phosphor")

bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
src = open(os.path.join(HERE, "badge.py")).read()
exec(src[src.index("def lin"):src.index("def stroke")])

ROOT = bpy.data.objects.new("root", None)
sc.collection.objects.link(ROOT)


def curve_obj(loops, depth, bevel, z, mat, res=6):
    cd = bpy.data.curves.new("c", "CURVE")
    cd.dimensions = "2D"; cd.fill_mode = "BOTH"
    cd.extrude = depth; cd.bevel_depth = bevel; cd.bevel_resolution = res; cd.resolution_u = 2
    for loop in loops:
        sp = cd.splines.new("POLY"); sp.points.add(len(loop) - 1)
        for p, (x, y) in zip(sp.points, loop):
            p.co = (x, y, 0, 1)
        sp.use_cyclic_u = True
    o = bpy.data.objects.new("c", cd); sc.collection.objects.link(o)
    o.location.z = z; o.data.materials.append(mat); o.parent = ROOT
    return o


def text_obj(txt, size, z, depth, bevel, mat, dy=0, back=False):
    cd = bpy.data.curves.new("t", "FONT")
    cd.body = txt; cd.align_x = "CENTER"; cd.align_y = "CENTER"; cd.size = size
    cd.extrude = depth; cd.bevel_depth = bevel; cd.bevel_resolution = 6
    f = glob.glob("/System/Library/Fonts/SFNSRounded.ttf")
    if f:
        cd.font = bpy.data.fonts.load(f[0])
    cd.space_character = 0.94
    o = bpy.data.objects.new("t", cd); sc.collection.objects.link(o)
    o.location = (0, dy, z); o.data.materials.append(mat); o.parent = ROOT
    if back:
        o.rotation_euler = (0, math.pi, 0)
    return o


def M(col, metal=0.0, rough=0.3, coat=0.0):
    m = bpy.data.materials.new("m")
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = lin(col)
    b.inputs["Metallic"].default_value = metal
    b.inputs["Roughness"].default_value = rough
    b.inputs["Coat Weight"].default_value = coat
    b.inputs["Coat Roughness"].default_value = 0.08
    return m


def brushed(m, amt):
    nt = m.node_tree; b = nt.nodes["Principled BSDF"]
    tc = nt.nodes.new("ShaderNodeTexCoord")
    vm = nt.nodes.new("ShaderNodeVectorMath"); vm.operation = "LENGTH"
    cx = nt.nodes.new("ShaderNodeCombineXYZ")
    nz = nt.nodes.new("ShaderNodeTexNoise"); nz.inputs["Scale"].default_value = 300; nz.inputs["Detail"].default_value = 3
    nt.links.new(tc.outputs["Object"], vm.inputs[0]); nt.links.new(vm.outputs["Value"], cx.inputs[0])
    nt.links.new(cx.outputs[0], nz.inputs[0])
    bp = nt.nodes.new("ShaderNodeBump"); bp.inputs["Strength"].default_value = amt
    nt.links.new(nz.outputs[0], bp.inputs["Height"]); nt.links.new(bp.outputs[0], b.inputs["Normal"])


def prism(m):
    t_ = m.node_tree; b_ = t_.nodes["Principled BSDF"]
    lw = t_.nodes.new("ShaderNodeLayerWeight"); lw.inputs["Blend"].default_value = 0.5
    tc_ = t_.nodes.new("ShaderNodeTexCoord"); sx = t_.nodes.new("ShaderNodeSeparateXYZ")
    ad = t_.nodes.new("ShaderNodeMath"); ad.operation = "ADD"
    ad2 = t_.nodes.new("ShaderNodeMath"); ad2.operation = "ADD"
    mu = t_.nodes.new("ShaderNodeMath"); mu.operation = "MULTIPLY"; mu.inputs[1].default_value = 0.45
    mu2 = t_.nodes.new("ShaderNodeMath"); mu2.operation = "MULTIPLY"; mu2.inputs[1].default_value = 0.3
    t_.links.new(tc_.outputs["Object"], sx.inputs[0])
    t_.links.new(sx.outputs["X"], mu.inputs[0]); t_.links.new(sx.outputs["Y"], mu2.inputs[0])
    t_.links.new(lw.outputs["Facing"], ad.inputs[0]); t_.links.new(mu.outputs[0], ad.inputs[1])
    t_.links.new(ad.outputs[0], ad2.inputs[0]); t_.links.new(mu2.outputs[0], ad2.inputs[1])
    fr = t_.nodes.new("ShaderNodeMath"); fr.operation = "FRACT"; t_.links.new(ad2.outputs[0], fr.inputs[0])
    r_ = t_.nodes.new("ShaderNodeValToRGB"); el = r_.color_ramp.elements
    cols = ["#FFC2DA", "#FFE7A8", "#B9F3CF", "#A9DCFF", "#D2C0FF", "#FFC2DA"]
    el[0].color = lin(cols[0]); el[1].position = 1.0; el[1].color = lin(cols[-1])
    for k_, c_ in enumerate(cols[1:-1], 1):
        e_ = el.new(k_ / 5); e_.color = lin(c_)
    t_.links.new(fr.outputs[0], r_.inputs["Fac"]); t_.links.new(r_.outputs["Color"], b_.inputs["Base Color"])


def enamel(top, bot, rough, coat):
    m = M(top, rough=rough, coat=coat)
    nt = m.node_tree; b = nt.nodes["Principled BSDF"]
    tc = nt.nodes.new("ShaderNodeTexCoord"); sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].color = lin(bot); ramp.color_ramp.elements[1].color = lin(top)
    mm = nt.nodes.new("ShaderNodeMapRange"); mm.inputs["From Min"].default_value = -0.8; mm.inputs["From Max"].default_value = 0.8
    nt.links.new(tc.outputs["Object"], sep.inputs[0]); nt.links.new(sep.outputs["Y"], mm.inputs["Value"])
    nt.links.new(mm.outputs["Result"], ramp.inputs["Fac"]); nt.links.new(ramp.outputs["Color"], b.inputs["Base Color"])
    return m


def mix(h1, h2, t):
    c1 = [int(h1[i:i + 2], 16) for i in (1, 3, 5)]; c2 = [int(h2[i:i + 2], 16) for i in (1, 3, 5)]
    return "#" + "".join("%02X" % round(x + (y - x) * t) for x, y in zip(c1, c2))


# 등급: 금속, 거칠기, 에나멜 채도(회색 섞기), 모양
TIERS = {
    1: dict(metal="#9A7B66", rough=0.4, dull=0.12, shape="circle", ring=False, plate=None, coat=0.0),   # 브론즈: 은은한 갈색빛 구리, 에나멜은 거의 그대로
    2: dict(metal="#CDD3DC", rough=0.24, dull=0.15, shape="circle", ring=True, plate=None, coat=0.2),     # 실버: 밝은 은, 안쪽 고리
    3: dict(metal="#CDAE6C", rough=0.14, dull=0.0, shape="seal12", ring=True, plate=None, coat=0.35),    # 골드: 노란기를 뺀 부드러운 금
    4: dict(metal="#A8DCD6", rough=0.08, dull=0.0, shape="circle", ring=True, plate="rosette", coat=0.5),  # 플래티넘: 꽃잎 판 위 동전
    5: dict(metal="prism", rough=0.06, dull=0.0, shape="circle", ring=True, plate="burst", coat=0.6),     # 무지갯빛: 빛살 판 위 동전
}
FACES = {
    "orange": ("#FF8A47", "#D8301E"), "indigo": ("#7477FF", "#2B2290"), "blue": ("#4E93FF", "#2340CF"),
    "green": ("#43DE8C", "#0C946A"), "pink": ("#FF80AE", "#D42D69"), "teal": ("#3FD6E2", "#1374B6"),
    "purple": ("#B57BFF", "#6A2FD6"), "red": ("#FF6B6B", "#C51D3A"), "gold": ("#FFD25E", "#F08A12"),
    "sky": ("#7CC8FF", "#2F7FE0"), "night": ("#5A5FC8", "#1C1E5A"), "rose": ("#FFB0C4", "#E0577D"), "amber": ("#FFC857", "#E8871E"),
    "slate": ("#7D8494", "#3E434F"), "leafy": ("#9BE06A", "#3C9A3A"), "snow": ("#8EC8FF", "#3367CC"), "brown": ("#E8A060", "#A8541E"),
    "xmas": ("#3FBF7F", "#0E6B48"), "autumn": ("#FF9E4A", "#C93A1C"), "dawn": ("#4A9FEA", "#F07A55"), "coral": ("#FF9B85", "#DD4B66"), "forest": ("#5ED39A", "#1E8A5E"),
}
# 앱 색(라벤더·파스텔 기분 색)에 맞춘 에나멜: 위는 맑게, 아래는 너무 진하지 않게
APP = {
    "orange": ("#FFB38A", "#E5674A"), "indigo": ("#A3A2FF", "#4B45B8"), "blue": ("#8DB6FF", "#4466D6"),
    "green": ("#8FE3B4", "#2FA477"), "pink": ("#FFA6C6", "#D9548A"), "teal": ("#8EE0E3", "#2D96B0"),
    "purple": ("#CBA6FF", "#7C4FDB"), "red": ("#FF9C9C", "#D9475B"), "gold": ("#FFE08A", "#F0A23A"),
    "sky": ("#A6D6FF", "#4D8FE0"), "night": ("#8E92E6", "#3A3C8C"), "rose": ("#FFC2D2", "#E07592"), "amber": ("#FFD98A", "#E99A3A"),
    "slate": ("#9AA0AE", "#4A505E"), "leafy": ("#B8E68E", "#5AAE4E"), "snow": ("#B0D8FF", "#5584D6"), "brown": ("#EFBA8A", "#B86A3A"),
    "xmas": ("#7FD3A6", "#2F8A62"), "autumn": ("#FFB57A", "#D25C3A"), "dawn": ("#7DB8F0", "#F09070"), "coral": ("#FFB4A3", "#E0687A"), "forest": ("#8EDDB6", "#33966C"),
}
FACES.update({"m_midnight": ("#4B4FB0", "#16183F"), "m_opal": ("#F6D6FF", "#8FDCE6"), "m_dusk": ("#FFB8D9", "#5B3FB8"), "m_ink": ("#5A5F7A", "#1B1D2A")})
if KW.get("pal") == "app": FACES.update(APP)
T = dict(TIERS[TIER])
if "shape" in KW: T["shape"] = KW["shape"]
if "metal" in KW: T["metal"] = KW["metal"]
if "plate" in KW: T["plate"] = None if KW["plate"] == "none" else KW["plate"]
if "ring" in KW: T["ring"] = KW["ring"] == "1"
if "rough" in KW: T["rough"] = float(KW["rough"])
TONE = KW.get("tone", "now")
SOFT = TONE != "now"


def seal(n, amp, s=1.0):
    return [(s * (1 + amp * math.cos(n * t)) / (1 + amp) * math.cos(t), s * (1 + amp * math.cos(n * t)) / (1 + amp) * math.sin(t))
            for t in [2 * math.pi * i / 720 for i in range(720)]]


def burst(n, s=1.0):
    pts = []
    for i in range(2 * n):
        r = s if i % 2 == 0 else s * 0.8
        t = math.radians(90 + 180 / n * i)
        pts.append((r * math.cos(t), r * math.sin(t)))
    return rpoly(pts, 0.05, 6)


def outline(s):
    sh = T["shape"]
    if sh == "circle":
        return circle(s, 256)
    if sh == "seal12":
        return seal(12, 0.035, s)
    if sh == "octagon":
        return scale(rpoly(poly(8, 1.04, 22.5), 0.16, 8), s)
    if sh == "diamond":
        return scale(rpoly(poly(4, 1.16, 90), 0.26, 10), s)
    return shape_loop(sh, s)


if T["metal"] == "prism":
    base_hex = "#ECEEF4"
else:
    base_hex = T["metal"]
GOLD = T["metal"] == "#CDAE6C"
if TONE == "matte2" and T["metal"] != "prism":
    # 금은 그대로 무광, 은·동은 하얗게 날지 않게 한 톤 깊게
    base_hex = mix(base_hex, "#8A8F9C", 0.4) if base_hex.upper() == "#CDD3DC" else mix(base_hex, "#9A5A44", 0.4) if base_hex.upper() == "#E8A08A" else base_hex
elif SOFT and T["metal"] != "prism":
    base_hex = mix(base_hex, "#ECE8F2", 0.4 if TONE == "pastel" else 0.22)  # 금속 채도 낮춤
if TONE.startswith("matte"):
    T["rough"] = max(T["rough"], 0.42 if (TONE == "matte" or GOLD) else 0.34); T["coat"] = 0.0
elif SOFT:
    T["rough"] = max(T["rough"], 0.2); T["coat"] = min(T["coat"], 0.2)
MET = M(base_hex, metal=1.0, rough=T["rough"])
MET2 = M(base_hex, metal=1.0, rough=T["rough"] + 0.1)
brushed(MET2, 0.035)
# 아이콘은 테 금속과 상관없이 은빛: 동·금 테에서 아이콘이 바탕에 묻혔다
ICO = M(mix("#CDD3DC", "#8A8F9C", 0.4) if TONE == "matte2" else "#CDD3DC", metal=1.0, rough=T["rough"]) if KW.get("ico") != "metal" else MET
if T["metal"] == "prism":
    prism(MET); prism(MET2)
top, bot = FACES[FACE]
g = "#8A8580"
if SOFT:
    k_ = 0.45 if TONE == "pastel" else 0.3
    if KW.get("pal") == "app":
        top, bot = mix(top, "#F6F3FB", 0.12), mix(bot, "#6E56CF", 0.12)  # 회색 대신 브랜드 라벤더로 살짝 묶음
    else:
        top, bot = mix(top, "#F6F3FB", k_), mix(bot, "#8C87A6", k_)  # 파스텔 쪽으로
ENA = enamel(mix(top, g, T["dull"]), mix(bot, g, T["dull"]), 0.45 - 0.05 * TIER if not TONE.startswith("matte") else 0.5, T["coat"])

# 몸체 (앞뒤로 0.045씩)
H = 0.045
curve_obj([outline(1.0)], H, 0.03, 0, MET2)
PLATES = []
if T["plate"] == "rosette":
    PLATES.append(curve_obj([seal(16, 0.06, 1.24)], H * 0.6, 0.02, -0.01, MET2))
elif T["plate"] == "burst":
    PLATES.append(curve_obj([burst(16, 1.3)], H * 0.6, 0.018, -0.01, MET2))
zf = H + 0.03  # 앞면
curve_obj([outline(1.0), outline(0.84)[::-1]], 0.012, 0.022, zf + 0.012, MET)
QUAD = KW.get("quad") == "1"
if QUAD:
    # 사계절: 마름모 넷이 모여 큰 마름모. 위 봄, 오른쪽 여름, 아래 가을, 왼쪽 겨울
    face = "#E9EBF2"
    curve_obj([outline(0.87)], 0.004, 0.0, zf - 0.004, enamel("#F4F5F9", "#D9DCE6", 0.3, 0.3))
    tile = rpoly(poly(4, 1.16, 90), 0.3, 10)
    c = 0.87 * 1.16 / 2 * 0.98
    for (dx, dy), face_name, icn in [((0, c), "pink", "flower-tulip"), ((c, 0), "teal", "sun"),
                                     ((0, -c), "autumn", "maple"), ((-c, 0), "blue", "tree-evergreen")]:
        t1, b1 = FACES[face_name]
        curve_obj([scale(tile, 0.405, dx, dy)], 0.008, 0.004, zf + 0.002, enamel(t1, b1, 0.3, 0.4))
        ic4 = svgpath.icon(icn, os.path.join(HERE, "icons") if os.path.exists(os.path.join(HERE, "icons", icn + "-fill.svg")) else ICONS)
        curve_obj([scale(l, 0.2, dx, dy) for l in ic4], 0.012, 0.01, zf + 0.012, MET, res=5)
else:
    curve_obj([outline(0.87)], 0.008, 0.0, zf, ENA)
if T["ring"]:
    curve_obj([outline(0.77), outline(0.75)[::-1]], 0.002, 0.005, zf + 0.012, MET, res=3)

def _icon(n):
    return svgpath.icon(n, os.path.join(HERE, "icons") if os.path.exists(os.path.join(HERE, "icons", n + "-fill.svg")) else ICONS)
if QUAD or ICON == "none":
    ic = []
elif "+" in ICON:
    # 두 아이콘을 나란히(예: sun+moon)
    a_, b_ = ICON.split("+")
    ic = [[(x * 0.62 - 0.4, y * 0.62 + 0.0) for x, y in l] for l in _icon(a_)] + [[(x * 0.62 + 0.4, y * 0.62 - 0.0) for x, y in l] for l in _icon(b_)]
else:
    ic = _icon(ICON)
if QUAD:
    pass
elif NUM:
    if KW.get("numbig") == "1":
        # 숫자가 주인공: 아이콘은 작게 위로, 숫자는 굵고 크게
        oy = float(KW.get("numdy", -0.1))  # 아이콘·숫자 묶음을 면 가운데로
        if ic:
            curve_obj([scale(l, 0.3, 0, 0.34 + oy) for l in ic], 0.014, 0.012, zf + 0.016, ICO, res=5)
            text_obj(NUM, 0.62 if len(NUM) < 3 else 0.5, zf + 0.012, 0.014, 0.02, ICO, dy=-0.16 + oy)
        else:
            text_obj(NUM, 0.66 if len(NUM) < 4 else 0.54 if len(NUM) < 6 else 0.46 if len(NUM) < 8 else 0.4, zf + 0.012, 0.014, 0.02, ICO, dy=float(KW.get("tdy", 0.0)))
    else:
        curve_obj([scale(l, 0.42, 0, 0.2) for l in ic], 0.014, 0.012, zf + 0.016, ICO, res=5)
        text_obj(NUM, 0.36 if len(NUM) < 3 else 0.3, zf + 0.012, 0.012, 0.01, ICO, dy=-0.36)
else:
    ISZ = {"circle": 0.52, "seal12": 0.5, "rosette": 0.48, "hex": 0.48, "octagon": 0.5, "squircle": 0.5, "diamond": 0.46, "shield": 0.44}
    IDY = {"shield": 0.07}
    loops = [scale(l, float(KW.get("isz", ISZ.get(T["shape"], 0.5))), 0, IDY.get(T["shape"], 0)) for l in ic]
    if KW.get("split") == "1":
        # 겹치는 조각이 구멍으로 빠지지 않게 바깥 고리마다 따로(안쪽 구멍은 바깥 고리와 함께)
        def _inside(pt, poly):
            x, y = pt; c = False
            for i in range(len(poly)):
                (x1, y1), (x2, y2) = poly[i], poly[i - 1]
                if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1: c = not c
            return c
        groups = []
        for l in loops:
            host = next((g for g in groups if all(_inside(pt, g[0]) for pt in l[::max(1, len(l) // 8)])), None)
            (host.append(l) if host else groups.append([l]))
        zs = float(KW.get("zstep", 0))
        zm = [float(v) for v in KW["zmap"].split(",")] if KW.get("zmap") else None
        for gi, g in enumerate(groups): curve_obj(g, 0.016, 0.014, zf + 0.018 + (zm[gi] if zm else gi) * zs, ICO, res=5)
    else:
        curve_obj(loops, 0.016, 0.014, zf + 0.018, ICO, res=5)

# 판 위 방패: 위가 넓어 테두리 상자 가운데보다 무게중심이 위. 두 가운데의 중간을 판 가운데에 맞추고
# 뾰족한 끝이 판 끝에 닿지 않게 조금 줄임
if PLATES and T["shape"] == "shield":
    _pts = outline(1.0)
    _a = _cy = 0.0
    for (x1, y1), (x2, y2) in zip(_pts, _pts[1:] + _pts[:1]):
        _c = x1 * y2 - x2 * y1; _a += _c; _cy += (y1 + y2) * _c
    _cy /= 3 * _a
    _ys = [y for _, y in _pts]
    _mid = ((max(_ys) + min(_ys)) / 2 + _cy) / 2
    for o in [o for o in ROOT.children if o not in PLATES]:
        o.scale = (0.94, 0.94, 1.0)
        o.location.y = (o.location.y - _mid) * 0.94

# 뒷면 새김: 받은 날
# 뒷면 받은 날은 앱이 그림 위에 글자로 얹음(사용자마다 다름)

w = bpy.data.worlds.new("w"); sc.world = w
wn = w.node_tree
gtc = wn.nodes.new("ShaderNodeTexCoord"); gsep = wn.nodes.new("ShaderNodeSeparateXYZ")
gr = wn.nodes.new("ShaderNodeValToRGB")
gr.color_ramp.elements[0].position = 0.35; gr.color_ramp.elements[0].color = lin("#5A5D68" if SOFT else "#30333B")
gr.color_ramp.elements[1].position = 0.72; gr.color_ramp.elements[1].color = lin("#C4C7CF")
gmr = wn.nodes.new("ShaderNodeMapRange"); gmr.inputs["From Min"].default_value = -1; gmr.inputs["From Max"].default_value = 1
wn.links.new(gtc.outputs["Generated"], gsep.inputs[0]); wn.links.new(gsep.outputs["Z"], gmr.inputs["Value"])
wn.links.new(gmr.outputs["Result"], gr.inputs["Fac"]); wn.links.new(gr.outputs["Color"], wn.nodes["Background"].inputs[0])


LK = float(KW.get("lk", 1.0))

def area(loc, size, power, col="#FFFFFF"):
    ld = bpy.data.lights.new("l", "AREA"); ld.size = size; ld.energy = power * LK; ld.color = lin(col)[:3]
    o = bpy.data.objects.new("l", ld); sc.collection.objects.link(o); o.location = loc
    o.rotation_euler = (Vector((0, 0, 1.1)) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()


area((-3, -5, 4.5), 2.5, 520, "#FFF6EA")
area((4, -3, 1.5), 4, 220, "#E6EEFF")
area((0, 3, 4), 3, 260)
area((0, -6, -1), 3, 120)
area((-5, 1, 1), 3, 160)  # 돌 때 옆면이 검게 죽지 않게

cd = bpy.data.cameras.new("c"); cd.lens = 150
cam = bpy.data.objects.new("c", cd); sc.collection.objects.link(cam)
cam.location = (0, -15, 1.5)
cam.rotation_euler = (Vector((0, 0, 1.12)) - cam.location).to_track_quat("-Z", "Y").to_euler()
sc.camera = cam
sc.render.engine = "CYCLES"; sc.cycles.use_denoising = True
prefs = bpy.context.preferences.addons["cycles"].preferences
try:
    prefs.compute_device_type = "METAL"; prefs.get_devices()
    for d in prefs.devices:
        d.use = True
    sc.cycles.device = "GPU"
except Exception:
    pass
sc.render.film_transparent = True
sc.render.resolution_x = sc.render.resolution_y = PX
sc.view_settings.view_transform = "Standard"
sc.view_settings.exposure = float(KW.get("exp", -0.45 if SOFT else -0.55))
sc.render.image_settings.color_mode = "RGBA"
ROOT.location = (0, 0, 1.15)


if SPIN:
    sc.cycles.samples = 48
    for f in range(SPIN):
        th = 2 * math.pi * f / SPIN
        ROOT.rotation_euler = (math.radians(90), 0, th)
        sc.render.filepath = "%s_%03d.png" % (OUT, f)
        bpy.ops.render.render(write_still=True)
else:
    sc.cycles.samples = 128
    back_ = KW.get("side") == "back"
    ROOT.rotation_euler = (math.radians(90 - 8), 0, math.radians(180 + 12 if back_ else -12))
    sc.render.filepath = OUT
    bpy.ops.render.render(write_still=True)
