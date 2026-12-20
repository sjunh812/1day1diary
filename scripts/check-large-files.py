"""추가·수정한 Git 파일의 크기 검사. 승인한 글꼴 원본만 경로와 SHA-256으로 확인한다."""

import hashlib
import os
import subprocess
import sys


# 글꼴을 교체하거나 옮기면 다시 검토한다. 다른 글꼴은 기본 한도를 따른다.
APPROVED_FONTS = {
    "fonts/lxgw_wenkai_gb/src/main/assets/fonts/lxgw_wenkai_gb.ttf":
        "5561d48097d92e5ab99fe7b1459d381bbcdff533bfc479207b089c6860c3990e",
    "fonts/noto_sans_sc/src/main/assets/fonts/noto_sans_sc.ttf":
        "a3041811a78c361b1de50f953c805e0244951c21c5bd412f7232ef0d899af0da",
    "fonts/noto_serif_sc/src/main/assets/fonts/noto_serif_sc.ttf":
        "050080d9255a86808f2945bffac582b31ef32bc36411ce29563b4961670c66f9",
    "fonts/noto_serif_tc/src/main/assets/fonts/noto_serif_tc.ttf":
        "0077e18f57c6908f4a000969880940bdb0dad057c0e8d98b49dc364c3d1b09c6",
    "fonts/xiaolai/src/main/assets/fonts/xiaolai.ttf":
        "e2f68daf0e72777a8cf58bc83de1b98634b251e537ddbfca24b0ae50d1802da2",
}


def git(*args):
    return subprocess.check_output(["git", *args])


def check(base, head, limit_kb):
    if not base or base == "0" * 40:
        base = head + "~1"

    # 이름을 바꿔도 새 경로를 검사한다. 공백이나 줄바꿈이 든 경로도 한 파일로 읽는다.
    diff = git("diff", "--no-renames", "--diff-filter=AMT", "--name-only", "-z", base, head, "--")
    failed = False
    for raw_path in diff.split(b"\0"):
        if not raw_path:
            continue
        path = os.fsdecode(raw_path)
        ref = f"{head}:{path}"
        size = int(git("cat-file", "-s", ref))
        if size <= limit_kb * 1024:
            continue
        expected = APPROVED_FONTS.get(path)
        if expected and hashlib.sha256(git("cat-file", "blob", ref)).hexdigest() == expected:
            continue
        print(f"큰 파일: {path!r} ({size // 1024} KB, 한도 {limit_kb} KB)")
        failed = True
    return int(failed)


if __name__ == "__main__":
    sys.exit(check(sys.argv[1], sys.argv[2], int(sys.argv[3])))
