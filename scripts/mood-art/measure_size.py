"""테마 그림이 기본 얼굴보다 얼마나 커 보이는지 재고 맞추는 배율을 냄.

`MoodArtSize.kt`의 값은 여기서 나온다. 테마 그림을 바꾸거나 더하면 다시 돌려 옮겨 적는다.
기본 얼굴 원의 지름이 100이다. 아주 살짝 작은 95에 맞춘다.
- 크기: 칠한 넓이와 같은 원의 지름과 긴 변의 기하 평균. 떨어져 있는 zZ와 반짝임은 뺀다
- 긴 변이 기본 얼굴을 넘으면 덜 키운다
- 낙서: 팔다리를 뺀 몸통을 80에 맞춘다. 채소: 꼭지와 잎까지 넣어 긴 변을 막는다

쓰는 법(Pillow와 numpy 필요):
  python3 -m venv /tmp/moodart && /tmp/moodart/bin/pip install pillow numpy
  /tmp/moodart/bin/python -I scripts/mood-art/measure_size.py
"""
import pathlib

import numpy as np
from PIL import Image

DRAWABLE = pathlib.Path(__file__).resolve().parents[2] / "shared/core/ui/src/commonMain/composeResources/drawable"
MOODS = ["angry", "cool", "sad", "sick", "laugh", "meh", "bad", "good", "tired", "excited", "proud", "calm", "bored", "anxious", "annoyed"]
HAIRS = ["bob", "long", "short", "dandy", "part", "bun", "ponytail", "curly", "buzz"]
# 그림 칸은 기본 얼굴의 28/23배(`MOOD_ART_SCALE`)
ART = 28 / 23 * 100
TARGET, LONGEST = 95, 102
DOODLE_BODY, DOODLE_LONGEST = 80, 112
VEGGIE_LONGEST = 106
SIDE = 120


def painted(image: Image.Image) -> np.ndarray:
    return np.asarray(image.resize((SIDE, SIDE), Image.BOX))[..., 3] > 0.2 * 255


def largest_part(shape: np.ndarray) -> np.ndarray:
    left = shape.copy()
    best = np.zeros_like(shape)
    while left.any():
        part = np.zeros_like(shape)
        stack = [tuple(np.argwhere(left)[0])]
        left[stack[0]] = False
        while stack:
            y, x = stack.pop()
            part[y, x] = True
            for near in ((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)):
                if 0 <= near[0] < SIDE and 0 <= near[1] < SIDE and left[near]:
                    left[near] = False
                    stack.append(near)
        if part.sum() > best.sum():
            best = part
    return best


def filled(shape: np.ndarray) -> np.ndarray:
    """속이 비치는 비눗방울은 테두리 안을 채워 잼"""
    rows = np.maximum.accumulate(shape, 1) & np.maximum.accumulate(shape[:, ::-1], 1)[:, ::-1]
    columns = np.maximum.accumulate(shape, 0) & np.maximum.accumulate(shape[::-1], 0)[::-1]
    return rows & columns


def without_limbs(shape: np.ndarray, radius: int = 3) -> np.ndarray:
    disc = [(y, x) for y in range(-radius, radius + 1) for x in range(-radius, radius + 1) if y * y + x * x <= radius * radius]
    thin = np.logical_and.reduce([np.roll(shape, move, (0, 1)) for move in disc])
    return np.logical_or.reduce([np.roll(thin, move, (0, 1)) for move in disc])


def diameter(shape: np.ndarray) -> float:
    return ART * 2 * (shape.mean() / np.pi) ** 0.5


def longest(shape: np.ndarray) -> float:
    return ART * (np.ptp(np.argwhere(shape), axis=0).max() + 1) / SIDE


def scale(theme: str, image: Image.Image) -> float:
    whole = painted(image)
    part = largest_part(whole)
    if theme == "doodle":
        return min(DOODLE_BODY / diameter(without_limbs(part)), max(1, DOODLE_LONGEST / longest(part)))
    if theme == "bubble":
        part = filled(part)
    fit = TARGET / (diameter(part) * longest(part)) ** 0.5
    if theme == "veggie":
        return min(fit, max(1, VEGGIE_LONGEST / longest(whole)))
    return min(fit, max(1, LONGEST / longest(part)))


def picture(name: str) -> Image.Image:
    return Image.open(DRAWABLE / f"{name}.webp").convert("RGBA")


def clay(hair: str) -> Image.Image:
    image = Image.new("RGBA", (SIDE * 2, SIDE * 2))
    for name in (f"clay_back_{hair}", f"clay_skin_{hair}", "clay_nose", f"clay_front_{hair}", "clay_face_good"):
        if (DRAWABLE / f"{name}.webp").exists():
            image = Image.alpha_composite(image, picture(name))
    return image


def main() -> None:
    for theme in ("gouache", "line", "dot", "bubble"):
        print(f"{theme}: {np.median([scale(theme, picture(f'mood_{theme}_{mood}')) for mood in MOODS]):.2f}")
    for theme in ("shape", "doodle", "veggie"):
        print(f"{theme}:", ", ".join(f"{mood} {scale(theme, picture(f'mood_{theme}_{mood}')):.2f}" for mood in MOODS))
    print("clay:", ", ".join(f"{hair} {scale('clay', clay(hair)):.2f}" for hair in HAIRS))


if __name__ == "__main__":
    main()
