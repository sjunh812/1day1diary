#!/usr/bin/env python3
"""온보딩 설명 그림 로띠를 만든다.

  python3 scripts/lottie/make_onboarding.py

색은 "@accent" 같은 자리표시로 적고, 앱이 그릴 때 디자인 토큰 값으로 바꾼다(DiaryLottie.kt).
그래서 다크 모드를 따로 만들지 않는다. 글자를 넣지 않아 언어도 따로 만들지 않는다.
"""

import json
import math
import os
import re

OUT = "shared/feature/welcome/src/commonMain/composeResources/files"
W, H, FPS = 288, 208, 30
PEN = "M 14.5 5.5 L 18.5 9.5 L 9 19 L 5 19 L 5 15 L 14.5 5.5 Z"
CLOUD = (
    "M 7 15 L 17 15 C 18.06 15 19.08 14.58 19.83 13.83 C 20.58 13.08 21 12.06 21 11 C 21 9.94 20.58 8.92 19.83 8.17 "
    "C 19.08 7.42 18.06 7 17 7 C 16.54 5.84 15.71 4.87 14.63 4.25 C 13.55 3.63 12.29 3.39 11.06 3.58 "
    "C 9.83 3.77 8.7 4.36 7.85 5.28 C 7.01 6.19 6.49 7.36 6.4 8.6 C 5.69 8.84 5.09 9.3 4.68 9.93 "
    "C 4.27 10.55 4.09 11.3 4.16 12.04 C 4.23 12.78 4.55 13.48 5.06 14.01 C 5.58 14.55 6.26 14.9 7 15 Z"
)
EASE_OUT = ({"x": [0.2], "y": [1]}, {"x": [0.4], "y": [0]})
LINEAR = ({"x": [0.5], "y": [0.5]}, {"x": [0.5], "y": [0.5]})


def static(v):
    return {"a": 0, "k": v}


def keys(frames, ease=EASE_OUT):
    """[(프레임, 값)]을 키프레임으로 바꾼다. 값은 숫자 목록이다."""
    out = []
    for i, (t, v) in enumerate(frames):
        v = v if isinstance(v, list) else [v]
        k = {"t": t, "s": v}
        if i < len(frames) - 1:
            n = len(v)
            k["i"] = {"x": ease[0]["x"] * n, "y": ease[0]["y"] * n}
            k["o"] = {"x": ease[1]["x"] * n, "y": ease[1]["y"] * n}
        out.append(k)
    return {"a": 1, "k": out}


def fill(color):
    return {"ty": "fl", "c": static(color), "o": static(100), "r": 1}


def stroke(color, width, opacity=100):
    return {"ty": "st", "c": static(color), "o": static(opacity), "w": static(width), "lc": 2, "lj": 2, "ml": 4}


def rect(cx, cy, w, h, r):
    return {"ty": "rc", "p": static([cx, cy]), "s": static([w, h]), "r": static(r), "d": 1}


def ellipse(cx, cy, r):
    return {"ty": "el", "p": static([cx, cy]), "s": static([r * 2, r * 2]), "d": 1}


def path(d, scale=1.0, dx=0.0, dy=0.0):
    """M, L, C, Z만 쓰는 절대 좌표 경로를 로띠 도형으로. M이 여럿이면 하위 경로마다 도형 하나(이어 그리지 않게)"""
    parts = [p for p in re.split(r"(?=M)", d.strip()) if p.strip()]
    if len(parts) > 1:
        return [path(p, scale, dx, dy) for p in parts]
    tokens = re.findall(r"[MLCZ]|-?[\d.]+", d)
    v, i, o, closed, pos = [], [], [], False, 0

    def num(n):
        nonlocal pos
        out = [float(x) for x in tokens[pos : pos + n]]
        pos += n
        return out

    while pos < len(tokens):
        c = tokens[pos]
        pos += 1
        if c in "ML":
            x, y = num(2)
            v.append([x, y])
            i.append([0, 0])
            o.append([0, 0])
        elif c == "C":
            x1, y1, x2, y2, x, y = num(6)
            px, py = v[-1]
            o[-1] = [x1 - px, y1 - py]
            v.append([x, y])
            i.append([x2 - x, y2 - y])
            o.append([0, 0])
        elif c == "Z":
            closed = True
    if closed and v[0] == v[-1]:
        i[0] = i[-1]
        v, i, o = v[:-1], i[:-1], o[:-1]
    m = lambda p: [round(p[0] * scale + dx, 3), round(p[1] * scale + dy, 3)]
    s = lambda p: [round(p[0] * scale, 3), round(p[1] * scale, 3)]
    return {
        "ty": "sh",
        "ks": static({"v": [m(p) for p in v], "i": [s(p) for p in i], "o": [s(p) for p in o], "c": closed}),
    }


