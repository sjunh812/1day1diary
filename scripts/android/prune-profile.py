"""기준 프로필에서 지금 앱에 없는 코드의 규칙을 지운다.

python3 -I scripts/android/prune-profile.py <nonMinifiedRelease APK> <프로필>...
빌드할 때 거의 다 버려지는 규칙이라 앱의 속도는 그대로고, 저장소 파일만 줄어든다.
"""

import re
import struct
import sys
import zipfile


def uleb128(data, at):
    value = shift = 0
    while True:
        byte = data[at]
        at += 1
        value |= (byte & 0x7F) << shift
        shift += 7
        if byte < 0x80:
            return value, at


def read_dex(data):
    """DEX에 정의된 클래스 이름과 메서드 서명. 참조만 하는 것은 뺀다."""

    def ints(at, count):
        return struct.unpack_from(f"<{count}I", data, at)

    header = ints(56, 12)
    string_count, string_at, type_count, type_at, proto_count, proto_at = header[:6]
    method_count, method_at, class_count, class_at = header[8:]

    strings = []
    for at in ints(string_at, string_count):
        _, at = uleb128(data, at)
        strings.append(data[at : data.index(b"\0", at)].decode("utf-8", "replace"))
    types = [strings[i] for i in ints(type_at, type_count)]

    protos = []
    for i in range(proto_count):
        _, returns, parameters = ints(proto_at + 12 * i, 3)
        names = ""
        if parameters:
            count = ints(parameters, 1)[0]
            names = "".join(types[t] for t in struct.unpack_from(f"<{count}H", data, parameters + 4))
        protos.append(f"({names}){types[returns]}")

    signatures = []
    for i in range(method_count):
        owner, proto, name = struct.unpack_from("<HHI", data, method_at + 8 * i)
        signatures.append(f"{types[owner]}->{strings[name]}{protos[proto]}")

    found = set()
    for i in range(class_count):
        definition = ints(class_at + 32 * i, 8)
        found.add(types[definition[0]])
        at = definition[6]
        if not at:
            continue
        counts = []
        for _ in range(4):
            count, at = uleb128(data, at)
            counts.append(count)
        for _ in range(2 * (counts[0] + counts[1])):
            _, at = uleb128(data, at)
        for count in counts[2:]:
            method = 0
            for _ in range(count):
                step, at = uleb128(data, at)
                method += step
                found.add(signatures[method])
                _, at = uleb128(data, at)
                _, at = uleb128(data, at)
    return found


def matches(rule, code):
    name = re.sub(r"^[HSP]*(?=[L\[])", "", rule).lstrip("[")
    # 합성 람다의 번호는 R8이 다시 붙여, 담은 클래스가 있으면 남김
    owner, synthetic, _ = name.partition("$$ExternalSynthetic")
    return name in code or (synthetic and f"{owner};" in code)


def main(apk, *profiles):
    code = set()
    with zipfile.ZipFile(apk) as archive:
        for name in archive.namelist():
            if re.fullmatch(r"classes\d*\.dex", name):
                code |= read_dex(archive.read(name))
    for path in profiles:
        with open(path, encoding="utf-8") as file:
            rules = file.read().splitlines()
        kept = [rule for rule in rules if matches(rule, code)]
        with open(path, "w", encoding="utf-8") as file:
            file.write("\n".join(kept) + "\n")
        print(f"{path}: {len(rules)}줄에서 {len(kept)}줄")


if __name__ == "__main__":
    main(*sys.argv[1:])
