"""견본 기기의 앱 설정 파일(DataStore Preferences)에 스크린샷용 상태를 넣는다.

쓰는 법(앱을 끈 뒤, <설정 폴더>는 <앱 컨테이너>/Library/Application Support):
  python3 -I scripts/store/seed_prefs.py backup <설정 폴더>/device/backup.preferences_pb
  python3 -I scripts/store/seed_prefs.py welcome <설정 폴더>/datastore/welcome.preferences_pb
  python3 -I scripts/store/seed_prefs.py settings <설정 폴더>/datastore/settings.preferences_pb
  python3 -I scripts/store/seed_prefs.py badges_seen <설정 폴더>/datastore/badges.preferences_pb
settings: 피드와 다섯 줄 미리보기로 시작한다.
backup: "오늘 오전 8:10 백업" 상태(구글 로그인 없이 백업 화면을 찍으려고). 실제 드라이브에는 아무것도 올라가지 않는다.
welcome: 한 번만 뜨는 맥락 팁을 본 것으로 둔다. 찍는 날에 따라 안내 줄이 끼어 언어마다 장이 달라지지 않게.
badges_seen: 받은 배지는 두고 새 배지 표시만 지운다. 앱을 한 번 켜서 배지를 센 뒤에 돌린다.
견본만 쓰는 시뮬레이터에서만 돌린다.
"""
import datetime
import os
import sys

# ContextTip id(shared/core/model Welcome.kt)
TIPS = ["insight_open", "home_list_style", "photo_reorder", "auto_fill", "home_full_preview", "home_full_preview_kept"]


def varint(n):
    out = b""
    while True:
        b = n & 0x7F
        n >>= 7
        if n:
            out += bytes([b | 0x80])
        else:
            return out + bytes([b])


def ld(field, data):
    return varint(field << 3 | 2) + varint(len(data)) + data


# preferences.proto Value 필드 번호
FIELD = {"bool": 1, "int": 3, "long": 4, "str": 5, "set": 6}


def entry(key, kind, value):
    field = FIELD[kind]
    if kind == "str":
        val = ld(field, value.encode())
    elif kind == "set":
        val = ld(field, b"".join(ld(1, s.encode()) for s in value))
    else:
        val = varint(field << 3) + varint(int(value))
    return ld(1, ld(1, key.encode()) + ld(2, val))


def backup():
    t = int(datetime.datetime.now().replace(hour=8, minute=10, second=0, microsecond=0).timestamp() * 1000)
    return [("account_key", "str", "store-sample"), ("account_label", "str", "견본"), ("auto_enabled", "bool", True),
            ("last_success_at", "long", t), ("last_attempt_at", "long", t), ("photos_not_backed_up", "int", 0)]


def welcome():
    return [
        ("letter_seen", "bool", True),
        ("onboarding_done", "bool", True),
        ("tips_seen", "set", TIPS),
        ("intros_seen", "set", ["mood_themes", "export", "badges"]),
    ]


def settings():
    return [
        ("font", "str", "pretendard"),
        ("list_style", "str", "feed"),
        ("preview_length", "str", "five"),
        ("preview_chosen", "bool", True),
    ]


def read_varint(data, at):
    value = shift = 0
    while True:
        byte = data[at]
        at += 1
        value |= (byte & 0x7F) << shift
        shift += 7
        if byte < 0x80:
            return value, at


def without(data, keys):
    """항목은 모두 길이가 붙은 1번 필드이고, 그 안의 1번 필드가 키"""
    out, at = b"", 0
    while at < len(data):
        size, body = read_varint(data, at + 1)
        length, key = read_varint(data, body + 1)
        if data[key:key + length].decode() not in keys:
            out += data[at:body + size]
        at = body + size
    return out


kind, path = sys.argv[1], sys.argv[2]
if kind == "badges_seen":
    if os.path.exists(path):
        with open(path, "rb") as source:
            kept = without(source.read(), {"fresh", "noticed"})
        with open(path, "wb") as output:
            output.write(kept)
    sys.exit()
os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
values = {"backup": backup, "welcome": welcome, "settings": settings}[kind]()
with open(path, "wb") as output:
    output.write(b"".join(entry(*item) for item in values))