def group(items):
    tr = {
        "ty": "tr",
        "p": static([0, 0]),
        "a": static([0, 0]),
        "s": static([100, 100]),
        "r": static(0),
        "o": static(100),
    }
    flat = []
    for it in items:
        flat.extend(it if isinstance(it, list) else [it])
    return {"ty": "gr", "it": flat + [tr]}


class Comp:
    def __init__(self, name, frames, out=OUT, w=W, h=H):
        self.name, self.frames, self.layers, self.out, self.w, self.h = name, frames, [], out, w, h

    def layer(self, name, shapes, anchor=(0, 0), pos=None, scale=None, opacity=None, rotation=None):
        """나중에 더한 층이 아래로 간다."""
        self.layers.append(
            {
                "ddd": 0,
                "ind": len(self.layers) + 1,
                "ty": 4,
                "nm": name,
                "sr": 1,
                "ao": 0,
                "bm": 0,
                "ip": 0,
                "op": self.frames,
                "st": 0,
                "ks": {
                    "o": opacity or static(100),
                    "r": rotation or static(0),
                    "p": pos or static([anchor[0], anchor[1], 0]),
                    "a": static([anchor[0], anchor[1], 0]),
                    "s": scale or static([100, 100, 100]),
                },
                "shapes": shapes,
            }
        )

    def save(self):
        data = {
            "v": "5.7.4",
            "fr": FPS,
            "ip": 0,
            "op": self.frames,
            "w": self.w,
            "h": self.h,
            "nm": self.name,
            "ddd": 0,
            "assets": [],
            "layers": self.layers,
        }
        with open(os.path.join(self.out, f"{self.name}.json"), "w") as f:
            json.dump(data, f, separators=(",", ":"))


def face(cx, cy, r):
    k = r / 18
    eye = lambda dx: group([ellipse(cx + dx * k, cy - 4 * k, 2 * k), fill("@faceLine")])
    smile = group([path("M 0 0 C 2 5 10 5 12 0", k, cx - 6 * k, cy + 3 * k), stroke("@faceLine", 2 * k)])
    return [eye(-5.5), eye(5.5), smile, group([ellipse(cx, cy, r), fill("@face")])]


def restored_check(cx, cy, r, comp):
    comp.layer(
        "확인",
        [
            group(
                [
                    path("M -6 0 L -2 4 L 6 -4", r / 12, cx, cy),
                    stroke("@onAccent", 2.4),
                ]
            ),
            group([ellipse(cx, cy, r), fill("@accent")]),
        ],
        anchor=(cx, cy),
        scale=scale((78, 0), (86, 104), (91, 100)),
    )


def image_icon(cx, cy, size, color):
    k = size / 24
    dx, dy = cx - size / 2, cy - size / 2
    w = 1.75 * k * 1.3
    return [
        group([path("M 3 19 L 15 10 L 21 15", k, dx, dy), stroke(color, w)]),
        group([ellipse(cx - 3 * k, cy - 3 * k, 2 * k), stroke(color, w)]),
        group([rect(cx, cy, 18 * k, 18 * k, 2 * k), stroke(color, w)]),
    ]


EASE = ({"x": [0.62], "y": [1]}, {"x": [0.34], "y": [0]})


def pos(x, y):
    return [x, y, 0]


def xy(*pts):
    return keys([(t, pos(x, y)) for t, x, y in pts], EASE)


def scale(*pts):
    return keys([(t, [v, v, 100]) for t, v in pts], EASE)


def shade(shape, token, alpha=100):
    return group([shape, dict(fill("@" + token), o=static(alpha))])


