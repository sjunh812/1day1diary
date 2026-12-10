"""겨울 아이콘(산타 모자 쓴 연필)을 만든다.

같은 도형 정의에서 Android 벡터 아이콘을 res에 쓰고, iOS 앱 아이콘과 Play 512 PNG를 렌더한다.
좌표는 Android 적응형 아이콘과 같은 160 칸이다. 렌더는 크롬 헤드리스, 알파 빼기는 flatten_png.swift.

    python3 -I scripts/icon/make_winter_icon.py                 # 앱 리소스와 스토어 PNG
    python3 -I scripts/icon/make_winter_icon.py --preview DIR   # 확인용 SVG만
"""
import argparse
import subprocess
import tempfile
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "composeApp/src/main/res"
IOS_ICON = ROOT / "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset"
STORE = ROOT / "docs/store"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"


# ---------- 도형 모델 ----------
@dataclass
class Fill:
    color: str
    alpha: float = 1.0


@dataclass
class Grad:
    x1: float
    y1: float
    x2: float
    y2: float
    stops: tuple  # ((위치, 색), ...)


@dataclass
class Path_:
    d: str
    fill: object


@dataclass
class Group:
    children: list
    tx: float = 0.0
    ty: float = 0.0
    rot: float = 0.0
    scale: float = 1.0
    px: float = 0.0
    py: float = 0.0
    clip: str = ""
    name: str = ""


def n(v):
    s = f"{v:.3f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def circle(cx, cy, r):
    return f"M{n(cx - r)} {n(cy)}A{n(r)} {n(r)} 0 1 0 {n(cx + r)} {n(cy)}A{n(r)} {n(r)} 0 1 0 {n(cx - r)} {n(cy)}Z"


def rect(x, y, w, h):
    return f"M{n(x)} {n(y)}H{n(x + w)}V{n(y + h)}H{n(x)}Z"


def rrect(x0, x1, y0, y1, r):
    return (f"M{n(x0)} {n(y0 + r)}A{n(r)} {n(r)} 0 0 1 {n(x0 + r)} {n(y0)}H{n(x1 - r)}"
            f"A{n(r)} {n(r)} 0 0 1 {n(x1)} {n(y0 + r)}V{n(y1 - r)}A{n(r)} {n(r)} 0 0 1 {n(x1 - r)} {n(y1)}"
            f"H{n(x0 + r)}A{n(r)} {n(r)} 0 0 1 {n(x0)} {n(y1 - r)}Z")


# ---------- 팔레트 ----------
LIGHT = {
    "sky": ((0, "#F5F2FF"), (1, "#E4DBFF")),
    "dot": Fill("#FFFFFF", 0.9),
    "hill": "#FFFFFF",
    "lip": "#ECE6FD",
    "shadow": Fill("#6E56CF", 0.14),
    "pencil": ["#F7D9B5", "#4A3F7A", "#E6D8FF", "#CFB0FF", "#B892F5", "#E4E5EB", "#C8CBD3", "#FBC4E4"],
    "red": ("#F27B80", "#E5484D", "#CA3A40"),
    "fur": ("#FFFFFF", "#F4F1FC", "#E9E3F8"),
    "ferruleShade": Fill("#6E56CF", 0.16),
}
DARK = {
    **LIGHT,
    "sky": ((0, "#291F42"), (0.45, "#201C32"), (1, "#17171D")),  # 기존 다크 아이콘 바탕
    "dot": Fill("#FFFFFF", 0.55),
    "hill": "#2A2540",
    "lip": "#3A3456",
    "shadow": Fill("#000000", 0.28),
    "red": ("#EC6A70", "#DC3E44", "#B5323A"),
    "fur": ("#F1EDFA", "#DCD6EC", "#C9C1DE"),
}
# iOS 틴트: 기존 틴트 아이콘의 회색과 같게, 그림자·눈 없이
TINTED = {
    **LIGHT,
    "sky": ((0, "#000000"), (1, "#000000")),
    "dot": None,
    "shadow": None,
    "pencil": ["#BDBDBD", "#5A5A5A", "#FFFFFF", "#E2E2E2", "#C4C4C4", "#9E9E9E", "#7B7B7B", "#D6D6D6"],
    "red": ("#A3A3A3", "#8C8C8C", "#737373"),
    "fur": ("#FFFFFF", "#F0F0F0", "#D9D9D9"),
    "ferruleShade": Fill("#000000", 0.2),
}

