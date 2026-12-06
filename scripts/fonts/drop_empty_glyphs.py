# 모양 없이 등록만 된 글자를 글꼴의 cmap에서 뺀다.
# 등록이 남아 있으면 시스템 글꼴로 넘어가지 않고 빈칸이 된다(수박양체의 한자·기호).
# cmap 등록만 지우고 글자 모양, 자간, 대체 규칙은 그대로 둔다.
# 공백·제어 문자, 한글 채움 문자, 결합 문자 연결자(U+034F)는 원래 비어 있어 남긴다.
# 사용: python3 -I drop_empty_glyphs.py <글꼴> [--check]
#   --check: 고치지 않고 빈 등록 수만 알림. 있으면 1로 끝남
# 준비: python3 -m venv /tmp/fonts && /tmp/fonts/bin/pip install fonttools
import sys
import unicodedata

from fontTools.pens.boundsPen import BoundsPen
from fontTools.ttLib import TTFont

BLANK_CATEGORIES = {"Zs", "Zl", "Zp", "Cc", "Cf"}
BLANK_CODEPOINTS = {0x034F, 0x115F, 0x1160, 0x3164, 0xFFA0}


def empty_codepoints(font):
    glyphs = font.getGlyphSet()
    empty = []
    for code, name in font.getBestCmap().items():
        if code in BLANK_CODEPOINTS or unicodedata.category(chr(code)) in BLANK_CATEGORIES:
            continue
        pen = BoundsPen(glyphs)
        glyphs[name].draw(pen)
        if pen.bounds is None:
            empty.append(code)
    return empty


def main():
    path = sys.argv[1]
    font = TTFont(path)
    empty = set(empty_codepoints(font))
    print(f"{path}: 빈 등록 {len(empty)}자")
    if "--check" in sys.argv[2:]:
        sys.exit(1 if empty else 0)
    if not empty:
        return
    # Mac 표 번호는 유니코드가 아니라 다른 글자를 지울 수 있음
    for table in (t for t in font["cmap"].tables if t.isUnicode()):
        for code in empty & table.cmap.keys():
            del table.cmap[code]
    font.save(path)
    print(f"{path}: {len(font.getBestCmap())}자 남김")


if __name__ == "__main__":
    main()
