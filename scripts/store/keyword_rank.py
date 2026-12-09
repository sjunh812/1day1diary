#!/usr/bin/env python3
"""App Store·Play 일기 검색어 순위를 뽑아 기록하고 보기 쉬운 요약을 만든다.

App Store는 iTunes 검색 API 앞 200개, Play는 웹 검색 결과 앞 30개 안에서 순위를 찾는다.
API 순서는 실제 화면과 조금 다를 수 있어 흐름만 본다(docs/store/listing.md).

쓰는 법: python3 -I scripts/store/keyword_rank.py [--out ~/Documents/diary-rank]
결과: <out>/history.jsonl(하루 한 줄), <out>/latest.md, <out>/<날짜>.md
"""

import argparse
import datetime
import json
import os
import re
import time
import urllib.parse
import urllib.request

APP_STORE_ID = 6835116731
PLAY_ID = "org.sjhstudio.diary"
APP_STORE_LIMIT = 200
USER_AGENT = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)"
PAUSE = 1.0

# 나라: (App Store 나라, Play 언어, Play 나라, 검색어)
KEYWORDS = {
    "한국": ("kr", "ko", "KR", [
        "일기", "일기장", "일기앱", "일기 앱", "일기어플", "다이어리",
        "감정일기", "감정 일기", "기분일기", "기분 일기", "사진일기", "비밀일기장",
        "하루일기", "한줄일기", "하루 한줄 일기", "일기쓰기", "감사일기",
        "심플 일기", "무료 일기장", "매일 일기", "1일 1일기",
    ]),
    "일본": ("jp", "ja", "JP", ["日記", "日記帳", "日記アプリ", "シンプル日記", "一行日記", "気分日記"]),
    "미국": ("us", "en", "US", ["diary", "journal", "diary with lock", "mood journal", "simple diary", "daily journal"]),
}


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=30) as response:
        return response.read().decode("utf-8", "replace")


def app_store_rank(term, country):
    query = urllib.parse.urlencode({"term": term, "country": country, "entity": "software", "limit": APP_STORE_LIMIT})
    results = json.loads(fetch(f"https://itunes.apple.com/search?{query}"))["results"]
    ids = [r.get("trackId") for r in results]
    rank = ids.index(APP_STORE_ID) + 1 if APP_STORE_ID in ids else None
    top = [r.get("trackName", "") for r in results[:3]]
    return rank, len(ids), top


def play_rank(term, language, country):
    query = urllib.parse.urlencode({"q": term, "c": "apps", "hl": language, "gl": country})
    html = fetch(f"https://play.google.com/store/search?{query}")
    ids = list(dict.fromkeys(re.findall(r"details\?id=([\w.]+)", html)))
    rank = ids.index(PLAY_ID) + 1 if PLAY_ID in ids else None
    return rank, len(ids), ids[:3]


def safely(call, *args):
    try:
        return call(*args)
    except Exception as error:  # 한 검색어가 막혀도 나머지는 뽑음
        return None, 0, [f"실패: {type(error).__name__}"]


def collect():
    rows = []
    for nation, (store_country, language, play_country, terms) in KEYWORDS.items():
        for term in terms:
            ios, ios_seen, ios_top = safely(app_store_rank, term, store_country)
            time.sleep(PAUSE)
            play, play_seen, play_top = safely(play_rank, term, language, play_country)
            time.sleep(PAUSE)
            rows.append({
                "nation": nation, "term": term,
                "ios": ios, "ios_seen": ios_seen, "ios_top": ios_top,
                "play": play, "play_seen": play_seen, "play_top": play_top,
            })
    return rows


def label(rank, seen):
    if rank:
        return str(rank)
    return f"{seen}위 밖" if seen else "실패"


def change(now, before):
    if before is None:
        return ""
    if now and before:
        diff = before - now
        return f" ▲{diff}" if diff > 0 else (f" ▼{-diff}" if diff < 0 else "")
    if now and not before:
        return " 새로 들어옴"
    if before and not now:
        return " 빠짐"
    return ""


def report(day, rows, previous):
    before = {(r["nation"], r["term"]): r for r in previous.get("rows", [])} if previous else {}
    lines = [f"# 일기 검색어 순위 {day}", ""]
    if previous:
        lines += [f"전날({previous['date']})과 견준 변화는 ▲(오름)·▼(내림)으로 적었다.", ""]
    lines += ["App Store는 검색 API 앞 200개, Play는 웹 검색 앞 30개 안의 순위다. 실제 화면과 조금 다를 수 있다.", ""]
    for nation in KEYWORDS:
        lines += [f"## {nation}", "", "| 검색어 | App Store | Play | App Store 1위 |", "| --- | --- | --- | --- |"]
        for r in (r for r in rows if r["nation"] == nation):
            old = before.get((nation, r["term"]), {})
            ios = label(r["ios"], r["ios_seen"]) + change(r["ios"], old.get("ios") if old else None)
            play = label(r["play"], r["play_seen"]) + change(r["play"], old.get("play") if old else None)
            top = r["ios_top"][0] if r["ios_top"] else ""
            lines.append(f"| {r['term']} | {ios} | {play} | {top} |")
        lines.append("")
    ios_in = sum(1 for r in rows if r["ios"])
    play_in = sum(1 for r in rows if r["play"])
    lines += ["## 한눈에", "", f"- 검색어 {len(rows)}개 중 App Store 200위 안 {ios_in}개, Play 30위 안 {play_in}개", ""]
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default=os.path.expanduser("~/Documents/diary-rank"))
    out = os.path.expanduser(parser.parse_args().out)
    os.makedirs(out, exist_ok=True)
    history = os.path.join(out, "history.jsonl")
    previous = None
    day = datetime.date.today().isoformat()
    if os.path.exists(history):
        with open(history, encoding="utf-8") as f:
            entries = [json.loads(line) for line in f if line.strip()]
        earlier = [e for e in entries if e["date"] < day]
        previous = earlier[-1] if earlier else None
    rows = collect()
    with open(history, "a", encoding="utf-8") as f:
        f.write(json.dumps({"date": day, "rows": rows}, ensure_ascii=False) + "\n")
    text = report(day, rows, previous)
    for name in (f"{day}.md", "latest.md"):
        with open(os.path.join(out, name), "w", encoding="utf-8") as f:
            f.write(text)
    print(text)


if __name__ == "__main__":
    main()