# ---------- 연필(A2 그대로) ----------
PENCIL_SHADOW = "M52.2196 113.424L59.3459 92.0452L101.154 50.2375H108.755L115.406 56.8888L115.406 64.4902L73.5985 106.298L52.2196 113.424Z"
PENCIL = [
    (0, "M57.1959 88.5516L71.4485 102.804L50.0695 109.931L57.1959 88.5516Z"),
    (1, "M52.635 102.614L57.3859 107.365L50.0695 109.931L52.635 102.614Z"),
    (2, "M88.5516 57.196L57.1958 88.5518L61.9467 93.3026L93.3024 61.9469L88.5516 57.196Z"),
    (3, "M93.3025 61.9465L61.9468 93.3022L66.6977 98.0531L98.0534 66.6974L93.3025 61.9465Z"),
    (4, "M98.0534 66.6975L66.6976 98.0532L71.4485 102.804L102.804 71.4483L98.0534 66.6975Z"),
    (2, "M61.9467 93.3027C63.2587 91.9908 63.2587 89.8637 61.9467 88.5518C60.6348 87.2399 58.5078 87.2399 57.1959 88.5518C55.884 89.8637 55.884 91.9908 57.1959 93.3027C58.5078 94.6146 60.6348 94.6146 61.9467 93.3027Z"),
    (3, "M66.6976 98.0532C68.0095 96.7413 68.0095 94.6142 66.6976 93.3023C65.3857 91.9904 63.2586 91.9904 61.9467 93.3023C60.6348 94.6142 60.6348 96.7413 61.9467 98.0532C63.2586 99.3651 65.3857 99.3651 66.6976 98.0532Z"),
    (4, "M71.4485 102.804C72.7604 101.492 72.7604 99.3652 71.4485 98.0533C70.1365 96.7414 68.0095 96.7414 66.6976 98.0533C65.3857 99.3652 65.3857 101.492 66.6976 102.804C68.0095 104.116 70.1365 104.116 71.4485 102.804Z"),
    (5, "M96.153 49.5944L88.5516 57.1958L102.804 71.4484L110.406 63.847L96.153 49.5944Z"),
    (6, "M91.0221 54.7252L90.262 55.4854L104.515 69.738L105.275 68.9778L91.0221 54.7252Z"),
    (6, "M94.4428 51.3048L93.6826 52.0649L107.935 66.3176L108.695 65.5574L94.4428 51.3048Z"),
    (7, "M96.1531 49.5942L99.0036 46.7437C100.012 45.7357 101.379 45.1694 102.804 45.1694C104.23 45.1694 105.597 45.7357 106.605 46.7437L113.256 53.3949C114.264 54.4029 114.831 55.7701 114.831 57.1956C114.831 58.6212 114.264 59.9883 113.256 60.9963L110.406 63.8469L96.1531 49.5942Z"),
]
# 지우개와 쇠띠가 만나는 선 가운데. -45도 돌리면 연필 축이 +x
JX, JY = 103.28, 56.72
SHADOW_DX, SHADOW_DY = 2.15, 3.49


def axis(children):
    return Group(children, tx=JX, ty=JY, rot=-45)


def pencil(pal):
    out = []
    if pal["shadow"]:
        out.append(Path_(PENCIL_SHADOW, pal["shadow"]))
    out += [Path_(d, Fill(pal["pencil"][i])) for i, d in PENCIL]
    return out


# ---------- 산타 모자(축 좌표) ----------
CONE = ("M6.4 -10.4C13 -10.7 18.8 -6.6 19.8 0.4C20.4 4.6 19.6 9.6 17.4 13.6"
        "C15.6 12.4 13 11.4 10.2 11C8.8 10.8 7.6 10.6 6.4 10.4Z")
FOLD = ("M19.8 0.4C20.4 4.6 19.6 9.6 17.4 13.6C16.4 12.9 15.2 12.3 14 11.8"
        "C15.2 8.8 15.4 5.2 14.2 2.6C16.4 2.2 18.4 1.4 19.8 0.4Z")
CONE_HI = "M6.4 -10.4C9.7 -10.55 12.8 -9.6 15.2 -7.74C12.2 -7.9 9.2 -7 6.4 -5Z"
TRIM = (-1.0, 7.4, 12.2, 3.8)  # x0, x1, 반폭, 모서리
POM = (17.0, 14.4, 3.7)
SPLIT = 3.36  # 연필 세 면의 경계