def disc(x, y, r, color, alpha=100):
    return shade(ellipse(x, y, r), color, alpha)


def box(x, y, w, h, r, color, alpha=100):
    return shade(rect(x, y, w, h, r), color, alpha)


def area(d, col, alpha=100):
    return shade(path(d), col, alpha)


def line(d, col="textTertiary", w=2, alpha=100):
    return group([path(d), stroke("@" + col, w, alpha)])


def card(x, y, w, h, r):
    return group([rect(x, y, w, h, r), stroke("@line", 1.3), fill("@surface")])


def mood(r, kind):
    f = face(0, 0, r)
    k = r / 18
    if kind == "happy":
        eyes = group(
            [
                path("M -8 -3 C -6.5 -5.1 -4.5 -5.1 -3 -3 M 3 -3 C 4.5 -5.1 6.5 -5.1 8 -3", k),
                stroke("@faceLine", 1.95 * k),
            ]
        )
        return [eyes, f[2], disc(0, 0, r, "moodB")]
    if kind == "quiet":
        f[2] = group([path("M -4 4 L 4 4", k), stroke("@faceLine", 2 * k)])
        f[-1] = disc(0, 0, r, "moodC")
    if kind == "calm":
        f = [
            group(
                [
                    path("M -9 -4 C -7 -2 -5 -2 -3 -4 M 3 -4 C 5 -2 7 -2 9 -4 M -4 4 C -2 6 2 6 4 4", k),
                    stroke("@faceLine", 2 * k),
                ]
            ),
            disc(0, 0, r, "moodA", 78),
        ]
    return f


def journal():
    c = Comp("onboarding_journal", 111)
    # 기록한 표정에 저장 표시를 붙인다.
    trim = {"ty": "tm", "s": static(0), "e": keys([(82, 0), (91, 100)], EASE), "o": static(0), "m": 1}
    c.layer(
        "체크",
        [group([path("M -5 0 L -1.6 3.5 L 5 -3.5"), trim, stroke("@onAccent", 2.1)])],
        pos=static(pos(220, 117)),
        opacity=keys([(81, 0), (83, 100)]),
    )
    c.layer(
        "저장",
        [disc(0, 0, 10, "accent"), disc(0, 0, 12.5, "surface")],
        pos=static(pos(220, 117)),
        scale=scale((74, 0), (83, 104), (88, 100)),
    )
    for i, kind in enumerate(("good", "happy", "calm", "quiet")):
        x = 57 + 58 * i
        a = i * 2
        if kind == "happy":
            # 한 레이어로 들어 올렸다가 종이에 내려놓는다.
            track = [
                (a, pos(x, 109)),
                (a + 4, pos(x, 107.5)),
                (a + 8, pos(x, 104.5)),
                (a + 11, pos(x, 104)),
                (33, pos(x, 104)),
            ]
            for t in range(34, 68):
                f = (t - 33) / 34
                u = f * f * (3 - 2 * f)
                track.append((t, pos(round(115 + 86 * u, 3), round(104 - 5 * u - 32 * 4 * u * (1 - u), 3))))
            c.layer(
                "고른 기분",
                mood(22, kind),
                pos=keys(track, LINEAR),
                scale=scale((a, 82), (a + 11, 100), (26, 100), (33, 87), (49, 120), (63, 118), (68, 110), (74, 114)),
                opacity=keys([(a, 48), (a + 8, 100)], EASE),
            )
        else:
            c.layer(
                "기분",
                mood(22, kind),
                pos=xy((a, x, 109), (a + 11, x, 104), (32, x, 104), (47, x, 112)),
                scale=scale((a, 82), (a + 11, 100), (31, 100), (46, 86)),
                opacity=keys([(a, 48), (a + 8, 100), (27, 100), (34, 47), (44, 0)], EASE),
            )

    # 살짝 휜 속지와 얇은 표지
    paper = "M 0 -63 C 30 -72 73 -71 103 -68 C 109 -67.4 112 -64 112 -58 L 112 53 C 112 59 109 62.6 103 62 C 72 59 31 58 0 66 C -31 58 -72 59 -103 62 C -109 62.6 -112 59 -112 53 L -112 -58 C -112 -64 -109 -67.4 -103 -68 C -73 -71 -30 -72 0 -63 Z"
    cover = "M 0 -55 C 30 -64 75 -63 108 -60 C 115 -59.4 118 -56 118 -49 L 118 60 C 118 68 113 72.8 105 72 C 73 69 33 68 6 74.6 C 2 75.6 -2 75.6 -6 74.6 C -33 68 -73 69 -105 72 C -113 72.8 -118 68 -118 60 L -118 -49 C -118 -56 -115 -59.4 -108 -60 C -75 -63 -30 -64 0 -55 Z"
    motion = dict(pos=xy((39, 144, 130), (64, 144, 104)), scale=scale((39, 91), (64, 100)))
    c.layer(
        "지난 기록",
        face(-75, -33, 14)
        + [
            box(-56, -2, 66, 4, 2, "textTertiary", 40),
            box(-56, 13, 66, 4, 2, "textTertiary", 40),
            box(-68, 28, 42, 4, 2, "textTertiary", 40),
        ],
        opacity=keys([(46, 0), (62, 100)], EASE),
        **motion,
    )
    c.layer(
        "펼친 일기장",
        [
            line("M 0 -63 L 0 66", "line", 1.2),
            group([path(paper), stroke("@line", 1.2), fill("@surface")]),
            group([path(paper, 1, 0, 4), stroke("@line", 1.2), fill("@surface")]),
            area(cover, "selected"),
        ],
        opacity=keys([(39, 0), (56, 100)], EASE),
        **motion,
    )
    c.save()


