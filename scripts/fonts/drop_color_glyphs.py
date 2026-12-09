# 글꼴의 색 글자 표(COLR·CPAL·SVG)를 뺀다.
# 색 표가 있으면 그 글자(수박양체의 도형·별·하트·음표 기호)가 글자 색과 상관없이 정해진 색으로 그려진다.
# 표만 지우고 글자 모양(색 표가 없을 때 쓰는 단색 모양), 폭, 줄 상자, 대체 규칙은 그대로 둔다.
# 사용: python3 -I drop_color_glyphs.py <원본 글꼴> <새 글꼴> [--check]
#   --check: 새 파일을 만들지 않고 색 표가 있는지만 알림. 있으면 1로 끝남
# 준비: python3 -m venv /tmp/fonts && /tmp/fonts/bin/pip install fonttools
import sys

from fontTools.pens.boundsPen import BoundsPen
from fontTools.ttLib import TTFont

COLOR_TABLES = ("COLR", "CPAL", "SVG ", "sbix", "CBDT", "CBLC")


def color_base_glyphs(font):
    names = set()
    if "COLR" in font:
        colr = font["COLR"]
        if getattr(colr, "ColorLayers", None):
            names |= set(colr.ColorLayers)
        table = getattr(colr, "table", None)
        if table is not None and table.BaseGlyphRecordArray:
            names |= {r.BaseGlyph for r in table.BaseGlyphRecordArray.BaseGlyphRecord}
    if "SVG " in font:
        order = font.getGlyphOrder()
        for doc in font["SVG "].docList:
            names |= {order[gid] for gid in range(doc[1], doc[2] + 1)}
    return names


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    font = TTFont(args[0])
    present = [t for t in COLOR_TABLES if t in font]
    bases = color_base_glyphs(font)
    if "--check" in sys.argv:
        print(f"색 표 {present or '없음'}, 색 글자 {len(bases)}개")
        sys.exit(1 if present else 0)
    # 색 표를 빼면 단색 모양만 남으므로, 모양 없는 색 글자가 있으면 빈칸이 됨
    glyphs = font.getGlyphSet()
    hollow = []
    for name in bases:
        pen = BoundsPen(glyphs)
        glyphs[name].draw(pen)
        if pen.bounds is None:
            hollow.append(name)
    if hollow:
        sys.exit(f"단색 모양이 없는 색 글자 {len(hollow)}개: {hollow[:10]}")
    for tag in present:
        del font[tag]
    font.save(args[1])
    print(f"뺀 표 {present}, 단색으로 남은 글자 {len(bases)}개")


main()