def trim_facets(pal):
    x0, x1, hw, r = TRIM
    hi, mid, shade = pal["fur"]
    a = (f"M{n(x0)} {n(-SPLIT)}V{n(-hw + r)}A{n(r)} {n(r)} 0 0 1 {n(x0 + r)} {n(-hw)}H{n(x1 - r)}"
         f"A{n(r)} {n(r)} 0 0 1 {n(x1)} {n(-hw + r)}V{n(-SPLIT)}Z")
    b = rect(x0, -SPLIT, x1 - x0, 2 * SPLIT)
    c = (f"M{n(x0)} {n(SPLIT)}H{n(x1)}V{n(hw - r)}A{n(r)} {n(r)} 0 0 1 {n(x1 - r)} {n(hw)}H{n(x0 + r)}"
         f"A{n(r)} {n(r)} 0 0 1 {n(x0)} {n(hw - r)}Z")
    return [Path_(a, Fill(hi)), Path_(b, Fill(mid)), Path_(c, Fill(shade))]


def trim_outline():
    x0, x1, hw, r = TRIM
    return rrect(x0, x1, -hw, hw, r)


def pom(pal):
    px, py, pr = POM
    hi, _, shade = pal["fur"]
    crescent = (f"M{n(px - pr * 0.25)} {n(py + pr * 0.97)}A{n(pr)} {n(pr)} 0 0 0 {n(px + pr)} {n(py + 0.3)}"
                f"A{n(pr * 1.3)} {n(pr * 1.3)} 0 0 1 {n(px - pr * 0.25)} {n(py + pr * 0.97)}Z")
    return [Path_(circle(px, py, pr), Fill(hi)), Path_(crescent, Fill(shade))]


def hat(pal):
    lt, md, dk = pal["red"]
    out = []
    if pal["shadow"]:
        silhouette = [Path_(d, pal["shadow"]) for d in (CONE, trim_outline(), circle(*POM))]
        out.append(Group([axis(silhouette)], tx=SHADOW_DX, ty=SHADOW_DY))
    out.append(axis([
        Path_(rect(TRIM[0] - 1.1, -10.08, 1.1, 20.16), pal["ferruleShade"]),
        Path_(CONE, Fill(md)), Path_(FOLD, Fill(dk)), Path_(CONE_HI, Fill(lt, 0.9)),
        *trim_facets(pal), *pom(pal),
    ]))
    return out


# ---------- 바탕 ----------
HILL = "M0 160V127.5C26 123.5 52 129 78 127.8C104 126.6 122 116.5 160 114V160Z"
LIP = ("M0 129.1C26 125.1 52 130.6 78 129.4C104 128.2 122 118.1 160 115.6V114"
       "C122 116.5 104 126.6 78 127.8C52 129 26 123.5 0 127.5Z")


@dataclass
class Frame:
    grad: tuple  # 그라데이션 시작·끝(대각선)
    dots: list
    hill_dy: float = 0.0
    fg: dict = field(default_factory=dict)


IOS = Frame((15.11, 144.89), [(35, 39, 2.6), (73, 31, 1.9), (27, 66, 1.8), (131, 77, 2.4), (117, 99, 1.5), (92, 22, 1.4)])
# 적응형: 눈송이는 보이는 72dp 안, 언덕은 원 마스크에서도 보이게 올림
# 모자까지 안전 영역(지름 66dp)에 들게 전경만 0.92배, 왼쪽 아래로 2
ADAPTIVE = Frame((26.67, 133.33), [(46, 52, 2.2), (66, 37, 1.6), (37, 77, 1.6), (124, 84, 2.0), (108, 104, 1.4), (94, 34, 1.3)],
                 hill_dy=-8, fg={"scale": 0.92, "px": 80, "py": 80, "tx": -2, "ty": 2})
LEGACY = Frame((0, 160), IOS.dots)


def background(pal, frame):
    a, b = frame.grad
    out = [Path_(rect(-20, -20, 200, 200), Grad(a, a, b, b, pal["sky"]))]
    if pal["dot"]:
        out += [Path_(circle(x, y, r), pal["dot"]) for x, y, r in frame.dots]
        out.append(Group([Path_(HILL, Fill(pal["hill"])), Path_(LIP, Fill(pal["lip"]))], ty=frame.hill_dy))
    return out


def foreground(pal, frame):
    return [Group(pencil(pal) + hat(pal), **frame.fg)]