def picture(kind):
    # 각 사진마다 독립된 풍경
    def hill(d, t, a):
        return area(d + " L 44 40 C 44 45 41 48 36 48 L -36 48 C -41 48 -44 45 -44 40 Z", t, a)

    sky = box(0, 0, 88, 96, 8, "photoPanel")
    if kind == 0:
        return [
            hill("M -44 15 C -16 8 -6 36 44 13", "accentText", 19),
            hill("M -44 6 C -12 -17 20 16 44 2", "accentText", 11),
            disc(-12, -8, 13, "face"),
            sky,
        ]
    if kind == 1:
        return [
            hill("M -44 27 C -21 16 12 22 44 6", "moodA", 55),
            line("M -9 26 L -9 -6 M -9 13 L 1 4", "textTertiary", 2, 55),
            disc(-10, -9, 19, "moodA", 68),
            disc(7, 0, 13, "moodA", 64),
            hill("M -44 4 C -10 29 25 0 44 4", "accentText", 10),
            sky,
        ]
    if kind == 2:
        return [
            line("M -23 28 L 12 28 M -12 35 L 2 35", "onAccent", 2, 80),
            area("M -18 15 L 13 15 L 7 21 L -12 21 Z", "photoHull", 55),
            area("M -2 -11 L -2 12 L -17 12 Z", "onAccent"),
            area("M 1 -5 L 1 12 L 12 12 Z", "face"),
            hill("M -44 8 L 44 8", "photoSea", 83),
            disc(15, -14, 10, "moodB", 89),
            sky,
        ]
    return [hill("M -44 25 L -4 -5 L 9 8 L 25 -10 L 44 6", "accentText", 18), disc(2, -19, 10, "face"), sky]


def album():
    c = Comp("onboarding_album", 110)
    # 양옆에 이어지는 사진을 남겨 첨부 한도로 읽히지 않게 한다.
    for i in (1, 0, 2, 3):
        x = 196 + (i - 2) * 104
        choose = i in (0, 1, 2)
        if choose:
            a = {0: 50, 1: 7, 2: 19}[i]
            end = {0: 86, 1: 144, 2: 202}[i]
            angle = {0: -9, 1: 0, 2: 9}[i]
            # 일부 사진은 옆으로 밀고 같은 묶음으로 모은다
        else:
            end = x
            angle = 0
        # 가로로 한 칸 밀면 왼쪽 사진의 나머지가 드러난다
        p = xy((31, x, 104), (49, x + 104, 104), (68, x + 104, 104), (93, end, 99 + (i - 1) ** 2 * 9))
        if choose:
            scale1 = scale((a, 100), (a + 5, 96), (a + 11, 100), (68, 100), (93, 125))
            c.layer(
                "고른 사진",
                [line("M -4.5 0 L -1.5 3 L 4.5 -3", "onAccent", 1.9), disc(0, 0, 9, "accent")],
                pos=xy((31, x + 29, 71), (49, x + 133, 71)),
                scale=scale((a, 0), (a + 7, 100)),
                opacity=keys([(61, 100), (68, 0)]),
            )
        else:
            scale1 = static([100, 100, 100])
        c.layer(
            "사진",
            picture([0, 2, 1, 3][i]) + [card(0, 0, 96, 104, 11)],
            pos=p,
            scale=scale1,
            rotation=keys([(68, 0), (93, angle)], EASE),
            opacity=static(100) if choose else keys([(57, 100), (70, 0)]),
        )
    c.save()


