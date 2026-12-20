"""seed_ios.py <기기> <언어> <그림> mood 뒤에 돌려 스토어 캡처용 견본을 다듬는다.

쓰는 법(앱을 끈 뒤): python3 -I scripts/store/seed_extra.py <앱 DB 경로> <27일 장소 이름>
기분과 장소를 정하고 견본 사진의 백업 기록을 넣는다.
견본만 쓰는 시뮬레이터에서만 돌린다.
"""
import sqlite3, sys, uuid, random
db = sqlite3.connect(sys.argv[1]); place = sys.argv[2]
r = random.Random(3)
new = ['excited','proud','calm','bored','excited','proud']
for (i,) in db.execute("select id from entry where date>='2026-10-01' and date<'2026-11-14' and date not in ('2026-11-08','2026-11-07')").fetchall():
    if r.random() < 0.3: db.execute("update entry set mood=? where id=?", (r.choice(new), i))
fix = {"2026-11-27":"excited","2026-11-26":"good","2026-11-25":"good","2026-11-23":"laugh","2026-11-22":"sad","2026-11-21":"calm","2026-11-20":"proud","2026-11-13":"excited","2026-11-12":"calm","2026-11-11":"tired","2026-11-10":"proud","2026-11-09":"bored","2026-11-05":"anxious","2026-10-22":"annoyed"}
for d, m in fix.items(): db.execute("update entry set mood=? where date=?", (m, d))
db.execute("update entry set place_name=? where date='2026-11-27'", (place,))
db.execute("insert or replace into backup_media select 'store-sample', sha256, 'sample-'||sha256, max(byte_size), 1795000000000 from media group by sha256")
db.commit()
print(db.execute("select count(*) from entry").fetchone()[0], "편")