def monochrome(frame):
    """Android 13 테마 아이콘: 연필과 모자 사이를 띄운 실루엣."""
    tip, wood, cut = -75.25, -55.09, TRIM[0] - 2.4
    body = f"M{n(tip)} 0L{n(wood)} -10.08H{n(cut)}V10.08H{n(wood)}Z"
    white = Fill("#FFFFFF")
    shapes = [Path_(d, white) for d in (body, trim_outline(), CONE, circle(*POM))]
    return [Group([axis(shapes)], **frame.fg)]


# ---------- SVG ----------
def svg_doc(nodes, view, size):
    defs, uid = [], [0]

    def fill_attr(f):
        if isinstance(f, Grad):
            uid[0] += 1
            gid = f"g{uid[0]}"
            defs.append(f"<linearGradient id='{gid}' gradientUnits='userSpaceOnUse' x1='{n(f.x1)}' y1='{n(f.y1)}' "
                        f"x2='{n(f.x2)}' y2='{n(f.y2)}'>"
                        + "".join(f"<stop offset='{n(o)}' stop-color='{c}'/>" for o, c in f.stops)
                        + "</linearGradient>")
            return f"fill='url(#{gid})'"
        a = f" fill-opacity='{n(f.alpha)}'" if f.alpha < 1 else ""
        return f"fill='{f.color}'{a}"

    def emit(node):
        if isinstance(node, Path_):
            return f"<path d='{node.d}' {fill_attr(node.fill)}/>"
        t = (f"translate({n(node.tx)} {n(node.ty)}) translate({n(node.px)} {n(node.py)}) rotate({n(node.rot)}) "
             f"scale({n(node.scale)}) translate({n(-node.px)} {n(-node.py)})")
        inner = "".join(emit(c) for c in node.children)
        if node.clip:
            uid[0] += 1
            defs.append(f"<clipPath id='c{uid[0]}'><path d='{node.clip}'/></clipPath>")
            inner = f"<g clip-path='url(#c{uid[0]})'>{inner}</g>"
        return f"<g transform='{t}'>{inner}</g>"

    body = "".join(emit(x) for x in nodes)
    return (f"<svg xmlns='http://www.w3.org/2000/svg' width='{size}' height='{size}' viewBox='{view}'>"
            f"<defs>{''.join(defs)}</defs>{body}</svg>")


# ---------- VectorDrawable ----------
def argb(c):
    return "#FF" + c[1:].upper()


def has_grad(nodes):
    return any(isinstance(x.fill, Grad) if isinstance(x, Path_) else has_grad(x.children) for x in nodes)


def vector_doc(nodes, comment, size_dp):
    lines = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- {comment} -->",
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"']
    if has_grad(nodes):
        lines.append('    xmlns:aapt="http://schemas.android.com/aapt"')
    lines += [f'    android:width="{size_dp}dp"', f'    android:height="{size_dp}dp"',
              '    android:viewportWidth="160"', '    android:viewportHeight="160">']

    def emit(node, ind):
        sp = "    " * ind
        if isinstance(node, Path_):
            f = node.fill
            if isinstance(f, Grad):
                lines.append(f'{sp}<path android:pathData="{node.d}">')
                lines.append(f'{sp}    <aapt:attr name="android:fillColor">')
                lines.append(f'{sp}        <gradient')
                lines.append(f'{sp}            android:endX="{n(f.x2)}"')
                lines.append(f'{sp}            android:endY="{n(f.y2)}"')
                lines.append(f'{sp}            android:startX="{n(f.x1)}"')
                lines.append(f'{sp}            android:startY="{n(f.y1)}"')
                lines.append(f'{sp}            android:type="linear">')
                for o, c in f.stops:
                    lines.append(f'{sp}            <item android:color="{argb(c)}" android:offset="{n(o)}" />')
                lines.append(f'{sp}        </gradient>')
                lines.append(f"{sp}    </aapt:attr>")
                lines.append(f"{sp}</path>")
            else:
                alpha = f'\n{sp}    android:fillAlpha="{n(f.alpha)}"' if f.alpha < 1 else ""
                lines.append(f'{sp}<path{alpha}\n{sp}    android:fillColor="{f.color}"\n{sp}    android:pathData="{node.d}" />')
            return
        attrs = []
        for key, val, default in (("translateX", node.tx, 0), ("translateY", node.ty, 0), ("pivotX", node.px, 0),
                                  ("pivotY", node.py, 0), ("rotation", node.rot, 0), ("scaleX", node.scale, 1),
                                  ("scaleY", node.scale, 1)):
            if val != default:
                attrs.append(f'android:{key}="{n(val)}"')
        lines.append(f"{sp}<group" + "".join(f"\n{sp}    {a}" for a in attrs) + ">")
        if node.clip:
            lines.append(f'{sp}    <clip-path android:pathData="{node.clip}" />')
        for c in node.children:
            emit(c, ind + 1)
        lines.append(f"{sp}</group>")

    for x in nodes:
        emit(x, 1)
    lines.append("</vector>")
    return "\n".join(lines) + "\n"