def month():
    c = Comp("onboarding_month", 106)
    days = {
        0: "happy",
        1: "good",
        4: "quiet",
        5: "good",
        7: "calm",
        10: "happy",
        13: "quiet",
        14: "good",
        15: "happy",
        16: "calm",
        17: "good",
        19: "happy",
        22: "good",
        24: "quiet",
        25: "good",
        26: "calm",
        27: "good",
        29: "happy",
    }
    next_frame = 6
    for j in range(30):
        idx = j + 2
        x = 54 + 30 * (idx % 7)
        y = 66 + 26 * (idx // 7)
        if j in days:
            a = next_frame
            next_frame += 3
            c.layer(
                "기분",
                mood(10, days[j]),
                pos=xy((a, x, y + 3), (a + 10, x, y)),
                scale=scale((a, 78), (a + 9, 100)),
                opacity=keys([(a, 0), (a + 7, 100)]),
            )
        c.layer("날짜", [disc(x, y, 2.7, "line")])
    c.layer(
        "월간 달력",
        [
            line("M 73 14 L 73 30 M 215 14 L 215 30", "textTertiary", 5, 50),
            line("M 126 33 L 162 33", "textTertiary", 4.5, 50),
            line("M 25 46 L 263 46", "line", 1),
            card(144, 104, 238, 172, 16),
        ],
    )
    c.save()


def weather():
    c = Comp("onboarding_weather", 99)
    # 아이콘에서 줄로 시선을 옮긴다.
    cloud = group([path(CLOUD, 1.5, -14, -8), fill("@weatherCloud")])
    c.layer(
        "날씨", [cloud, disc(-3, -4, 9.5, "moodB")], pos=xy((9, 68, 69), (30, 85, 69)), scale=scale((9, 110), (30, 100))
    )
    pin = [
        disc(0, -4, 4, "sunken"),
        area("M -1 13.6 C -4 9.8 -11 2.5 -11 -4 C -11 -19 11 -19 11 -4 C 11 2.5 4 9.8 1 13.6 C 0.5 14.2 -0.5 14.2 -1 13.6 Z", "accentText", 82),
    ]
    c.layer("장소", pin, pos=xy((40, 71, 139), (60, 88, 135), (66, 88, 139)), scale=scale((40, 110), (60, 100)))
    for y, a, w, start, end in [(69, 28, 72, 9, 30), (139, 63, 92, 40, 60)]:
        c.layer(
            "자동 입력",
            [line("M 0 0 L " + str(w) + " 0", "textTertiary", 5, 54)],
            pos=static(pos(118, y)),
            scale=keys([(a, [0, 100, 100]), (a + 17, [100, 100, 100])], EASE),
            opacity=keys([(a, 0), (a + 5, 100)]),
        )
        c.layer(
            "입력칸",
            [box(0, 0, 176, 54, 15, "sunken")],
            pos=static(pos(144, y)),
            scale=keys([(start, [120, 100, 100]), (end, [100, 100, 100])], EASE),
        )
    c.save()


def insight():
    c = Comp("onboarding_insight", 109)
    for j, y in enumerate([58, 104, 150]):
        a = 64 + j * 6
        c.layer(
            "웃은 날의 일기",
            mood(9, "happy")
            + [
                line("M 19 -4 L 82 -4", "textTertiary", 4, 55),
                line("M 19 5 L " + str([53, 69, 47][j]) + " 5", "textTertiary", 3, 30),
                card(41, 0, 118, 38, 11),
            ],
            pos=xy((a, 183, y), (a + 16, 160, y)),
            opacity=keys([(a, 0), (a + 13, 100)]),
        )
    for i, (x, h, col, k) in enumerate(
        [(88, 54, "moodC", "quiet"), (144, 94, "moodB", "happy"), (200, 74, "moodA", "calm")]
    ):
        a = 6 + i * 4
        p = xy((48, x, 148), (68, 38 + i * 37, 139))
        c.layer(
            "기분별 횟수",
            [box(0, -h / 2, 26, h, 9, col)],
            pos=p,
            scale=keys([(a, [100, 55, 100]), (a + 19, size(100)), (48, size(100)), (68, size(76))], EASE),
            opacity=keys([(33, 100), (46, 100 if i == 1 else 60)]),
        )
        c.layer(
            "기분",
            mood(11, k),
            pos=xy((48, x, 168), (68, 38 + i * 37, 158)),
            scale=scale((31, 100), (38, 107 if i == 1 else 100), (47, 100), (68, 82)),
        )
    c.layer(
        "선택한 기분",
        [box(0, 0, 42, 142, 19, "sunken")],
        pos=xy((48, 144, 113), (68, 75, 116)),
        scale=scale((32, 80), (43, 100), (48, 100), (68, 80)),
        opacity=keys([(32, 0), (43, 100)]),
    )
    c.save()


def size(s):
    return [s, s, 100]


def backup():
    c = Comp("onboarding_backup", 96)
    end = (236, 104)
    pulses = [(0, 100)]
    for j in range(3):
        a = 6 + 19 * j
        b = a + 30
        points = []
        for f in range(0, 31, 2):
            u = f / 30
            v = u * u * (3 - 2 * u)
            points.append((a + f, pos(round(60 + 166 * v, 3), round(104 - 34 * math.sin(math.pi * v), 3))))

        icon = (
            group([path(PEN, 0.75, -9, -9), fill("@onAccent")]) if j == 0 else group(image_icon(0, 0, 18, "@onAccent"))
        )
        c.layer(
            f"조각 {j + 1}",
            [icon, box(0, 0, 32, 32, 8, "accent")],
            pos=keys(points, LINEAR),
            scale=scale((a, 82), (a + 7, 96), (b, 54)),
            opacity=keys([(a, 0), (a + 6, 100), (b - 7, 100), (b, 0)], EASE),
        )
        pulses.extend([(b - 3, 100), (b + 2, 104), (b + 9, 100)])
    c.layer(
        "구름",
        [
            group([path(CLOUD, 44 / 24, end[0] - 22, end[1] - 21), stroke("@accentText", 3.2)]),
            group([ellipse(*end, 48), fill("@selected")]),
        ],
        anchor=end,
        scale=scale(*pulses),
        pos=static(pos(226, 104)),
    )
    c.layer(
        "휴대폰",
        [
            *face(28, 46, 10),
            group([path("M 20 146 L 80 146"), stroke("@photoPanel", 6)]),
            group([path("M 20 160 L 80 160"), stroke("@photoPanel", 6)]),
            *image_icon(50, 98, 16, "@textTertiary"),
            group([rect(50, 98, 68, 60, 8), fill("@photoPanel")]),
            group([rect(50, 104, 91, 155, 16), stroke("@line", 1), fill("@surface")]),
        ],
        pos=static(pos(10, 0)),
    )
    # 확정 시안의 레이어 번호를 유지한다.
    for layer in c.layers:
        layer["ind"] += 1
    c.save()


def trash():
    """휴지통 30일. 일기가 휴지통에 들어갔다가 다시 나와 제자리로 돌아온다."""
    c = Comp("onboarding_trash", 104)
    top, bin_y = (144, 50), (144, 150)
    restored_check(182, 26, 12, c)
    lid = keys([(9, 0), (19, -21), (33, -21), (42, 0), (49, 0), (58, -21), (75, -21), (84, 0)], EASE)
    # 백업 그림의 구름처럼 연보라 원 안에 보라 선 휴지통(Lucide trash-2)
    k = 40 / 24
    dx, dy = bin_y[0] - 20, bin_y[1] - 20
    c.layer(
        "뚜껑",
        [
            group(
                [
                    path("M 3 6 L 21 6", k, dx, dy),
                    path("M 8 6 L 8 4 C 8 3 9 2 10 2 L 14 2 C 15 2 16 3 16 4 L 16 6", k, dx, dy),
                    stroke("@accentText", 3.2),
                ]
            ),
        ],
        anchor=(dx + 3 * k, dy + 6 * k),
        rotation=lid,
    )
    c.layer(
        "통",
        [
            group(
                [
                    path("M 19 6 L 19 20 C 19 21 18 22 17 22 L 7 22 C 6 22 5 21 5 20 L 5 6", k, dx, dy),
                    path("M 10 11 L 10 17 M 14 11 L 14 17", k, dx, dy),
                    stroke("@accentText", 3.2),
                ]
            ),
        ],
    )
    c.layer("원", [group([ellipse(*bin_y, 48), fill("@selected")])])
    c.layer(
        "일기",
        [
            *face(118, 48, 9),
            group([path("M 134 48 L 172 48"), stroke("@textTertiary", 4, 50)]),
            group([path("M 116 68 L 164 68"), stroke("@textTertiary", 4, 50)]),
            group([rect(144, 58, 92, 60, 12), stroke("@line", 1), fill("@surface")]),
        ],
        anchor=top,
        pos=xy((15, 144, 50), (36, 144, 150), (53, 144, 150), (77, 144, 50)),
        scale=scale((15, 100), (36, 38), (53, 38), (77, 100)),
        opacity=keys([(25, 100), (35, 0), (54, 0), (65, 100)]),
    )
    c.save()


def tablet():
    """태블릿. 폰 화면이 태블릿만큼 넓어지고, 목록 옆에 고른 일기가 열린다."""
    c = Comp("onboarding_tablet", 100)
    sunset = [
        area(
            "M -54 8 C -23 -3 4 23 54 6 L 54 19 C 54 24 50 27 46 27 L -46 27 C -50 27 -54 24 -54 19 Z", "accentText", 19
        ),
        area(
            "M -54 2 C -10 -13 12 10 54 0 L 54 19 C 54 24 50 27 46 27 L -46 27 C -50 27 -54 24 -54 19 Z",
            "accentText",
            11,
        ),
        disc(-16, -7, 9, "face"),
        box(0, 0, 108, 54, 8, "photoPanel"),
    ]
    c.layer("사진", sunset, pos=xy((42, 185, 108), (61, 185, 101)), opacity=keys([(42, 0), (59, 100)], EASE))
    c.layer(
        "본문",
        [box(0, 0, 108, 4, 2, "textTertiary", 49), box(-19, 13, 70, 4, 2, "textTertiary", 36)],
        pos=xy((49, 185, 151), (68, 185, 144)),
        opacity=keys([(49, 0), (66, 100)], EASE),
    )

    c.layer(
        "상세",
        face(140, 52, 9),
        anchor=(184, 104),
        pos=xy((35, 184, 111), (54, 184, 104)),
        opacity=keys([(35, 0), (52, 100)], EASE),
    )
    grow = (9, 39)
    rows = []
    for n, y in enumerate([40, 64, 88, 112, 136]):
        rows.append(group([path(f"M -14 {y} L 18 {y}"), stroke("@textTertiary", 4, 50)]))
        rows.append(group([ellipse(-26, y, 4.5), fill("@moodA" if n else "@face")]))
        rows.append(group([rect(-4, y, 64, 18, 6), fill("@selected" if n == 0 else "@sunken")]))
    c.layer("목록", rows, pos=xy((9, 144, 12), (39, 64, 12)))
    frame = {
        "ty": "rc",
        "p": static([0, 0]),
        "s": keys([(grow[0], [92, 176]), (grow[1], [252, 176])], EASE),
        "r": static(16),
        "d": 1,
    }
    c.layer("기기", [group([frame, stroke("@line", 1.5), fill("@surface")])], pos=static([144, 104, 0]))
    for layer, index in zip(c.layers, [4, 5, 1, 2, 3]):
        layer["ind"] = index
    c.save()


if __name__ == "__main__":
    journal()
    album()
    month()
    backup()
    weather()
    insight()
    trash()
    tablet()
