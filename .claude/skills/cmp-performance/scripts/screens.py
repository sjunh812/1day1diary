"""두 캡처 폴더의 PNG를 원본 크기에서 비교한다. 차이나 누락이 있으면 코드 1로 종료한다."""

import argparse
from pathlib import Path

from PIL import Image, ImageChops


def inventory(folder):
    if not folder.is_dir():
        raise ValueError("캡처 폴더가 없습니다.")
    return {p.relative_to(folder) for p in folder.rglob("*") if p.is_file() and p.suffix.lower() == ".png"}


def difference(before, after):
    if before.samefile(after):
        return "같은 파일을 두 번 지정했습니다."
    # Pillow가 16비트 RGB를 8비트로 읽으면 작은 차이가 사라짐
    for path in (before, after):
        with path.open("rb") as file:
            if file.read(25)[24:] != b"\x08":
                return "원본이 8비트 PNG인지 확인하세요."
    with Image.open(before) as a, Image.open(after) as b:
        if any(image.format != "PNG" or image.n_frames != 1 for image in (a, b)):
            return "단일 프레임 PNG가 필요합니다."
        if a.size != b.size:
            return f"크기 {a.size} → {b.size}"
        if a.mode not in ("RGB", "RGBA") or b.mode != a.mode:
            return f"색상 모드 확인 필요 ({a.mode}, {b.mode})"
        if a.getexif().get(274, 1) != b.getexif().get(274, 1):
            return "이미지 방향이 다릅니다."
        if any(
            a.info.get(k) != b.info.get(k)
            for k in ("icc_profile", "srgb", "gamma", "chromaticity", "transparency")
        ):
            return "색상 정보가 다릅니다."
        delta = ImageChops.difference(a, b)
        box = delta.getbbox(alpha_only=False)
        if box:
            return f"픽셀 차이 영역 (왼쪽, 위, 오른쪽, 아래) {box}"
    return None


def compare(before, after):
    a, b = inventory(before), inventory(after)
    if not a and not b:
        raise ValueError("비교할 PNG가 없습니다.")
    changes = 0
    for name in sorted(a | b):
        if name not in a or name not in b:
            detail = "수정 전 캡처 누락" if name not in a else "수정 후 캡처 누락"
        else:
            detail = difference(before / name, after / name)
        if detail:
            print(name, detail)
            changes += 1
    print(f"전체 {len(a | b)}개 중 확인 필요 {changes}개")
    return int(changes != 0)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("before", type=Path)
    parser.add_argument("after", type=Path)
    args = parser.parse_args()
    try:
        raise SystemExit(compare(args.before, args.after))
    except (OSError, ValueError) as error:
        parser.error(str(error))