# ---------- 내보내기 ----------
IOS_VIEW = "15.11 15.11 129.78 129.78"
ADAPTIVE_VIEW = "26.67 26.67 106.67 106.67"
LEGACY_SQUARE = rrect(0, 160, 0, 160, 36)
LEGACY_ROUND = circle(80, 80, 80)


def ios_icon(pal):
    return background(pal, IOS) + foreground(pal, IOS)


def legacy(clip):
    return [Group(background(LIGHT, LEGACY), clip=clip)] + foreground(LIGHT, LEGACY)


def svgs(size=1024):
    return {
        "ios-light": svg_doc(ios_icon(LIGHT), IOS_VIEW, size),
        "ios-dark": svg_doc(ios_icon(DARK), IOS_VIEW, size),
        "ios-tinted": svg_doc(ios_icon(TINTED), IOS_VIEW, size),
        "adaptive": svg_doc(background(LIGHT, ADAPTIVE) + foreground(LIGHT, ADAPTIVE), ADAPTIVE_VIEW, size),
        "adaptive-mono": svg_doc([Path_(rect(0, 0, 160, 160), Fill("#5B5670"))] + monochrome(ADAPTIVE), ADAPTIVE_VIEW, size),
        "legacy": svg_doc(legacy(LEGACY_SQUARE), "0 0 160 160", size),
        "legacy-round": svg_doc(legacy(LEGACY_ROUND), "0 0 160 160", size),
    }


def write_android():
    files = {
        "drawable/ic_launcher_background.xml": vector_doc(
            background(LIGHT, ADAPTIVE), "겨울 아이콘 배경: 하늘·눈송이·눈 언덕. scripts/icon/make_winter_icon.py로 생성", 108),
        "drawable/ic_launcher_foreground.xml": vector_doc(
            foreground(LIGHT, ADAPTIVE), "겨울 아이콘 전경: 산타 모자 쓴 연필. 모자까지 안전 영역에 들게 0.92배", 108),
        "drawable/ic_launcher_monochrome.xml": vector_doc(
            monochrome(ADAPTIVE), "Android 13 테마 아이콘(겨울). 색은 시스템이 입힘", 108),
        "mipmap/ic_launcher.xml": vector_doc(
            legacy(LEGACY_SQUARE), "Android 7.x 겨울 아이콘(둥근 사각). 8.0부터는 mipmap-anydpi-v26 사용", 48),
        "mipmap/ic_launcher_round.xml": vector_doc(
            legacy(LEGACY_ROUND), "Android 7.x 겨울 아이콘(원)", 48),
    }
    for rel, text in files.items():
        (RES / rel).write_text(text)
    return list(files)


def render(svg_text, size, out_png, work):
    src = work / (out_png.stem + ".svg")
    raw = work / (out_png.stem + "-raw.png")
    src.write_text(svg_text)
    subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    "--default-background-color=00000000", f"--window-size={size},{size}", f"--screenshot={raw}",
                    src.as_uri()], check=True, capture_output=True)
    subprocess.run(["swift", str(Path(__file__).with_name("flatten_png.swift")), str(raw), str(out_png)], check=True)


def write_png():
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        s1024, s512 = svgs(1024), svgs(512)
        render(s1024["ios-light"], 1024, IOS_ICON / "app-icon-1024.png", work)
        render(s1024["ios-dark"], 1024, IOS_ICON / "app-icon-1024-dark.png", work)
        render(s1024["ios-tinted"], 1024, IOS_ICON / "app-icon-1024-tinted.png", work)
        render(s512["ios-light"], 512, STORE / "play-512-winter.png", work)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", type=Path, help="확인용 SVG만 이 폴더에 쓴다")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
        for name, text in svgs().items():
            (args.preview / f"{name}.svg").write_text(text)
    else:
        print("\n".join(write_android()))
        write_png()
