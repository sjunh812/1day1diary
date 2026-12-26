# 스토어 등록 문구

[2.8.0 (64) 제출 기록과 검색 분석](2.8.0/README.md) · [Play](2.8.0/play.json) · [App Store](2.8.0/apple.json) · [맞춤 페이지](2.8.0/custom-pages.json) · [출시 노트](2.8.0/release-notes.txt) · [공개 후 적용할 홈 카드](2.8.0/remote-config.json)

## 2.7.0까지의 기록

아래 문구와 제작 절차는 2.7.0까지의 기록이다. 이전 제출 당시의 이미지는 해당 시점의 Git 기록에서 확인한다. 출시 나라는 Play 116곳, App Store 123곳이다.

홍보 문구, 간단한 설명, 자세한 설명, 맞춤 페이지 글, 스크린샷은 2.7.0에 맞춘 새 글과 그림이다. 2026-12-16 두 스토어에 넣고 앱 2.7.0 (63)과 함께 심사에 냈다. App Store 맞춤 페이지 네 개도 같은 날 따로 심사에 냈다. 2.6.0 문구는 git 기록에 있다.

- 없는 기능(위젯, 동기화, 스티커)과 순위·수상·할인 표현은 쓰지 않는다(Play 메타데이터 정책).
- 한국어·영어·일본어 말고 여섯 언어(중국어 번체·간체, 스페인어, 포르투갈어, 독일어, 프랑스어)는 맨 아래 "다른 언어"에 모았다. 원어민 검수 전이다.

## 이름

| 칸 | 한국어 | 영어(미국) | 영어(영국) | 일본어 |
| --- | --- | --- | --- | --- |
| Play 이름(30자) | 1일 1일기 - 간편하게 매일 쓰는 일기장, 다이어리 | 1 Day 1 Diary - Simple Journal | (영어 미국과 같음) | 1日1日記 - 毎日かんたん日記帳・ダイアリー |
| App Store 이름(30자) | 1일 1일기 - 간편하게 매일 쓰는 일기장, 다이어리 | 1Day1Diary - Diary with Lock | 1Day1Diary: Diary with Lock | 1日1日記 - 毎日かんたん日記帳 |
| App Store 부제(30자) | 기분 하나로 쌓아가는 감정 일기 | Daily journal & mood tracker | Daily journal & mood tracker | 気分ひとつで続ける感情日記 |

- Play 이름은 2026-12-03에 바꿨다(아래 "검색어 손보기"). App Store 이름과 부제는 2.4.1 (55) 제출 기록을 따랐다. 2026-12-20에 Apple 조회 API로 한국·미국·영국·일본의 2.7.0 이름을 확인했다.
- 한국어 이름에는 "일기장"과 "다이어리"를 넣고, 부제에는 기분을 고르는 기능을 담았다.
- App Store에서는 영어 "1 Day 1 Diary"와 일본어 「1日1日記」를 다른 앱이 이미 써서 그 이름만으로는 넣을 수 없다. 그래서 "브랜드 - 한 줄 소개" 꼴로 늘렸고, 영어 브랜드는 붙여 쓴 "1Day1Diary"다(`docs/DECISIONS.md` 2026-11-16).
- App Store는 한 앱 안에서도 현지화마다 이름이 달라야 한다. 영국 영어는 미국 영어와 같은 이름을 넣으면 "이미 사용 중"으로 거절돼 쌍점 꼴로 썼다. 호주·캐나다 영어 현지화도 같은 까닭으로 두지 않는다. 호주·뉴질랜드는 영국 영어를, 캐나다는 미국 영어를 보여준다.
- 영국 영어는 싱가포르·홍콩·말레이시아·인도·필리핀·남아공·UAE·이스라엘·나이지리아·케냐·파키스탄의 기본 언어이고, 호주·뉴질랜드·한국의 추가 언어다([App Store 현지화 표](https://developer.apple.com/help/app-store-connect/reference/app-store-localizations)). 설명·홍보 문구·URL은 미국 영어와 같고, 스크린샷은 미국 영어 그림을 이어받는다.

## 간단한 설명

Play 80자 칸이다.

- 한국어: 쓸 말 없는 날에는 기분만, 할 말 많은 날에는 사진까지. 한 줄부터 부담 없이 쓰는 감정 일기장
- 영어: Nothing to say? Just pick a mood. A lot to say? Add photos. A diary made easy.
- 일본어: 書くことがない日は気分だけ。たくさんある日は写真も一緒に。1行から気軽に書ける気分日記です。

정한 까닭:

- 쓸 말이 없는 날과 많은 날을 나란히 두어, 어떤 날이든 쓸 수 있다는 것을 보여준다.
- 많이 찾는 말인 "감정 일기장"(일본어 気分日記)으로 끝낸다.
- 드라이브 백업과 잠금은 짧게 줄이면 뜻이 흐려져 자세한 설명에서 다룬다.

## 자세한 설명

Play는 목록 태그를 받지 않아 줄머리표(•)로 쓰고 묶음 제목만 `<b>`로 굵게 한다. 광고 위치는 Play의 "광고 포함" 표시가 알려주므로 뺀다. 복원 합치기와 예전 버전 안내도 넣지 않는다. 두 스토어가 같은 글이고, App Store에는 끝에 구독 안내와 약관 줄이 붙는다.

설명을 물려받는 맞춤 등록정보 8개도 함께 바뀐다.

### 한국어

```text
며칠 쓰다 그만둔 일기장, 하나쯤 있지 않나요?
1일 1일기는 한 줄만 써도 되는 일기장이에요.
쓸 말이 없는 날엔 기분만 고르고, 할 말이 많은 날엔 사진과 함께 길게 써보세요.

<b>짧게 써도 되는 일기</b>
• 오늘 기분을 15가지 중에서 골라 감정 일기로 남겨요.
• 사진을 한 편에 10장까지 넣어 사진 일기로 간직해요.
• 오늘 날씨와 지금 있는 장소를 자동으로 넣을 수 있어요.
• 쓰다가 나가도 임시 저장돼요.

<b>꾸준히 쓰는 재미</b>
• 첫 일기부터 한 달 개근까지, 일기를 쓰며 배지를 모아요.
• 며칠째 이어 썼는지 보고 친구에게 자랑할 수도 있어요.
• 원하는 시간에 일기 쓰기 알림을 받아요.

<b>다시 보는 지난날</b>
• 한 달 동안의 기분을 달력 한 장으로 봐요.
• 어떤 기분이 많았는지 주별·월별·연별로 돌아봐요.
• 예전에 쓴 일기는 검색으로 금방 찾아요.
• 실수로 삭제한 일기도 30일 안에 복원할 수 있어요.

<b>나만 보는 비밀 일기</b>
• 비밀번호나 생체인증으로 잠가요.
• 회원가입 없이 바로 쓰고, 일기와 사진은 내 구글 드라이브에 백업해요.
• 기기를 바꿔도 백업을 복원해 이어서 쓸 수 있어요.
• PDF나 텍스트 파일로 내보내 따로 보관할 수도 있어요.

<b>내 취향대로</b>
• 기분 테마 9가지와 테마 색 7가지, 다양한 글꼴로 나만의 일기장을 꾸며요. 기분 테마 4가지는 Plus 전용이에요.
• 글자 색과 형광펜으로 중요한 부분을 표시해요.
• 태블릿에서는 목록과 일기를 나란히 봐요.

<b>Plus(연·월 구독)</b>
• 광고 없이 쓰고, 사진은 한 편에 30장까지 넣어요.
• 기분 테마 4가지를 더 쓰고, 테마 색도 직접 골라요.
• 체크리스트와 고급 통계, 책처럼 꾸민 PDF를 쓸 수 있어요.
• 광고만 없애고 싶다면 한 번만 결제하는 광고 제거도 있어요.

문의: sjunh812@naver.com
```

### 영어

```text
Ever started a diary and given up a few days later?
1Day1Diary is happy with a single line.
On quiet days, just pick a mood. On big days, add photos and write as much as you like.

<b>Keep it short</b>
• Pick from 15 moods and turn your day into a mood journal.
• Add up to 10 photos per entry and keep a photo diary.
• Have today's weather and your location filled in for you.
• Leave halfway through, and your draft is saved.

<b>Keep it going</b>
• Collect badges, from your first entry to a perfect month.
• See how many days in a row you've written, and share your streak with friends.
• Get a reminder at the time you choose.

<b>Look back</b>
• See a whole month of moods on one calendar.
• Find out which moods came up most by week, month, and year.
• Search for an old entry and find it in seconds.
• Deleted something by mistake? Restore it within 30 days.

<b>For your eyes only</b>
• Lock your diary with a passcode or biometrics.
• Start without signing up, and back up entries and photos to your own Google Drive.
• Switching devices? Restore your backup and pick up where you left off.
• Export your diary as a PDF or text file to keep a copy.

<b>Make it yours</b>
• Choose from 9 mood themes, 7 theme colors, and a variety of fonts. 4 of the mood themes come with Plus.
• Mark what matters with text color and highlights.
• On tablets, see your list and entry side by side.

<b>Plus (yearly or monthly subscription)</b>
• Write without ads and add up to 30 photos per entry.
• Get 4 more mood themes and pick any theme color you like.
• Use checklists, advanced stats, and PDFs designed like a book.
• Just want to remove ads? There's a one-time purchase too.

Contact: sjunh812@naver.com
```

### 일본어

```text
数日でやめてしまった日記帳、ひとつくらいありませんか？
1日1日記は、1行だけでもいい日記帳です。
書くことがない日は気分を選ぶだけ。たくさんある日は、写真と一緒にじっくり書いてみてください。

<b>短くてもいい日記</b>
• 今日の気分を15種類から選んで、気分日記にできます。
• 写真は1件に10枚まで。写真日記としても使えます。
• 今日の天気と今いる場所を自動で入れられます。
• 途中で閉じても、下書きが残ります。

<b>続ける楽しみ</b>
• はじめての日記からひと月皆勤まで、書きながらバッジを集められます。
• 何日続けて書いたかを見て、友だちにシェアできます。
• 好きな時間に、日記を書くお知らせが届きます。

<b>ふりかえる</b>
• ひと月分の気分を、カレンダー1枚で見られます。
• どんな気分が多かったか、週・月・年ごとにわかります。
• 昔の日記も、検索ですぐに見つかります。
• 間違えて削除した日記も、30日以内なら復元できます。

<b>自分だけの鍵付き日記</b>
• パスコードや生体認証でロックできます。
• 会員登録なしですぐに書けて、日記と写真は自分のGoogleドライブにバックアップできます。
• 機種変更しても、バックアップを復元して続きから書けます。
• PDFやテキストファイルにエクスポートして保管できます。

<b>自分好みに</b>
• 気分テーマ9種類、テーマカラー7色、さまざまなフォントから選べます。気分テーマのうち4種類はPlus専用です。
• 文字色やマーカーで、大事なところを目立たせられます。
• タブレットでは、一覧と日記が並んで表示されます。

<b>Plus（年額・月額サブスクリプション）</b>
• 広告なしで使えて、写真は1件に30枚まで入れられます。
• 気分テーマが4種類増え、テーマカラーも自由に選べます。
• チェックリスト、詳しい統計、本のようなデザインのPDFを使えます。
• 広告だけを消したい方には、1回の購入で使える広告削除もあります。

お問い合わせ: sjunh812@naver.com
```

## App Store 홍보 문구

170자 칸이다. 심사 없이 바꿀 수 있지만 다른 버전이 심사 중이면 배포 중인 버전 칸은 잠긴다. 검색 순위에는 쓰이지 않고 제품 페이지 맨 위에 보인다([Apple 검색 안내](https://developer.apple.com/app-store/search/)). 설명 첫 줄과 화면에 이어 보이므로 같은 말이 두 번 나오지 않게 한다.

일기를 쓰면 배지가 모인다는 것을 앞세운다. 다른 언어는 원어민 검수 전이다.

```text
일기를 쓰다 보면 개성 넘치는 배지가 하나둘 모여요.
첫 일기, 한 달 개근, 첫눈 온 날.
다음에는 어떤 배지를 받게 될까요?
```

```text
Keep writing, and the badges start to add up.
Your first entry. A perfect month. The first snow.
Which one will you earn next?
```

```text
日記を書いていると、バッジが少しずつ増えていきます。
はじめての日記、ひと月皆勤、初雪の日。
次はどんなバッジがもらえるでしょう？
```

## App Store 설명

Play 자세한 설명에서 `<b>`를 빼 묶음 제목을 그대로 두고, "태블릿"을 "iPad"로 바꿨다. 본문 다음 줄에 문의 주소, 그 아래에 구독 안내와 약관 줄을 붙여 한 칸에 넣는다.

- 구독 앱은 설명에 이용약관 링크가 있어야 한다(App Store 심사 지침 3.1.2). Day One, Daylio, Journey, Diarium, 꼬박일기처럼 설명 끝에 이용약관과 처리방침 주소를 적고, 사용권 계약(EULA) 칸은 비워 Apple 표준 사용권 계약을 쓴다.
- 약관·처리방침 주소는 한국어만 한국어 페이지이고, 나머지 언어는 모두 영어 번역본(`/en/1day1diary/terms/`, `/en/1day1diary/privacy/`)이다.

### 한국어

```text
며칠 쓰다 그만둔 일기장, 하나쯤 있지 않나요?
1일 1일기는 한 줄만 써도 되는 일기장이에요.
쓸 말이 없는 날엔 기분만 고르고, 할 말이 많은 날엔 사진과 함께 길게 써보세요.

짧게 써도 되는 일기
• 오늘 기분을 15가지 중에서 골라 감정 일기로 남겨요.
• 사진을 한 편에 10장까지 넣어 사진 일기로 간직해요.
• 오늘 날씨와 지금 있는 장소를 자동으로 넣을 수 있어요.
• 쓰다가 나가도 임시 저장돼요.

꾸준히 쓰는 재미
• 첫 일기부터 한 달 개근까지, 일기를 쓰며 배지를 모아요.
• 며칠째 이어 썼는지 보고 친구에게 자랑할 수도 있어요.
• 원하는 시간에 일기 쓰기 알림을 받아요.

다시 보는 지난날
• 한 달 동안의 기분을 달력 한 장으로 봐요.
• 어떤 기분이 많았는지 주별·월별·연별로 돌아봐요.
• 예전에 쓴 일기는 검색으로 금방 찾아요.
• 실수로 삭제한 일기도 30일 안에 복원할 수 있어요.

나만 보는 비밀 일기
• 비밀번호나 생체인증으로 잠가요.
• 회원가입 없이 바로 쓰고, 일기와 사진은 내 구글 드라이브에 백업해요.
• 기기를 바꿔도 백업을 복원해 이어서 쓸 수 있어요.
• PDF나 텍스트 파일로 내보내 따로 보관할 수도 있어요.

내 취향대로
• 기분 테마 9가지와 테마 색 7가지, 다양한 글꼴로 나만의 일기장을 꾸며요. 기분 테마 4가지는 Plus 전용이에요.
• 글자 색과 형광펜으로 중요한 부분을 표시해요.
• iPad에서는 목록과 일기를 나란히 봐요.

Plus(연·월 구독)
• 광고 없이 쓰고, 사진은 한 편에 30장까지 넣어요.
• 기분 테마 4가지를 더 쓰고, 테마 색도 직접 골라요.
• 체크리스트와 고급 통계, 책처럼 꾸민 PDF를 쓸 수 있어요.
• 광고만 없애고 싶다면 한 번만 결제하는 광고 제거도 있어요.

문의: sjunh812@naver.com

Plus 구독 안내
• 고른 기간(1년 또는 1개월)마다 자동으로 갱신돼요. 갱신 24시간 전까지 해지하지 않으면 다음 기간 요금이 결제돼요.
• 구독 관리와 해지는 설정 > Apple 계정 > 구독에서 할 수 있어요.

이용약관: https://sjunh812.pages.dev/1day1diary/terms/
개인정보처리방침: https://sjunh812.pages.dev/1day1diary/privacy/
```

### 영어

```text
Ever started a diary and given up a few days later?
1Day1Diary is happy with a single line.
On quiet days, just pick a mood. On big days, add photos and write as much as you like.

Keep it short
• Pick from 15 moods and turn your day into a mood journal.
• Add up to 10 photos per entry and keep a photo diary.
• Have today's weather and your location filled in for you.
• Leave halfway through, and your draft is saved.

Keep it going
• Collect badges, from your first entry to a perfect month.
• See how many days in a row you've written, and share your streak with friends.
• Get a reminder at the time you choose.

Look back
• See a whole month of moods on one calendar.
• Find out which moods came up most by week, month, and year.
• Search for an old entry and find it in seconds.
• Deleted something by mistake? Restore it within 30 days.

For your eyes only
• Lock your diary with a passcode or biometrics.
• Start without signing up, and back up entries and photos to your own Google Drive.
• Switching devices? Restore your backup and pick up where you left off.
• Export your diary as a PDF or text file to keep a copy.

Make it yours
• Choose from 9 mood themes, 7 theme colors, and a variety of fonts. 4 of the mood themes come with Plus.
• Mark what matters with text color and highlights.
• On iPad, see your list and entry side by side.

Plus (yearly or monthly subscription)
• Write without ads and add up to 30 photos per entry.
• Get 4 more mood themes and pick any theme color you like.
• Use checklists, advanced stats, and PDFs designed like a book.
• Just want to remove ads? There's a one-time purchase too.

Contact: sjunh812@naver.com

About Plus
• Renews automatically every year or month, depending on your plan, unless canceled at least 24 hours before the renewal date.
• Manage or cancel in Settings > Apple Account > Subscriptions.

Terms of Use: https://sjunh812.pages.dev/en/1day1diary/terms/
Privacy Policy: https://sjunh812.pages.dev/en/1day1diary/privacy/
```

### 일본어

```text
数日でやめてしまった日記帳、ひとつくらいありませんか？
1日1日記は、1行だけでもいい日記帳です。
書くことがない日は気分を選ぶだけ。たくさんある日は、写真と一緒にじっくり書いてみてください。

短くてもいい日記
• 今日の気分を15種類から選んで、気分日記にできます。
• 写真は1件に10枚まで。写真日記としても使えます。
• 今日の天気と今いる場所を自動で入れられます。
• 途中で閉じても、下書きが残ります。

続ける楽しみ
• はじめての日記からひと月皆勤まで、書きながらバッジを集められます。
• 何日続けて書いたかを見て、友だちにシェアできます。
• 好きな時間に、日記を書くお知らせが届きます。

ふりかえる
• ひと月分の気分を、カレンダー1枚で見られます。
• どんな気分が多かったか、週・月・年ごとにわかります。
• 昔の日記も、検索ですぐに見つかります。
• 間違えて削除した日記も、30日以内なら復元できます。

自分だけの鍵付き日記
• パスコードや生体認証でロックできます。
• 会員登録なしですぐに書けて、日記と写真は自分のGoogleドライブにバックアップできます。
• 機種変更しても、バックアップを復元して続きから書けます。
• PDFやテキストファイルにエクスポートして保管できます。

自分好みに
• 気分テーマ9種類、テーマカラー7色、さまざまなフォントから選べます。気分テーマのうち4種類はPlus専用です。
• 文字色やマーカーで、大事なところを目立たせられます。
• iPadでは、一覧と日記が並んで表示されます。

Plus（年額・月額サブスクリプション）
• 広告なしで使えて、写真は1件に30枚まで入れられます。
• 気分テーマが4種類増え、テーマカラーも自由に選べます。
• チェックリスト、詳しい統計、本のようなデザインのPDFを使えます。
• 広告だけを消したい方には、1回の購入で使える広告削除もあります。

お問い合わせ: sjunh812@naver.com

Plusについて
• 更新日の24時間前までに解約しない限り、選んだ期間（1年または1か月）ごとに自動更新されます。
• 管理と解約は「設定」>「Apple アカウント」>「サブスクリプション」から行えます。

利用規約: https://sjunh812.pages.dev/en/1day1diary/terms/
プライバシーポリシー: https://sjunh812.pages.dev/en/1day1diary/privacy/
```

## App Store 키워드

100자 칸이다. 띄어쓰기 없이 쉼표로만 나눈다([Apple 검색 안내](https://developer.apple.com/app-store/search/)). 2.3.0에서 여덟 언어를 다시 넣었다.

- App Store는 이름·부제·키워드 낱말을 합쳐 검색하므로 이름·부제에 있는 낱말은 되풀이하지 않는다. "일기장"은 이름에서 잡힌다.
- 이름의 "1일기"와 "1Day1Diary"는 한 덩어리라 "일기"와 "diary"는 키워드에 둔다.
- 붙여 쓴 검색어(한줄일기, 비밀일기장 등)는 낱말을 합쳐 잡아준다는 보장이 없어 따로 넣는다.
- 캘린더·백업처럼 일기를 찾는 사람이 잘 치지 않는 말은 뺐다.
- 글자 수는 글자로 센다. 한국어 215바이트, 일본어 175바이트가 통과했다.

한국어:

```text
일기,다이어리,일기앱,한줄일기,감정일기,기분일기,사진일기,비밀일기,감사일기,하루일기,일기쓰기,감정기록,기분기록,잠금일기,비밀일기장,감정,기분,기록,사진,한줄,잠금,비밀,메모,감사
```

영어(미국):

```text
diary,mood,tracker,log,feelings,emotions,photo,private,secret,lock,gratitude,notes,memories,reflect
```

영어(영국). 한국·대만·홍콩·멕시코·브라질·독일·프랑스·호주에서 그 나라 언어와 함께 검색되는 유일한 영어 칸이라 핵심 낱말을 넣는다. 미국 영어와 영국 영어를 함께 검색하는 나라는 없어 겹쳐도 손해가 없다.

```text
diary,mood,tracker,log,feelings,emotions,photo,private,secret,lock,gratitude,notes,memories,writing
```

일본어:

```text
ダイアリー,日記アプリ,気分日記,感情日記,一行日記,写真日記,鍵付き日記,感謝日記,絵日記,気分,感情,記録,写真,一行,メモ,ロック,感謝,振り返り,日常,手帳,ライフログ,バックアップ
```

2.2.1 출시 뒤 한국 순위(iTunes 검색 API, 2026-11-28): 일기장 57, 한줄일기 52, 비밀일기 112, 감정일기 139, 사진일기 157, 일기·다이어리·기분일기·일기앱·감정기록은 200위 밖. 2.3.0 뒤 순위와 2.4.1 안은 아래 "검색어 손보기".

## 검색어 손보기

2026-12-03에 정했다. Play 여덟 언어는 그날 검토에 보냈다(제목, 간단한 설명, 자세한 설명 첫 줄). App Store 이름·부제·키워드는 새 버전을 제출할 때만 바뀐다. 그래서 2.4.0 (54)가 승인된 뒤 메타데이터만 바꾼 2.4.1 (55)로 낸다. 홍보 문구는 심사 중인 2.4.0 칸에 넣었다.

### 무엇이 문제였나

App Store 순위(iTunes 검색 API, limit=200, 2026-12-03):

| 나라 | 검색어와 우리 순위 |
| --- | --- |
| 한국 | 1일 1일기 1, 무료 일기장 4, 하루 한줄 일기 12, 심플 일기 12, 일기 습관 33, 매일 일기 39, 비밀일기장 41, 일기쓰기 53, 일기장 68, 기분일기 68, 하루일기 82, 비밀일기 96, 한줄일기 145, 감정 일기(띄움) 162, 사진일기 184 |
| 한국 | 일기, 다이어리, 일기앱, 감정일기(붙임), 감사일기, 저널: 200위 밖 |
| 미국·영국 | diary, journal, diary with lock, mood tracker 등 12개: 200위 밖 |
| 일본 | 日記, 日記帳, 日記アプリ, 一行日記 등 11개: 200위 밖 |
| 대만·멕시코·브라질·독일·프랑스 | 그 나라 대표 검색어(日記, diario, diário, tagebuch, journal intime 등): 200위 밖 |

Play(웹 검색 결과 앞 30개, 2026-12-03): 여덟 언어 대표 검색어 모두 30위 안에 없다. "1일 1일기"만 1위다.

- API 순서는 받는 개수에 따라 달라 실제 화면과 같지 않다. 큰 흐름만 본다.
- 매일 순위는 `python3 -I scripts/store/keyword_rank.py`로 뽑아 `~/Documents/diary-rank/`에 쌓는다(밤 10시 예약 작업, 2026-12-09부터).
- 한국 "일기"는 키워드 칸에 있는데도 200위 밖이다. 이름의 "1일기"는 한 덩어리라 "일기"로 잡히지 않는다.
- 상위 앱은 이름에 그 나라 대표 낱말을 한 낱말로 둔다: 꼬박일기 - 일기, 일기장, 기분일기장, 다이어리 / Daily Journal: Diary with Lock / シンプル日記 - 写真を貼れる日記帳ダイアリー / Diario Personal con Contraseña / Meu Diário com Senha / Tagebuch und Stimmungstagebuch / Journal Intime - Carnet Secret.
- 순위는 이름·키워드가 검색어와 맞는지와 다운로드·평가를 함께 본다([Apple 검색 안내](https://developer.apple.com/app-store/search/)). 우리 평가는 한국 7개라 이름을 고쳐도 평가와 다운로드가 쌓여야 오른다.

### 검색어를 고른 근거

자동완성 검색어로 그 나라 사람이 실제로 치는 말을 모았다(2026-12-03). App Store는 Apple 검색 힌트(`MZSearchHints`, 나라별 `X-Apple-Store-Front`), Play는 웹 검색창 자동완성이다.

| 나라 | 많이 치는 말 |
| --- | --- |
| 한국 | 일기장, 일기 앱, 일기어플, 감정 일기, 기분 일기, 사진 일기, 비밀 일기장, 하루 일기, 일기 쓰기 |
| 일본 | 日記帳アプリ, 日記アプリ, 鍵付き日記, シンプル日記, 気分日記, 写真日記, 日記カレンダー, 一行日記 |
| 미국 | diary with lock, private diary, mood journal, mood diary, journal app, simple diary, photo diary, daily journal |
| 대만 | 日記本, 帶密碼的日記本, 私密心情日記, 心情日記, 照片日記, 日記密碼 |
| 멕시코 | diario personal, diario con contraseña, diario secreto, diario íntimo, mi diario, diario de emociones |
| 브라질 | diário pessoal, diário secreto com senha, meu diário, diário de emoções, diário com fotos |
| 독일 | tagebuch app, tagebuch mit passwort, geheimes tagebuch, stimmungstagebuch, fototagebuch |
| 프랑스 | journal intime, journal intime avec code, journal humeur, journal secret, journal photo |

- 한국은 일기어플(이름에 쓴 앱 2개)·하루일기(2개)·일기쓰기(1개)·사진일기장(8개)처럼 찾는 사람에 비해 다투는 앱이 적은 말을 키워드에 넣었다.
- 뜻이 다른 말로 이어지는 낱말은 뺐다: 잠금(잠금화면), 메모(메모장), 일상(일상카페), 저널(저널서클).
- 카테고리는 라이프스타일 하나만 둔다. 부 카테고리는 선택 칸이라 2.6.0 판을 낼 때 생산성을 뺀다(2026-12-09 사용자 결정). 그전에는 라이프스타일(주)·생산성(부)이었다. 한국 "일기" 상위 20개 중 라이프스타일 14개, 생산성 3개다. 카테고리 낱말도 검색에 쓰인다.

### Play (2026-12-03 검토 제출)

Play에는 키워드 칸이 없다. 제목, 간단한 설명, 자세한 설명이 검색에 쓰인다. 키워드를 나열하거나 되풀이하면 메타데이터 정책 위반이다([Play 메타데이터 정책](https://support.google.com/googleplay/android-developer/answer/9898842)). 그래서 제목에는 검색어를 한두 개만, 설명에는 문장 안에 한 번씩만 둔다.

| 언어 | 제목 | 간단한 설명 |
| --- | --- | --- |
| 한국어 | 1일 1일기 - 간편하게 매일 쓰는 일기장, 다이어리 | 한 줄이면 오늘 일기 끝. 그날 기분을 골라 감정 일기로 남기고, 꾸준히 쓰는 습관을 만들어보세요. |
| 영어 | 1 Day 1 Diary - Simple Journal (그대로) | One line and today's diary is done. Pick a mood and build a daily diary habit. |
| 일본어 | 1日1日記 - 毎日かんたん日記帳・ダイアリー | 1行で今日の日記は完了。その日の気分を選んで気分日記に残し、毎日書く習慣をつくりましょう。 |
| 중국어(번체) | 1日1日記 - 心情日記・私密日記本 | 一行就寫完今天的日記。選擇當天的心情寫成心情日記，養成每天寫的習慣吧。 |
| 스페인어 | 1 Day 1 Diary: Diario personal | Tu diario en una línea. Elige tu ánimo y crea tu diario de emociones día a día. |
| 포르투갈어 | 1 Day 1 Diary: Diário pessoal | Seu diário em uma linha. Escolha o humor e crie seu diário de emoções todo dia. |
| 독일어 | 1 Day 1 Diary – Tagebuch-App | Dein Tagebuch in einer Zeile. Wähle deine Stimmung für dein Stimmungstagebuch. |
| 프랑스어 | 1 Day 1 Diary - Journal intime (그대로) | Votre journal intime en une ligne. Notez votre humeur et écrivez chaque jour. |

- 한국어 간단한 설명은 "감정 일기"를 쓴다. "기분 일기"보다 감정 일기(띄움)가 더 잡히고 경쟁 앱도 감정 일기를 쓴다. 잠금은 짧은 칸에서 빼고 습관으로 끝낸다.
- 자세한 설명 첫 줄은 "한 줄 → 감정 일기 → 사진 일기 → 습관" 흐름으로 바꿨다. 위 "자세한 설명"과 "다른 언어"에 넣은 글 그대로 있다.
- 맞춤 등록정보 8개는 기본 등록정보를 물려받아 함께 바뀌었다. 한국어 맞춤 등록정보에 남아 있던 보내지 않은 초안은 삭제했다.
- 맞춤 등록정보의 검색 키워드는 순위를 올리지 않는다. 그 검색어로 들어온 사람에게 어느 등록정보를 보여줄지만 정한다. 지금은 모두 기본 등록정보를 물려받아 방문자가 "-"다. 키워드를 더 넣어도 효과가 없어서 하지 않는다.

### App Store 2.4.1 (55)

2026-12-03 2.4.0 출시 뒤 이 값으로 2.4.1 (55)을 심사에 냈다(승인 뒤 자동 출시). 코드는 2.4.0과 같다. 새로운 기능은 2.4.0 글에서 버전 줄만 2.4.1로 바꿨다.

| 현지화 | 이름 | 부제 |
| --- | --- | --- |
| 한국어 | 1일 1일기 - 간편하게 매일 쓰는 일기장, 다이어리 (29자) | 기분 하나로 쌓아가는 감정 일기 (17자) |
| 영어(미국) | 1Day1Diary - Diary with Lock (28자) | Daily journal & mood tracker (28자) |
| 영어(영국) | 1Day1Diary: Diary with Lock (27자) | Daily journal & mood tracker (28자) |
| 일본어 | 1日1日記 - 毎日かんたん日記帳 (17자) | 気分ひとつで続ける感情日記 (13자) |
| 중국어(번체) | 1日1日記 - 心情日記・私密日記本 (18자) | 選個心情，一行寫完的照片日記 (14자) |
| 스페인어(멕시코) | 1Day1Diary: Diario personal (27자) | Diario de emociones con fotos (29자) |
| 포르투갈어(브라질) | 1Day1Diary: Diário pessoal (26자) | Diário de emoções com fotos (27자) |
| 독일어 | 1Day1Diary: Einfaches Tagebuch (그대로, 30자) | Stimmungstagebuch mit Fotos (27자) |
| 프랑스어(프랑스) | 1Day1Diary: Journal intime (26자) | Journal d’humeur avec photos (28자) |

- 한국어 부제는 "기분을 고르면 감정 일기가 쌓인다"는 앱의 쓰임을 습관과 함께 말한다. 비밀 일기는 키워드 칸에서 잡는다.
- App Store 이름은 다른 앱과도, 우리 현지화끼리도 달라야 한다. 제출 때 "이미 사용 중"이 나오면 쌍점과 줄표를 바꿔 본다.

키워드(100자, 이름·부제 낱말은 되도록 뺐다):

한국어 (97자). "일기"와 "일기장"은 사용자 결정으로 넣는다. 이름의 "1일기"가 "일기"로 잡히지 않아 키워드 칸에 둔다. 2.6.0에서 감사 일기 기능이 없는 "감사일기·감사"(200위 밖)를 빼고 "다이어리앱"을 넣는다(2026-12-09 사용자 결정).

```text
일기,일기장,일기앱,일기어플,다이어리앱,한줄일기,감정일기,기분일기,사진일기,비밀일기,비밀일기장,사진일기장,하루일기,일기쓰기,감정기록,기록,사진,비밀,무드트래커,하루,한줄,습관
```

영어(미국)·영어(영국) (93자):

```text
private,secret,photo,password,app,feelings,emotions,notes,memories,log,reflect,writing,simple
```

일본어 (90자):

```text
ダイアリー,日記アプリ,一行日記,気分日記,写真日記,鍵付き日記,シンプル日記,日記カレンダー,日記帳アプリ,写真,記録,メモ,ロック,パスワード,振り返り,習慣,手帳,ジャーナル
```

중국어(번체) (65자):

```text
寫日記,情緒日記,照片日記,密碼日記,日記本,一行日記,每日日記,日誌,手帳,記事本,情緒,紀錄,密碼,上鎖,回顧,生活紀錄,習慣
```

스페인어(멕시코) (91자):

```text
journal,ánimo,íntimo,secreto,contraseña,privado,notas,app,recuerdos,candado,escribir,hábito
```

포르투갈어(브라질) (89자):

```text
journal,humor,secreto,senha,privado,notas,app,memórias,rotina,cadeado,escrever,hábito,meu
```

독일어 (84자):

```text
journal,stimmung,gefühle,geheimes,passwort,notizen,fototagebuch,privat,app,schreiben
```

프랑스어 (80자):

```text
secret,code,carnet,émotions,notes,privé,verrou,app,souvenirs,mot de passe,écrire
```

- Apple은 이름·부제·카테고리에 있는 낱말을 키워드에 되풀이하지 말라고 한다([Apple 검색 안내](https://developer.apple.com/app-store/search/) "Don't repeat any words … included in your app name, subtitle, or category"). 글자를 아끼라는 뜻이다. 되풀이한 낱말을 어떻게 세는지는 Apple이 밝히지 않았다.
- 붙여 쓴 검색어(감정일기, 비밀일기장, Fototagebuch)는 따로 잡힌다는 보장이 없어 남긴다. 한국 "감정 일기"(띄움)는 162위, "감정일기"(붙임)는 200위 밖이라 두 꼴이 다르게 잡힌다.
- 없는 기능은 쓰지 않는다. 그림 기능이 없어 「絵日記」를, 일기를 찾는 사람이 거의 치지 않는 「バックアップ」·「備份」을 뺐다.
- 영국 영어 칸은 한국·대만·멕시코·브라질·독일·프랑스에서도 보이는 유일한 영어 칸이라 미국 영어와 같은 낱말을 둔다.
- 다섯 언어(중국어 번체·스페인어·포르투갈어·독일어·프랑스어)는 원어민 검수 전이다.

### 쓰지 않는 현지화 칸

새로 열지 않는다. 한국·대만·멕시코·브라질·독일·프랑스 스토어의 추가 언어는 영국 영어뿐이다([App Store 현지화 표](https://developer.apple.com/help/app-store-connect/reference/app-store-localizations)). 미국 스토어 추가 언어 가운데 아랍어·러시아어·베트남어는 열면 그 언어 사용자에게 그 칸의 이름과 설명이 보여 키워드만 채우는 칸으로 쓸 수 없다. 중국어 간체는 앱 화면에 간체를 더해 제대로 된 칸으로 연다(아래 "새로 열 현지화 칸"). 추가 언어 키워드가 그 스토어 검색에 쓰인다는 말도 Apple 문서에 없다.

### 새로 열 현지화 칸 (연속 기록 업데이트 때)

스페인 스토어는 스페인어(스페인)·카탈루냐어·영국 영어, 포르투갈 스토어는 포르투갈어(포르투갈)·영국 영어, 캐나다 스토어는 영어(캐나다)·프랑스어(캐나다)만 받는다([App Store 현지화 표](https://developer.apple.com/help/app-store-connect/reference/app-store-localizations)). 지금 있는 스페인어(멕시코)·포르투갈어(브라질)·프랑스어(프랑스) 칸은 이 세 스토어에 쓰이지 않는다. 그래서 앱 화면은 그 나라 말인데 스토어 페이지와 검색은 영어다. 앱 화면은 `es`·`pt`·`fr` 한 벌이라 나라와 상관없이 같은 말로 보인다.

이름·부제·키워드는 새 판을 낼 때만 고칠 수 있다. 이것만으로 판을 따로 내지 않고 연속 기록을 넣는 다음 업데이트에 함께 넣는다(2026-12-06 사용자 결정). 2.5.0 판에 네 칸을 모두 넣었다(2026-12-06).

| 현지화 | 이름 | 부제 | 키워드 |
| --- | --- | --- | --- |
| 스페인어(스페인) | 1Day1Diary - Diario personal (28자) | Diario de emociones con fotos (29자) | 스페인어(멕시코)와 같음 (91자) |
| 포르투갈어(포르투갈) | 1Day1Diary - Diário pessoal (27자) | Diário de emoções com fotos (27자) | 아래 (93자) |
| 프랑스어(캐나다) | 1Day1Diary - Journal intime (27자) | Journal d’humeur avec photos (28자) | 프랑스어(프랑스)와 같음 (80자) |
| 중국어(간체) | 1日1日记 - 心情日记・私密日记本 (18자) | 选个心情，一行写完的照片日记 (14자) | 아래 "간체 중국어" (65자) |

포르투갈어(포르투갈) 키워드. 브라질 말 "senha" 대신 포르투갈에서 쓰는 "palavra-passe"를 넣고 "meu"를 뺐다:

```text
journal,humor,secreto,palavra-passe,privado,notas,app,memórias,rotina,cadeado,escrever,hábito
```

- 이름은 우리 현지화끼리 달라야 해서 쌍점 대신 줄표를 쓴다.
- 새 현지화는 한 번에 하나씩 더하고 저장한 뒤 페이지를 다시 연다. 한 번에 둘을 더하면 둘째 칸 이름이 한국어 이름으로 미리 채워진 채 저장돼 "입력한 앱 이름이 이미 사용 중"이 나온다. 위 이름들은 실제로 쓰이고 있지 않다.
- 설명·홍보 문구·새로운 기능·스크린샷은 짝이 되는 칸(멕시코·브라질·프랑스)을 그대로 쓴다. 앱 화면이 그 말이라 스토어 글과 그림을 화면과 맞춘다.
- 중국어(간체)는 짝이 되는 칸이 없어 설명·홍보 문구도 새로 넣는다(아래 "다른 언어"의 "간체 중국어"). 스크린샷은 간체 화면으로 새로 찍는다.
- 원어민 검수 전이다.

### 넣은 뒤 잴 것

- 바뀐 판이 열리고 한두 주 뒤 같은 검색어로 다시 잰다. App Store Connect 분석의 "App Store 검색" 노출·다운로드도 같이 본다.
- Play는 Play Console 획득 보고서의 검색어별 방문자로 본다.

## 맞춤 페이지

### App Store 맞춤형 제품 페이지

검색어에 맞는 화면을 먼저 보여주는 페이지다. 그 키워드로 검색한 사람에게 기본 페이지 대신 뜨므로, 페이지끼리 같은 장이 겹쳐도 된다.

- Apple 규칙([Apple](https://developer.apple.com/app-store/custom-product-pages/)): 앱마다 70개까지 만든다. 바꿀 수 있는 것은 스크린샷, 앱 미리보기, 홍보 문구이고 설명은 기본 페이지를 쓴다. 키워드는 승인된 최신 버전의 키워드 칸에서 고르고, 같은 키워드 조합은 한 페이지에만 이을 수 있다. 앱 업데이트와 따로 심사받는다.
- 세 페이지(감정·사진·비밀)는 여덟 언어(한국어·영어 미국·일본어·중국어 번체·스페인어 멕시코·포르투갈어 브라질·독일어·프랑스어)로, "일기"는 한국어로만 채웠다. 영국 영어는 기본 페이지를 쓴다.
- 2026-11-29 세 페이지에 여덟 언어 키워드를 잇고 심사에 냈다. 아래 표는 한국어이고, 다른 언어는 같은 뜻의 낱말이다(감정 일기 mood·tracker·feelings·emotions 등, 사진 일기 photo, 비밀 일기 private·secret·lock 등).
- 2.7.0에 맞춘 새 글, 스크린샷, 헤더는 네 페이지의 새 버전 초안에 넣었다. 예전 검색 결과 그림은 초안에서 뺐다. 2026-12-16 네 페이지를 함께 심사에 냈다.
- 새 버전을 만들면 키워드 연결이 빠진다. 내기 전에 승인된 페이지를 보고 언어마다 다시 잇는다. 감정 일기는 2026-12-16 여덟 언어 모두 다시 이었다.

| 페이지 | 이을 키워드(한국어) | iPhone 장 | iPad 장 |
| --- | --- | --- | --- |
| 감정 일기(예전 "기분 일기") | 감정일기, 기분일기, 감정기록, 무드트래커 | 8 | 4 |
| 사진 일기 | 사진일기, 사진 | 5 | 3 |
| 비밀 일기 | 비밀일기, 잠금일기, 비밀일기장, 잠금, 비밀 | 5 | 3 |
| 일기(기본 페이지 복사) | 일기, 다이어리, 일기앱, 한줄일기, 하루일기, 일기쓰기 (2.4.1 뒤 일기장) | 8 | 7 |

iPhone 장(제목은 한국어):

- 감정 일기: 기분 고르기, 달력, 돌아보기, 기분 테마, Plus 테마 달력 세 장("Plus 테마로 더 다채롭게"), 클레이 꾸미기("나를 닮은 얼굴로 꾸며보세요")
- 사진 일기: 기본 1·2번, 사진 상세("사진과 함께 남겨요"), 사진 격자("사진으로 지난 일기를 봐요"), 백업
- 비밀 일기: 기본 1·2번, 잠금 화면("비밀번호 잠금으로 나만 안전하게 봐요"), 생체인증("생체인증으로 빠르게 열어요"), 백업("회원가입 없이 내 드라이브에 백업해요")
- 일기: 기본 페이지 8장 그대로

- 2026-12-03 네 번째 페이지 "일기"를 기본 페이지(2.4.0) 복사로 만들어 심사에 냈다. 한국어 키워드는 일기, 다이어리, 일기앱, 한줄일기, 하루일기, 일기쓰기다. "일기"·"일기장"으로 찾아도 비밀 일기 페이지(한 줄 목록 → 잠금 → 백업 세 장)가 떠서다. 어느 페이지에도 잇지 않은 "일기"까지 그랬으니, 한국어 낱말 일부(비밀일기, 비밀일기장)로도 맞춰지는 것으로 본다. "일기장"은 2.4.1이 승인되면 키워드 칸에 생기니 그때 이 페이지에 잇는다.

홍보 문구. 한국어 말고는 원어민 검수 전이다. 다섯 언어는 중국어 번체·스페인어·포르투갈어·독일어·프랑스어 차례다.

#### 감정 일기

```text
오늘 기분은 어땠나요? 15가지 중에서 골라보세요.
하루하루 고른 기분이 달력에 모이면, 이번 달이 어땠는지 한눈에 보여요.
```

```text
How did you feel today? Pick one of 15 moods.
As your moods fill the calendar, you'll see at a glance how your month went.
```

```text
今日はどんな気分でしたか？15種類から選んでみてください。
気分がカレンダーに並ぶと、どんなひと月だったかがひと目でわかります。
```

```text
今天心情怎麼樣？從15種心情裡選一個吧。
每天的心情排進月曆，這個月過得如何，一眼就看得出來。
```

```text
¿Cómo te sentiste hoy? Elige entre 15 estados de ánimo.
Cuando llenen el calendario, verás de un vistazo cómo fue tu mes.
```

```text
Como você se sentiu hoje? Escolha entre 15 humores.
Com o calendário preenchido, você vê num relance como foi o mês.
```

```text
Wie war deine Stimmung heute? Wähle aus 15 Stimmungen.
Nach und nach füllt sich der Kalender, und du siehst sofort, wie dein Monat war.
```

```text
Quelle était votre humeur aujourd’hui ? Choisissez parmi 15.
Au fil des jours, le calendrier vous montre d’un coup d’œil comment était votre mois.
```

#### 사진 일기

```text
사진 한 장만 봐도 그날이 떠오를 때가 있죠.
오늘 찍은 사진에 한 줄만 더해보세요. 한 편에 10장까지 넣을 수 있어요.
```

```text
Sometimes one photo brings the whole day back.
Add a line to a photo you took today. Each entry holds up to 10.
```

```text
写真を1枚見ただけで、その日を思い出すことがありますよね。
今日の写真に、ひとこと添えてみませんか。1件に10枚まで入れられます。
```

```text
有時候看到一張照片，就會想起那一天。
在今天拍的照片旁寫一句話吧。每篇最多可放10張。
```

```text
A veces una sola foto te devuelve el día entero.
Agrega una línea a una foto de hoy. Caben hasta 10 por entrada.
```

```text
Às vezes, uma única foto traz o dia inteiro de volta.
Escreva uma linha junto de uma foto de hoje. Cabem até 10 por entrada.
```

```text
Manchmal reicht ein Foto, und der ganze Tag ist wieder da.
Schreib eine Zeile zu einem Foto von heute. Bis zu 10 passen in einen Eintrag.
```

```text
Parfois, une seule photo suffit à faire revenir toute une journée.
Ajoutez une ligne à une photo du jour. Jusqu’à 10 par entrée.
```

#### 비밀 일기

```text
나만 보는 일기장이니 솔직하게 써도 괜찮아요.
비밀번호나 생체인증으로 잠그고, 회원가입 없이 바로 시작하세요.
```

```text
No one else is reading, so you can be honest.
Lock it with a passcode or biometrics, and start right away without signing up.
```

```text
読むのは自分だけ。だから、正直に書いても大丈夫です。
パスコードや生体認証でロックできます。会員登録なしですぐに始められます。
```

```text
只有自己會看，想寫什麼都可以。
用密碼或生物辨識鎖定，不用註冊，馬上就能開始。
```

```text
Solo lo lees tú, así que escribe con total sinceridad.
Bloquéalo con un código o biometría y empieza ya, sin registrarte.
```

```text
Só você vai ler, então escreva com sinceridade.
Bloqueie com senha ou biometria e comece agora, sem cadastro.
```

```text
Nur du liest mit, also schreib ganz ehrlich.
Sperre dein Tagebuch mit Code oder Biometrie und leg ohne Konto los.
```

```text
Vous seul lisez ce journal : écrivez en toute franchise.
Verrouillez-le avec un code ou la biométrie et commencez sans inscription.
```

#### 일기

한국어 페이지만 있다.

```text
오늘 있었던 일, 잊기 전에 한 줄만 적어두세요.
나중에 다시 읽으면 그날이 생생하게 떠올라요.
```

### Play 맞춤 스토어 등록정보

검색어로 고른 사람에게 보이는 등록정보다. 모두 기본 등록정보 그룹 안에 있고, 문구와 그림은 그룹 애셋을 물려받는다. "1일 1일기"의 영어(en-US)·일본어(ja-JP)만 자체 글과 그림을 쓴다. 출시 100%, 종료일 없음이다. 2.3.0 검토와 함께 냈다(2026-11-28).

- 언어마다 하나씩 둔다. 한 등록정보에 다른 언어 검색어를 넣으면 그 언어 사용자에게 그 등록정보의 기본 언어 글이 보인다.
- 새로 만들 때: 참조 이름 `1Day1Diary <언어 코드>`, 출시 100%, 기간 종료일 없음, 잠재고객 검색 키워드(일괄 추가), 문구·그림은 그룹 애셋 상속. 기본 등록정보에 그 언어가 게시된 뒤라야 그룹에서 그 언어를 물려받는다.
- 기본 등록정보의 문구나 그림을 바꾸면 맞춤 등록정보도 함께 바뀐다. "1일 1일기"의 영어·일본어는 따로 바꾼다.
- 앱 아이콘은 기본 등록정보의 영어와 한국어에 각각 넣는다. "1일 1일기"의 기본 언어가 한국어라 한국어 자리를 비우면 저장되지 않는다(2026-12-27 확인).

| 참조 이름 | 검색 키워드 |
| --- | --- |
| 1일 1일기 | 한국어 38개. 일기, 일기장, 다이어리, 일기 앱, 감정 일기, 기분 일기, 하루 일기, 사진 일기, 비밀 일기, 한줄 일기, 잠금 일기, 무드 트래커, 비밀 일기장, 감정 일기장 등(전체는 Play Console) |
| 1Day1Diary en | 14개 |
| 1Day1Diary ja | 10개 |
| 1Day1Diary zh-TW | 17개 |
| 1Day1Diary es-419 | 16개 |
| 1Day1Diary pt-BR | 15개 |
| 1Day1Diary de-DE | 15개 |
| 1Day1Diary fr-FR | 15개 |

"1일 1일기"는 이름을 바꿀 수 없어 참조 이름 꼴이 다르다.

- en: diary, journal, diary app, journal app, daily journal, simple diary, private diary, secret diary, diary with lock, mood journal, mood tracker, mood diary, photo diary, gratitude journal
- ja: 日記, 日記帳, 日記アプリ, ダイアリー, 一行日記, 感謝日記, 気分 日記, 感情 日記, 写真 日記, 鍵付き 日記
- zh-TW: 日記, 日記本, 日記app, 寫日記, 心情日記, 情緒日記, 日誌, 手帳, 每日日記, 私密日記, 照片日記, 心情紀錄, 感恩日記, 記事本, 一行日記, 日記軟體, 生活紀錄
- es-419: diario, diario personal, diario íntimo, mi diario, diario secreto, diario con fotos, diario de emociones, diario de ánimo, diario de gratitud, diario con contraseña, app de diario, journal, notas personales, escribir diario, bitácora personal, diario simple
- pt-BR: diário, diário pessoal, meu diário, diário secreto, diário com fotos, diário de emoções, diário de humor, diário de gratidão, diário com senha, app de diário, journal, anotações pessoais, escrever diário, diário simples, agenda pessoal
- de-DE: Tagebuch, Tagebuch App, persönliches Tagebuch, geheimes Tagebuch, Tagebuch mit Passwort, Fototagebuch, Stimmungstagebuch, Gefühlstagebuch, Dankbarkeitstagebuch, Journal, Journal App, Notizen, Tagebuch schreiben, einfaches Tagebuch, Stimmung Tracker
- fr-FR: journal intime, journal, journal personnel, mon journal, journal secret, journal avec photos, journal d'humeur, journal des émotions, journal de gratitude, journal avec mot de passe, carnet, carnet intime, notes personnelles, écrire un journal, journal simple

日記·一行日記는 ja와 zh-TW 두 곳에 있다. 콘솔이 막지 않았고, 어느 쪽에 걸려도 사용자는 자기 언어 글과 그림을 본다.

## App Store 피처링 요청

App Store Connect 앱 > 피처링 > 피처링 요청에 넣는다. Apple 에디터가 읽으므로 영어로 쓴다. 칸과 한도는 [Nominations template](https://developer.apple.com/help/app-store-connect/reference/nominations/nominations-template/)과 [Nominate your app for featuring](https://developer.apple.com/help/app-store-connect/manage-featuring-nominations/nominate-your-app-for-featuring/)을 따른다(이름 60자, 설명 1,000자, 도움이 될 내용 500자, 추가 자료 링크 5개까지). 제출 뒤에는 유형과 관련 앱만 못 바꾸고 나머지는 고칠 수 있다.

### 배지 모으기 (2.7.0, 2026-12-15 제출)

실제로 낸 글은 이름이 `Badges that celebrate writing, not a good mood`이고 게시일은 2026-12-18이다. 아래 초안은 내지 않았다. 배지 개수는 처음에 61개로 냈다가 2026-12-16에 60개로 고쳐 다시 제출했다(옛 일기장 배지는 예전 Android 앱 사용자만 받아 iOS에서 모을 수 있는 것은 60개다).

- **초안을 쓸 때 정한 때:** 업데이트 예정일 2026-12-16(수)에 맞춰 바로 낸다. Apple은 3주 전을 권하는데 사흘 앞이라 뽑힐 가능성은 낮다. 그래도 게시일을 기간으로 두면 연말 이야기에 들 수 있어 낸다. 업데이트가 밀리면 게시일만 고친다.
- **유형:** App Enhancements
- **게시일:** 2026-12-16 ~ 2027-01-15. 크리스마스와 새해 첫날 한정 배지가 이 기간에 있다.
- **플랫폼:** iOS (iPhone), iOS (iPad)
- **나라·현지화:** 판매 중인 나라와 현지화를 양식이 알아서 고른다. 그대로 둔다.
- **처음 몇 나라부터 출시:** No / **새 앱 내 이벤트:** No / **사전 주문:** No
- **추가 자료:** App Store 페이지 `https://apps.apple.com/app/id6835116731`. 소개 영상이 생기면 공개 주소를 더한다.

**이름**

```text
Badges: 60 ways to celebrate your journaling
```

뜻: 배지: 일기 쓰는 습관을 축하하는 60가지 방법

**설명**

```text
1Day1Diary now rewards the way you write, not just how often. Version 2.7 adds 60 badges, earned with free features only.

- Moments: write before 7 a.m., on a rainy night, on the first snow, in every season, or on Christmas and New Year's Day (limited-time badges).
- Habits: daily-writing and entry-count badges climb from bronze to silver, gold, platinum and prism.
- 14 hidden badges, each with a playful hint, wait to be discovered.
- Existing users get badges from past entries right after updating, dated to the day they earned them.

Badges never disappear, and we never reward a good or bad mood. Writing should feel safe, not like a test.

Open a badge and drag it to spin the metal medal, with a light sheen and a soft haptic tick as it flips. Share a badge as a card or a sticker: the image holds only the badge, its name and the date, never your diary.

No account, no server. Diaries stay on the device and in the user's own backup. Available in 9 languages on iPhone and iPad.
```

뜻: 이제 1일 1일기는 얼마나 자주 썼는지뿐 아니라 어떻게 썼는지도 축하해요. 2.7에 무료 기능만으로 받는 배지 60개가 생겼어요. 아침 7시 전, 비 오는 밤, 첫눈, 계절마다, 크리스마스와 새해 첫날(기간 한정). 매일 쓰기·쌓인 일기 배지는 동 → 은 → 금 → 플래티넘 → 무지갯빛으로 올라가요. 숨은 배지 14개는 재치 있는 힌트만 보여요. 기존 사용자는 업데이트하자마자 지난 일기로 배지를 받고, 받은 날은 실제로 조건을 채운 날이에요. 받은 배지는 사라지지 않고, 기분이 좋은지 나쁜지에는 상을 주지 않아요. 배지를 열어 끌면 금속 메달이 빛과 가벼운 진동과 함께 돌아가요. 카드나 스티커로 공유해도 이미지에는 배지, 이름, 받은 날만 들어가요. 계정도 서버도 없이 일기는 기기와 사용자 본인 백업에만 있어요. 9개 언어, 아이폰과 아이패드.

**도움이 될 내용**

```text
Indie app by a solo developer in Korea, rebuilt from scratch in 2026 and new to the App Store this year. Badge design was guided by Apple Fitness awards: retroactive awards, limited editions and personal bests. Badges are judged on-device; only the fact that a badge was earned is stored and included in the user's own backup. Sharing a badge never includes diary text, photos or places.
```

뜻: 한국의 1인 개발자가 만든 앱으로, 2026년에 처음부터 다시 만들어 올해 App Store에 처음 냈어요. 배지는 Apple Fitness 어워드(지난 기록 소급, 한정판, 개인 기록)를 참고했어요. 판정은 기기 안에서만 하고, 남기는 것은 받은 사실뿐이며 사용자 본인 백업에 들어가요. 배지 공유에는 일기 글, 사진, 장소가 들어가지 않아요.

## App Store 앱 내 이벤트

아직 올린 것이 없다. 정말 기간이 정해진 일만 올린다. 늘 있는 기능을 이벤트로 포장하면 반려된다([Apple 배지](https://developer.apple.com/help/app-store-connect/reference/in-app-events/in-app-event-badges), [Phiture](https://phiture.com/mobilegrowthstack/in-app-events-how-to-get-approved/)). 기간은 31일까지, 공개는 시작 14일 전부터다. 카드 그림은 16:9(1920×1080 이상), 상세 그림은 9:16(1080×1920 이상)이다.

- 후보: 12월 "올해 기분 돌아보기"(돌아보기 년 탭). 이벤트에서 그 화면으로 바로 여는 딥 링크가 없어 `/diary-flow`로 먼저 만든다.
- 리텐션 메시지(구독 해지 화면 안내)는 구독자가 생긴 뒤에 본다. 할인 없이 파는 지금 판매안과 겹친다.

## 인앱 상품 이름

앱 안 문구와 같은 말을 쓴다. Play:

| 상품 | 한국어 | 영어 | 일본어 |
| --- | --- | --- | --- |
| `ad_free` 이름 | 광고 제거 | Remove ads | 広告削除 |
| `ad_free` 설명 | 구독이 아니에요. 한 번만 결제하면 앞으로 계속 광고 없이 쓸 수 있어요. | It's not a subscription. Pay once and stay ad-free from now on. | サブスクリプションではありません。1回のお支払いで、ずっと広告なしで使えます。 |
| `plus_yearly` 이름 | 1일 1일기 Plus | 1 Day 1 Diary Plus | 1日1日記 Plus |
| `plus_yearly` 혜택 | 광고 없이 쓰기 · 한 편에 사진 30장 · 체크리스트 · 고급 통계 | Write without ads · 30 photos per entry · Checklists · Advanced stats | 広告なしで書く · 1件に写真30枚 · チェックリスト · 詳しい統計 |
| `plus_monthly` 이름·혜택 | `plus_yearly`와 같음(같은 Plus 권한) | 같음 | 같음 |

App Store는 상품 설명 칸이 짧아(비소모품 45자, 구독 55자 안팎) 줄여 넣었다. 이름은 위와 같다. 구독 그룹 표시 이름은 세 언어 모두 "Plus"이고, 앱 이름은 한국어 1일 1일기, 영어 1 Day 1 Diary, 일본어 1日1日記로 직접 적었다.

| 상품 | 한국어 | 영어 | 일본어 |
| --- | --- | --- | --- |
| `ad_free` 설명 | 구독이 아니에요. 한 번 결제로 계속 광고 없이 써요. | Not a subscription. Pay once, no more ads. | サブスクリプションではありません。1回のお支払いで、ずっと広告なしで使えます。 |
| `plus_yearly` 설명 | 광고 없이 쓰기 · 한 편에 사진 30장 · 체크리스트 · 고급 통계 | No ads · 30 photos/entry · Checklists · Advanced stats | 広告なしで書く · 1件に写真30枚 · チェックリスト · 詳しい統計 |
| `plus_monthly` 설명 | `plus_yearly`와 같음 | 같음 | 같음 |

### 다른 언어 상품 이름(2026-12-01)

Play는 세 상품에 아래 여섯 언어를 넣었다(1개월·1년 같은 내용, zh-CN은 2026-12-06). App Store는 같은 문구를 줄인 꼴로 넣는다. App Store의 영국 영어·스페인어(스페인)·포르투갈어(포르투갈)·프랑스어(캐나다) 상품 칸은 짝이 되는 칸(영어·멕시코·브라질·프랑스)을 그대로 썼다(2026-12-06).

| 언어 | Plus 이름 | Plus 혜택 | 광고 제거 이름 | 광고 제거 설명 |
| --- | --- | --- | --- | --- |
| zh-TW | 1日1日記 Plus | 無廣告書寫 · 每篇最多30張照片 · 檢查清單 · 進階統計 | 移除廣告 | 這不是訂閱。只要付款一次，之後都沒有廣告。 |
| zh-CN | 1日1日记 Plus | 无广告写日记 · 每篇最多30张照片 · 待办清单 · 高级统计 | 移除广告 | 这不是订阅。只要付款一次，之后都没有广告。 |
| es-419 | 1 Day 1 Diary Plus | Escribe sin anuncios · Hasta 30 fotos por entrada · Listas de tareas · Estadísticas avanzadas | Quitar anuncios | No es una suscripción. Paga una vez y sin anuncios para siempre. |
| pt-BR | 1 Day 1 Diary Plus | Escreva sem anúncios · Até 30 fotos por entrada · Checklists · Estatísticas avançadas | Remover anúncios | Não é uma assinatura. Pague uma vez e fique sem anúncios para sempre. |
| de-DE | 1 Day 1 Diary Plus | Ohne Werbung schreiben · Bis zu 30 Fotos pro Eintrag · Checklisten · Erweiterte Statistiken | Werbung entfernen | Kein Abo. Einmal zahlen und dauerhaft ohne Werbung. |
| fr-FR | 1 Day 1 Diary Plus | Écrire sans pub · Jusqu’à 30 photos par entrée · Listes de contrôle · Statistiques avancées | Supprimer les pubs | Ce n’est pas un abonnement. Payez une fois, sans pub pour toujours. |

App Store 줄인 설명(구독 55자, 비소모품 45자 안): Plus는 zh 無廣告書寫 · 每篇30張照片 · 檢查清單 · 進階統計, zh-Hans 无广告写日记 · 每篇30张照片 · 待办清单 · 高级统计, es Sin anuncios · 30 fotos · Listas · Estadísticas, pt Sem anúncios · 30 fotos · Checklists · Estatísticas, de Ohne Werbung · 30 Fotos · Checklisten · Statistiken, fr Sans pub · 30 photos · Listes · Statistiques. 광고 제거는 zh 不是訂閱。付款一次，從此沒有廣告。, zh-Hans 不是订阅。付款一次，从此没有广告。, es No es suscripción. Un pago, sin anuncios., pt Não é assinatura. Um pagamento, sem anúncios., de Kein Abo. Einmal zahlen, keine Werbung., fr Pas un abonnement. Un paiement, sans pub.

## 새로운 기능

두 스토어가 같은 노트를 쓰고, 두 스토어의 버전과 빌드 번호를 맞춘다(`docs/DECISIONS.md` 2026-11-21).

- 버전 줄 아래 세 줄 안으로 쓴다. 해요체로 쓰고 줄 끝에 마침표를 찍는다.
- 사용자가 느끼는 변화 가운데 중요한 것만 체감 위주로 쓴다("스크롤 성능을 개선했어요"). 길면 헷갈린다.
- 버전 표기와 한 줄에 한 가지는 카카오톡 Play "새로운 기능"을, 버전을 먼저 쓰는 것은 Day One을 따랐다.
- 리뷰 창은 적지 않는다. 스토어가 띄울지 정하므로 약속이 될 수 있다.
- Play 출시 노트 칸에는 언어 태그째 붙여 넣는다. `<b>`는 글자로 보일 수 있어 쓰지 않는다.
- 간체(Play `zh-CN`, App Store 중국어(간체))는 간체 화면이 든 판부터 쓴다.

### 2.7.0 (2026-12-16 두 스토어 심사 제출)

사용자 확정(2026-12-16). 배지, 돌아보기, 안정성 세 줄이다. 한국어 말고 여덟 언어는 원어민 검수 전이다.

```text
<ko-KR>
[버전 2.7.0]
• 배지가 생겼어요. 일기를 쓰며 하나씩 모아보세요.
• 돌아보기 화면을 더 보기 편하게 바꿨어요.
• 앱 안정성을 개선했어요.
</ko-KR>
<en-US>
[Version 2.7.0]
• You can now earn badges as you write.
• The Insights tab is easier to read.
• Improved app stability.
</en-US>
<ja-JP>
[バージョン 2.7.0]
• バッジが登場しました。日記を書きながら集めてみてください。
• ふりかえりが見やすくなりました。
• アプリの安定性を改善しました。
</ja-JP>
<zh-TW>
[版本 2.7.0]
• 現在寫日記就能收集徽章。
• 「回顧」畫面更清楚易讀。
• 提升了 App 的穩定性。
</zh-TW>
<zh-CN>
[版本 2.7.0]
• 现在写日记就能收集徽章。
• “回顾”页面更清晰易读。
• 提升了应用的稳定性。
</zh-CN>
<es-419>
[Versión 2.7.0]
• Ahora ganas insignias al escribir en tu diario.
• La pestaña Resumen ahora es más fácil de leer.
• Mejoramos la estabilidad de la app.
</es-419>
<pt-BR>
[Versão 2.7.0]
• Agora você ganha insígnias ao escrever no diário.
• A aba Insights ficou mais fácil de ler.
• Melhoramos a estabilidade do app.
</pt-BR>
<de-DE>
[Version 2.7.0]
• Beim Schreiben sammelst du jetzt Abzeichen.
• Der Rückblick ist jetzt übersichtlicher.
• Die App läuft jetzt stabiler.
</de-DE>
<fr-FR>
[Version 2.7.0]
• Gagnez désormais des badges en écrivant.
• L’onglet Bilan est plus facile à lire.
• Stabilité de l’app améliorée.
</fr-FR>
```

### 2.6.0 (62)

사용자 확정(2026-12-09). 꾸민 PDF 줄은 빼고 내보내기와 안정성 두 줄만 쓴다. 58로 태그를 붙인 뒤 고침과 겨울 아이콘, 전체 점검 고침, 꾸미기 Plus 안내 시트를 넣어 62로 낸다(`docs/release.md`).

```text
<ko-KR>
[버전 2.6.0]
• 일기를 PDF나 텍스트 파일로 내보낼 수 있어요.
• 앱 안정성을 개선했어요.
</ko-KR>
<en-US>
[Version 2.6.0]
• You can export your diary as a PDF or text file.
• Improved app stability.
</en-US>
<ja-JP>
[バージョン 2.6.0]
• 日記をPDFやテキストファイルにエクスポートできます。
• アプリの安定性を改善しました。
</ja-JP>
<zh-TW>
[版本 2.6.0]
• 可以把日記匯出成 PDF 或文字檔。
• 提升了 App 的穩定性。
</zh-TW>
<zh-CN>
[版本 2.6.0]
• 可以把日记导出为 PDF 或文本文件。
• 提升了应用的稳定性。
</zh-CN>
<es-419>
[Versión 2.6.0]
• Puedes exportar tu diario a un archivo PDF o de texto.
• Mejoramos la estabilidad de la app.
</es-419>
<pt-BR>
[Versão 2.6.0]
• Você pode exportar seu diário em arquivo PDF ou de texto.
• Melhoramos a estabilidade do app.
</pt-BR>
<de-DE>
[Version 2.6.0]
• Du kannst dein Tagebuch als PDF- oder Textdatei exportieren.
• Die App läuft jetzt stabiler.
</de-DE>
<fr-FR>
[Version 2.6.0]
• Vous pouvez exporter votre journal en fichier PDF ou texte.
• Stabilité de l’app améliorée.
</fr-FR>
```

### 2.5.0 (57)

사용자 확정(2026-12-06). 첫 줄은 기능 이름 대신 무엇을 할 수 있는지로 쓰고, 지운 사진 정리 줄은 "앱 안정성을 개선했어요."로 바꿨다. App Store 13칸에 넣었다(스페인어(스페인)·포르투갈어(포르투갈)·프랑스어(캐나다)는 짝 언어, 영국 영어는 미국 영어). 간체는 간체 화면이 이 판부터라 그 줄을 맨 앞에 둔다. Play에는 AAB를 올릴 때 이 글을 그대로 붙인다. 56을 올렸다가 위치 권한 고침을 넣은 57로 바꿔 냈다(2026-12-07). Remote Config에도 같은 날 넣었다.

```text
<ko-KR>
[버전 2.5.0]
• 일기를 연속으로 며칠째 쓰고 있는지 보고 공유할 수 있는 기능이 생겼어요.
• 글꼴마다 달랐던 글자 크기를 고르게 맞췄어요.
• 앱 안정성을 개선했어요.
</ko-KR>
<en-US>
[Version 2.5.0]
• You can now see and share how many days in a row you've been writing.
• Text size is now consistent across fonts.
• Improved app stability.
</en-US>
<ja-JP>
[バージョン 2.5.0]
• 何日連続で日記を書いているかを確認して、共有できるようになりました。
• フォントごとに違っていた文字の大きさをそろえました。
• アプリの安定性を改善しました。
</ja-JP>
<zh-TW>
[版本 2.5.0]
• 新增功能，可以查看並分享自己已經連續寫了幾天日記。
• 統一了各字型的文字大小。
• 提升了 App 的穩定性。
</zh-TW>
<zh-CN>
[版本 2.5.0]
• 新增简体中文界面。
• 新增功能，可以查看并分享自己已经连续写了几天日记。
• 提升了应用的稳定性。
</zh-CN>
<es-419>
[Versión 2.5.0]
• Ahora puedes ver y compartir cuántos días seguidos llevas escribiendo.
• El tamaño del texto ahora es parejo en todas las fuentes.
• Mejoramos la estabilidad de la app.
</es-419>
<pt-BR>
[Versão 2.5.0]
• Agora você pode ver e compartilhar há quantos dias seguidos está escrevendo.
• O tamanho do texto agora é uniforme em todas as fontes.
• Melhoramos a estabilidade do app.
</pt-BR>
<de-DE>
[Version 2.5.0]
• Du kannst jetzt sehen und teilen, wie viele Tage du schon hintereinander schreibst.
• Die Textgröße ist jetzt in allen Schriften einheitlich.
• Die App läuft jetzt stabiler.
</de-DE>
<fr-FR>
[Version 2.5.0]
• Vous pouvez maintenant voir et partager depuis combien de jours vous écrivez d’affilée.
• La taille du texte est désormais homogène d’une police à l’autre.
• Stabilité de l’app améliorée.
</fr-FR>
```

### 2.4.0 (53)

사용자 확정(2026-12-02). 업데이트 안내 세 줄 앞에 버전 줄을 붙이고, 교보손글씨 줄은 "글꼴이 돌아왔어요"로 바꿨다.

```text
<ko-KR>
[버전 2.4.0]
• 날씨와 장소를 자동으로 넣을 수 있어요.
• Plus를 한 달씩 구독할 수 있어요.
• 교보손글씨 2019 글꼴이 돌아왔어요.
</ko-KR>
<en-US>
[Version 2.4.0]
• You can now add weather and location automatically.
• Plus is now available as a monthly plan.
• The Kyobo Handwriting 2019 font is back.
</en-US>
<ja-JP>
[バージョン 2.4.0]
• 天気と場所を自動で入れられます。
• Plusを月額でも利用できます。
• Kyobo Handwriting 2019 フォントが戻ってきました。
</ja-JP>
<zh-TW>
[版本 2.4.0]
• 現在可以自動加入天氣和地點。
• Plus 現在也有月訂方案。
• Kyobo Handwriting 2019 字型回來了。
</zh-TW>
<es-419>
[Versión 2.4.0]
• Ahora puedes añadir el tiempo y el lugar automáticamente.
• Plus ya está disponible con plan mensual.
• Vuelve la fuente Kyobo Handwriting 2019.
</es-419>
<pt-BR>
[Versão 2.4.0]
• Agora você pode adicionar o clima e o local automaticamente.
• O Plus agora tem plano mensal.
• A fonte Kyobo Handwriting 2019 está de volta.
</pt-BR>
<de-DE>
[Version 2.4.0]
• Wetter und Ort lassen sich jetzt automatisch eintragen.
• Plus gibt es jetzt auch im Monatsabo.
• Die Schrift Kyobo Handwriting 2019 ist zurück.
</de-DE>
<fr-FR>
[Version 2.4.0]
• Vous pouvez maintenant ajouter la météo et le lieu automatiquement.
• Plus est désormais disponible en abonnement mensuel.
• La police Kyobo Handwriting 2019 est de retour.
</fr-FR>
```

### 2.3.0 (52)

Play 프로덕션(8개 언어)과 App Store 9개 현지화(영국 영어는 미국 영어와 같은 글)에 넣었다. 기분 테마는 무료 테마(도형·과슈 붓·테두리·도트)가 있어 Plus를 따로 적지 않는다. 다섯 언어는 원어민 검수 전이고, 낱말은 앱 화면 문구(`write_mood`, `settings_mood_theme`)에 맞췄다.

```text
<ko-KR>
[버전 2.3.0]
• 고를 수 있는 기분이 15가지로 늘어났어요.
• 기분 테마로 기분 얼굴을 바꿀 수 있어요.
• 앱 안정성을 개선했어요.
</ko-KR>
<en-US>
[Version 2.3.0]
• You can now choose from 15 moods.
• Change your mood faces with mood themes.
• Improved app stability.
</en-US>
<ja-JP>
[バージョン 2.3.0]
• 選べる気分が15種類に増えました。
• 気分テーマで気分の顔を変えられます。
• アプリの安定性を改善しました。
</ja-JP>
<zh-TW>
[版本 2.3.0]
• 可選的心情增加到 15 種。
• 可用心情主題更換心情表情。
• 改善了 App 的穩定性。
</zh-TW>
<es-419>
[Versión 2.3.0]
• Ahora puedes elegir entre 15 estados de ánimo.
• Cambia las caritas de ánimo con los temas de ánimo.
• Mejoramos la estabilidad de la app.
</es-419>
<pt-BR>
[Versão 2.3.0]
• Agora você pode escolher entre 15 humores.
• Mude as carinhas de humor com os temas de humor.
• Melhoramos a estabilidade do app.
</pt-BR>
<de-DE>
[Version 2.3.0]
• Jetzt kannst du aus 15 Stimmungen wählen.
• Ändere die Stimmungsgesichter mit Stimmungsthemen.
• Die Stabilität der App wurde verbessert.
</de-DE>
<fr-FR>
[Version 2.3.0]
• Vous pouvez désormais choisir parmi 15 humeurs.
• Changez les visages d’humeur avec les thèmes d’humeur.
• Amélioration de la stabilité de l’app.
</fr-FR>
```

### Remote Config 업데이트 요약

홈 카드 "새 버전이 나왔어요" 아래 줄이다. 줄마다 "•"로 한 가지씩 쓴다. 2.4.0 값을 게시했다(config v6, 2026-12-04). 간체 키는 빈 값으로 더했다(config v7, 2026-12-06). 2.5.0 값을 게시했다(config v8, 2026-12-07). 2.6.0 값을 게시했다(config v9, 2026-12-10). 카드는 스토어에 새 버전이 열린 기기에서만 떠서 심사 중에 게시했다(사용자 확인).

아래는 2.7.0 값이다. 심사 중에 `update_min_version`과 함께 게시했다(config v10, 2026-12-16, 사용자 결정). 강제 카드에서는 이 두 줄 아래에 "꼭 업데이트해 주세요. 일기는 그대로 남아요."가 이어진다. 한국어 말고 여덟 언어는 원어민 검수 전이다.

이 값은 이미 설치된 옛 앱도 읽으므로, 콘솔 값에 **실제 줄바꿈**을 넣는다. `\n`을 글자로 적으면 옛 앱에 "\n"이 그대로 보인다. 아래 표의 ⏎ 자리가 줄바꿈이다.

| 키 | 값 |
| --- | --- |
| `update_note_version` | 2.7.0 |
| `update_min_version` | 2.7.0 |
| `update_note_ko` | • 배지가 생겼어요🏅 일기를 쓰며 하나씩 모아보세요. ⏎ • 앱 안정성을 개선했어요. |
| `update_note_en` | • You can now earn badges🏅 as you write. ⏎ • Improved app stability. |
| `update_note_ja` | • 日記を書いてバッジ🏅を集められます。 ⏎ • アプリの安定性を改善しました。 |
| `update_note_zh_Hant` | • 現在寫日記就能收集徽章🏅。 ⏎ • 提升了 App 的穩定性。 |
| `update_note_zh_Hans` | • 现在写日记就能收集徽章🏅。 ⏎ • 提升了应用的稳定性。 |
| `update_note_es` | • Ahora ganas insignias🏅 al escribir en tu diario. ⏎ • Mejoramos la estabilidad de la app. |
| `update_note_pt` | • Agora você ganha insígnias🏅 ao escrever no diário. ⏎ • Melhoramos a estabilidade do app. |
| `update_note_de` | • Beim Schreiben sammelst du jetzt Abzeichen🏅. ⏎ • Die App läuft jetzt stabiler. |
| `update_note_fr` | • Gagnez désormais des badges🏅 en écrivant. ⏎ • Stabilité de l’app améliorée. |

## 스크린샷

### 세로 스크린샷(2.7.0)

- 틀: 1·2번은 짙은 보라(#2C2554) 바탕을 두 장에 이어 쓰고 기울인 휴대폰 두 대를 놓는다. 나머지 장은 옅은 바탕에 똑바로 세운 흰 휴대폰 하나다. 상태바는 잘라낸다.
- iPad와 Play 태블릿은 기기를 기울이지 않고 아래를 잘라 크게 보여준다. 기분 고르기 장을 빼고 잠금 장을 넣어 7장이다.
- 제목에서 강조할 낱말만 브랜드색으로 쓴다. 배지 개수는 판마다 바뀌므로 제목에 적지 않는다.
- 새 배지 점은 스크린샷에 넣지 않는다.

| # | 폰 8장 | 제목 | iPad·태블릿 7장 |
| --- | --- | --- | --- |
| 1·2 | 목록과 사진 일기 | 쓸 말이 없는 날도 가볍게 써지는 일기장 | 목록 한 장 |
| 3 | 기분 고르기 | 15가지 기분 중에서 오늘의 기분을 골라봐요 | 없음 |
| 4 | 달력 | 하루하루 쌓인 기분, 달력에서 한눈에 | 2번 |
| 5 | 기분 테마 | 기분 테마를 내 취향대로 바꿔요 | 3번 |
| 6 | 배지 | 개성 넘치는 다양한 배지를 일기 쓰며 하나씩 모아요 | 4번 |
| 7 | 돌아보기 | 어떤 기분이 많았는지 한눈에 돌아봐요 | 5번 |
| 8 | 백업 | 사진까지 내 드라이브에 매일 자동으로 백업해요 | 6번 |
| - | 잠금 | 비밀번호 잠금으로 나만 안전하게 봐요 | 7번 |

| 스토어 | 칸 | 크기 | 장 수 |
| --- | --- | --- | --- |
| App Store | iPhone medium | 1206×2622 | 8 |
| App Store | iPhone large | 1320×2868 | 8 |
| App Store | iPad 13" | 2064×2752 세로 | 7 |
| Play | 휴대폰 | 1620×2880 | 8 |
| Play | 7·10인치 태블릿 | 3840×2160 가로 | 7 |

- Plus 테마에는 이름표에 "· Plus"를 붙인다. 따로 결제해야 하는 것을 스크린샷에서 알리라는 App Store 심사 지침 2.3.2 때문이다.
- Play 맞춤 등록정보는 그룹 그림을 물려받는다. "1일 1일기"의 영어·일본어만 자체 글과 그림이라 기본 등록정보를 바꿀 때 따로 바꾼다.
- 만든 그림은 용량이 커서 저장소에 올리지 않는다. 틀은 Figma "시안 · 스토어 스크린샷 브랜드형" 구역에 있다. `docs/store/screens/`는 2026-12-24에 저장소에서 지웠다.
- 캡처: `sh scripts/store/store_shots.sh phone|ipad <UDID> <언어> [land] <결과 폴더>`. 개발 빌드를 견본 전용 시뮬레이터에 깔고 아홉 언어로 찍는다.

### 가로 그림(그래픽 이미지·헤더)

Play 그래픽 이미지(1024×500)와 App Store 상품 페이지 맨 위 헤더(21:9, 3840×1646)다. 2.7.0 스크린샷 첫 장에 맞춰 새로 만들었다(2026-12-15).

- 스크린샷 첫 장과 같은 짙은 보라 바탕, 문구("쓸 말이 없는 날도…"), 기울인 휴대폰을 쓴다. 글꼴은 앱과 같은 Pretendard이고, 일본어와 중국어는 기기 글꼴이다.
- 헤더는 Apple 안전 영역(가운데 1646×661)에 글만 두고, 넓은 화면에서만 보이는 양옆에 휴대폰을 둔다. 바꾼 뒤에는 App Store Connect [미리보기]로 iPhone·iPad를 본다.
- 휴대폰은 조금만 기울인다. 원근을 세게 넣으면 위쪽이 두꺼워 보인다.
- App Store 검색 결과 그림은 어느 언어에도 쓰지 않는다(2026-12-15). 그림을 넣으면 검색 결과에 스크린샷이 뜨지 않는다.
- 만드는 법: 기울인 휴대폰을 `scripts/store/mock_phone.swift`로 먼저 그리고(`header-phones.png`, `feature-phones.png`), `swift scripts/store/make_banner.swift <그림 폴더> <결과 PNG> <언어> feature|header`로 바탕과 글을 얹는다. 캡처는 스크린샷과 같은 `home.png`, `detail.png`다.

```bash
mock_phone header-phones.png 3840 1646 detail.png 600 1010 800 -10 -10 3 home.png 3240 1010 800 10 10 3
mock_phone feature-phones.png 4096 2000 home.png 2640 1800 870 -20 -18 6 detail.png 3350 1230 870 16 18 6
```

## 소개 영상

X·Threads·릴스에 올릴 세로 영상이다(1080×1920, 60fps, 5.8Mbps, 20.5초, 효과음과 배경음 포함). `docs/store/promo/promo-ko.mp4`, `promo-en.mp4`, `promo-ja.mp4`로 뽑고 2.3.0 화면 기준이다. 영상 파일은 저장소에 올리지 않는다.

휴대폰 화면 녹화를 틀에 넣지 않고 앱 부품을 꺼내 움직인다. 녹화를 그대로 틀면 스크린샷을 틀어준 느낌이 난다. 레퍼런스는 How We Feel(색 점과 화면 전체 색 덮기), Granola(떠 있는 입력 카드), Bevel(숫자 하나 크게), Superlist(낱말 하나씩 뜨는 자막)다. 쓰기 카드는 앱에 없는 한 줄 입력창이 아니라 실제 쓰기 화면을 잘라 쓴다.

0. 첫 제목 카드(2.3초): 앱 이름, "하루 한 줄로 / 꾸준히 쓰는 / 일기장"(형광펜 "꾸준히"), 아래에서 올라오는 웃음·좋음 얼굴과 오른쪽 가장자리에서 빼꼼 내미는 쿨 얼굴. 요미네코 소개 영상처럼 기능 전에 앱부터 알린다
1. 바쁜 날엔 / 한 줄이면 충분해요: 실제 쓰기 화면 카드에 "퇴근길에 본 노을이 너무 예뻤다 🌇"가 쳐진다
2. 15가지 기분 중에 / 골라봐요: 앱 기분 시트 묶음처럼 5·5·2·3개 네 줄로 얼굴이 뜨고, 웃음을 고르면 칩이 "웃음"으로 바뀐다
3. 이번 달엔 웃음이 / 가장 많았어요: 고른 웃음 얼굴이 그대로 날아가 36% 옆에 앉고 기분 막대가 자란다
4. 기분 테마를 / 취향대로 바꿔요(작은 줄 "테마 9가지 · 4가지는 Plus"): 기분 테마 화면의 테마 줄 9개가 하나씩 올라온다
5. 사진도 / 함께 남겨요: 사진 세 장이 일기 카드 위로 날아온다
6. 회원가입 없이 · 잠금으로 나만 보기 · 사진까지 내 드라이브에 백업: 밝은 바탕에 다크 홈 화면과 흰 칩
7. 아이콘, 이름, App Store · Google Play(밝은 바탕)

영어: Busy day? / One line is enough, Pick from / 15 moods, Top mood this month: / Laughing, Make your mood theme / your own, Add photos / to your day, No sign-up · Lock it, keep it private · Photos back up to your Drive.

일본어: 忙しい日は / 1行で十分, 15種類の気分から / 選べます, 今月いちばん多かったのは / 笑顔, 気分テーマを / 好みに変えられます, 写真も / 一緒に残せます, 会員登録なし · ロックで自分だけの日記 · 写真ごとドライブにバックアップ. 글꼴은 히라기노 둥근 고딕(ヒラギノ丸ゴ)이다.

장면마다 자막을 다 읽을 시간을 둔다. 자막은 모두 1.5초 넘게 머문다. 통계 숫자는 시연용이다. 소리는 남의 음원 없이 스크립트에서 합성하고, 첫 제목 카드는 배경음만 둔다. 기본은 5.8Mbps로 뽑는다. 올릴 때는 `BITRATE=20000000`으로 따로 뽑은 고화질판을 쓴다.

- 배경음: 둥근 펠트 피아노가 가운데 음역에서 반 박마다 움직이는 장조 아르페지오(Cadd9-G6-Fmaj9-G7, 한 마디 2초)이고 박마다 낮은 뿌리음이 받친다. 높은 칼림바와 너무 처지는 후보 사이로 골랐다.
- 효과음: 방울 소리와 나무 실로폰(마림바) 소리다. 귀엽고 높지 않게, 배경음보다 조금 위 음역이다. 기분이 뜰 때 방울 셋, 웃음을 고르면 "뿅"과 시-레-솔, 착지, 퍼센트가 오르는 만큼 음계를 따라 오르는 톡, 사진 세 번, 칩 세 음, 로고가 뜰 때 미-솔-도다.
- 어울림: 효과음 음은 스크립트가 그 순간 배경음 화음의 가장 가까운 음으로 옮긴다(`fit`). 장면 시각을 바꿔도 화음이 어긋나지 않는다. 고르기와 로고 소리에만 배경음을 0.4초 낮추고, 작은 소리는 낮추지 않는다.

만드는 법: 문구와 시간은 `docs/store/promo/<언어>.json`, 재료는 `docs/store/promo/assets/`다. 저장소 맨 위에서 `swiftc -O scripts/store/promo/make_promo.swift -o /tmp/make_promo` 뒤 `/tmp/make_promo docs/store/promo/ko.json`. 기분 얼굴은 앱의 벡터 경로(`DiaryMoodFace`)와 기분 색을 그대로 옮겨 그려 크게 키워도 선명하다. 쓰기 카드와 다크 홈은 견본 시뮬레이터에서 찍는다. 일본어 쓰기 화면은 `TESTS="StoreShots/testPromo" sh scripts/store/store_shots.sh phone <UDID> ja <폴더>`, 다크 홈은 `xcrun simctl ui <UDID> appearance dark` 뒤 `TESTS="StoreShots/testPromoHome"`로 찍는다(라벤더 테마 색, 기본 기분 테마). 한국어·영어 쓰기 카드는 예전 녹화에서 `scripts/store/promo/grab_frame.swift`로 뽑은 것이다. 기분 테마 줄은 `docs/store/source/ios/<언어>/2.3.0/phone/theme-list.png`를 잘라 쓴다.

## 다른 언어

중국어 번체·스페인어·포르투갈어·독일어·프랑스어다. 두 스토어에 이름, 간단한 설명·부제, 설명, 홍보 문구, 키워드, 스크린샷, 가로 그림을 모두 넣었다. 원어민 검수 전이다.

- 기능 범위는 영어 원문과 같다. 화면 낱말은 앱 문자열(`values-{b+zh+Hant,es,pt,de,fr}`)을 따른다. 예: 돌아보기 回顧·Resumen·Insights·Rückblick·Bilan, 휴지통 垃圾桶·papelera·lixeira·Papierkorb·corbeille.
- App Store 이름은 다섯 언어끼리, 그리고 다른 현지화 이름과 2.2.0까지 쓴 "1Day1Diary - Everyday Diary"와도 모두 다르다. 브랜드는 "1Day1Diary", 중국어는 「1日1日記」다.
- 키워드는 이름·부제 낱말을 되풀이하지 않는다. 프랑스어 "journal intime"은 이름의 journal과 키워드의 intime으로 잡히고, 중국어 「心情日記」는 붙여 쓴 검색어로 남긴다(한국어 기분일기와 같은 꼴). 바이트로 세도 100 안에 맞췄다.
- 언어 코드: Play는 zh-TW, es-419, pt-BR, de-DE, fr-FR. App Store는 중국어(번체), 스페인어(멕시코), 포르투갈어(브라질), 독일어, 프랑스어(프랑스).

### 한눈에 보기

| 언어 | Play 이름 | App Store 이름 | App Store 부제 |
| --- | --- | --- | --- |
| 번체 중국어(대만, zh-TW) | 1日1日記 - 心情日記・私密日記本 (18자) | 1日1日記 - 簡單日記本 (13자) | 每天一句，養成寫日記的習慣 (13자) |
| 스페인어(중남미 중립, es-MX·es-419, tú) | 1 Day 1 Diary: Diario personal (30자) | 1Day1Diary - Diario simple (26자) | Crea el hábito de escribir (26자) |
| 브라질 포르투갈어(pt-BR, você) | 1 Day 1 Diary: Diário pessoal (29자) | 1Day1Diary - Diário simples (27자) | Crie o hábito de escrever (25자) |
| 독일어(de-DE, du) | 1 Day 1 Diary – Tagebuch-App (28자) | 1Day1Diary: Einfaches Tagebuch (30자) | Jeden Tag eine Zeile schreiben (30자) |
| 프랑스어(fr-FR, vous) | 1 Day 1 Diary - Journal intime (30자) | 1Day1Diary - Journal simple (27자) | Prenez l’habitude d’écrire (26자) |

- Play 이름과 간단한 설명, 자세한 설명 첫 줄은 2026-12-03 그 나라에서 많이 찾는 말(diario personal, diário pessoal, Tagebuch-App, journal intime, 心情日記)로 바꿨다. App Store 이름·부제는 2.4.1에서 바꾼다(위 "검색어 손보기").
- App Store 이름 "1Day1Diary: Einfaches Tagebuch"는 30자가 꽉 찬다.

### 번체 중국어(대만, zh-TW)

- Play 이름: 1日1日記 - 心情日記・私密日記本 (18자)
- Play 간단한 설명: 沒話寫的日子，選個心情就好；想寫很多的日子，再放上照片。一行也能寫的心情日記。 (39자)
- App Store 이름: 1日1日記 - 簡單日記本 (13자)
- App Store 부제: 每天一句，養成寫日記的習慣 (13자)
- App Store 키워드 (83자):

```text
寫日記,心情日記,情緒日記,照片日記,私密日記,感恩日記,一行日記,每日日記,日誌,手帳,記事本,心情,情緒,紀錄,照片,私密,密碼,上鎖,備份,感恩,回顧,生活紀錄
```

App Store 홍보 문구 (43자)

```text
日記寫著寫著，徽章也慢慢變多了。
第一篇日記、整月全勤、初雪那天。
下一枚會是什麼呢？
```

Play 자세한 설명 (670자)

```text
是不是也有一本寫了幾天就停下來的日記？
1日1日記，只寫一行也可以。
沒話寫的日子，選個心情就好；想說的很多時，就放上照片慢慢寫。

<b>短短的也是日記</b>
• 從15種心情中選出今天的心情，留下心情日記。
• 每篇最多放10張照片，做成照片日記。
• 可以自動填入今天的天氣和所在地點。
• 寫到一半離開，草稿也會保留。

<b>越寫越有趣</b>
• 從第一篇日記到整月全勤，邊寫邊收集徽章。
• 看看自己連續寫了幾天，也能分享給朋友。
• 在你選的時間提醒你寫日記。

<b>回頭看看</b>
• 用一張月曆，看完整個月的心情。
• 每週、每月、每年哪種心情最多，一看就知道。
• 以前的日記，搜尋一下就找得到。
• 不小心刪除的日記，30天內都能還原。

<b>只有你能看</b>
• 用密碼或生物辨識鎖定。
• 不用註冊就能開始寫，日記和照片備份到你自己的 Google 雲端硬碟。
• 換了裝置，還原備份就能接著寫。
• 也能匯出成 PDF 或文字檔另外保存。

<b>換成喜歡的樣子</b>
• 有9種心情主題、7種主題顏色和多種字型可選，其中4種心情主題為 Plus 專屬。
• 用文字顏色和螢光筆標出重點。
• 在平板上，列表和日記會並排顯示。

<b>Plus（年或月訂閱）</b>
• 沒有廣告，每篇最多可放30張照片。
• 多4種心情主題，主題顏色也能自由挑選。
• 可使用核取清單、進階統計，以及像書一樣排版的 PDF。
• 只想移除廣告？也有一次性購買。

聯絡我們：sjunh812@naver.com
```

App Store 설명 (821자)

```text
是不是也有一本寫了幾天就停下來的日記？
1日1日記，只寫一行也可以。
沒話寫的日子，選個心情就好；想說的很多時，就放上照片慢慢寫。

短短的也是日記
• 從15種心情中選出今天的心情，留下心情日記。
• 每篇最多放10張照片，做成照片日記。
• 可以自動填入今天的天氣和所在地點。
• 寫到一半離開，草稿也會保留。

越寫越有趣
• 從第一篇日記到整月全勤，邊寫邊收集徽章。
• 看看自己連續寫了幾天，也能分享給朋友。
• 在你選的時間提醒你寫日記。

回頭看看
• 用一張月曆，看完整個月的心情。
• 每週、每月、每年哪種心情最多，一看就知道。
• 以前的日記，搜尋一下就找得到。
• 不小心刪除的日記，30天內都能還原。

只有你能看
• 用密碼或生物辨識鎖定。
• 不用註冊就能開始寫，日記和照片備份到你自己的 Google 雲端硬碟。
• 換了裝置，還原備份就能接著寫。
• 也能匯出成 PDF 或文字檔另外保存。

換成喜歡的樣子
• 有9種心情主題、7種主題顏色和多種字型可選，其中4種心情主題為 Plus 專屬。
• 用文字顏色和螢光筆標出重點。
• 在 iPad 上，列表和日記會並排顯示。

Plus（年或月訂閱）
• 沒有廣告，每篇最多可放30張照片。
• 多4種心情主題，主題顏色也能自由挑選。
• 可使用核取清單、進階統計，以及像書一樣排版的 PDF。
• 只想移除廣告？也有一次性購買。

聯絡我們：sjunh812@naver.com

關於 Plus
• 除非在續訂日至少24小時前取消，否則會依所選方案每年或每月自動續訂。
• 可在「設定」>「Apple 帳號」>「訂閱項目」管理或取消。

使用條款：https://sjunh812.pages.dev/en/1day1diary/terms/
隱私權政策：https://sjunh812.pages.dev/en/1day1diary/privacy/
```

### 간체 중국어(zh-Hans, Play zh-CN)

2.5.0 판(연속 기록)과 함께 App Store "중국어(간체)" 칸과 Play "중국어(간체) – zh-CN" 등록정보를 새로 열었다(2026-12-06). App Store는 2.5.0 판에 넣었고, Play는 등록정보를 초안으로 저장해 2.5.0 출시와 함께 검토에 보낸다. 간체 화면이 2.5.0부터라 먼저 내보내지 않는다. 번체 글을 글자 변환한 뒤 본토 낱말로 바꿨다(设备, 文件, 账号, 设置, 回收站, 日历, 字体). 원어민 검수 전이다.

- Play 이름: 1日1日记 - 心情日记・私密日记本 (18자)
- Play 간단한 설명: 没话写的日子，选个心情就好；想写很多的日子，再放上照片。一行也能写的心情日记。 (39자)
- App Store 이름: 1日1日记 - 心情日记・私密日记本 (18자). 번체 이름과 글자가 달라 따로 잡힌다.
- App Store 부제: 选个心情，一行写完的照片日记 (14자)
- App Store 키워드 (65자):

```text
写日记,情绪日记,照片日记,密码日记,日记本,一行日记,每日日记,日志,手帐,记事本,情绪,记录,密码,上锁,回顾,生活记录,习惯
```

App Store 홍보 문구 (43자)

```text
日记写着写着，徽章也慢慢变多了。
第一篇日记、整月全勤、初雪那天。
下一枚会是什么呢？
```

Play 자세한 설명 (671자)

```text
是不是也有一本写了几天就停下来的日记？
1日1日记，只写一行也可以。
没话写的日子，选个心情就好；想说的很多时，就放上照片慢慢写。

<b>短短的也是日记</b>
• 从15种心情中选出今天的心情，留下心情日记。
• 每篇最多放10张照片，做成照片日记。
• 可以自动填入今天的天气和所在地点。
• 写到一半离开，草稿也会保留。

<b>越写越有趣</b>
• 从第一篇日记到整月全勤，边写边收集徽章。
• 看看自己连续写了几天，也能分享给朋友。
• 在你选的时间提醒你写日记。

<b>回头看看</b>
• 用一张日历，看完整个月的心情。
• 每周、每月、每年哪种心情最多，一看就知道。
• 以前的日记，搜索一下就找得到。
• 不小心删除的日记，30天内都能恢复。

<b>只有你能看</b>
• 用密码或生物识别锁定。
• 不用注册就能开始写，日记和照片备份到你自己的 Google 云端硬盘。
• 换了设备，恢复备份就能接着写。
• 也能导出为 PDF 或文本文件另外保存。

<b>换成喜欢的样子</b>
• 有9种心情主题、7种主题颜色和多种字体可选，其中4种心情主题为 Plus 专属。
• 用文字颜色和荧光笔标出重点。
• 在平板上，列表和日记会并排显示。

<b>Plus（年或月订阅）</b>
• 没有广告，每篇最多可放30张照片。
• 多4种心情主题，主题颜色也能自由挑选。
• 可使用待办清单、高级统计，以及像书一样排版的 PDF。
• 只想移除广告？也有一次性购买。

联系我们：sjunh812@naver.com
```

App Store 설명 (819자)

```text
是不是也有一本写了几天就停下来的日记？
1日1日记，只写一行也可以。
没话写的日子，选个心情就好；想说的很多时，就放上照片慢慢写。

短短的也是日记
• 从15种心情中选出今天的心情，留下心情日记。
• 每篇最多放10张照片，做成照片日记。
• 可以自动填入今天的天气和所在地点。
• 写到一半离开，草稿也会保留。

越写越有趣
• 从第一篇日记到整月全勤，边写边收集徽章。
• 看看自己连续写了几天，也能分享给朋友。
• 在你选的时间提醒你写日记。

回头看看
• 用一张日历，看完整个月的心情。
• 每周、每月、每年哪种心情最多，一看就知道。
• 以前的日记，搜索一下就找得到。
• 不小心删除的日记，30天内都能恢复。

只有你能看
• 用密码或生物识别锁定。
• 不用注册就能开始写，日记和照片备份到你自己的 Google 云端硬盘。
• 换了设备，恢复备份就能接着写。
• 也能导出为 PDF 或文本文件另外保存。

换成喜欢的样子
• 有9种心情主题、7种主题颜色和多种字体可选，其中4种心情主题为 Plus 专属。
• 用文字颜色和荧光笔标出重点。
• 在 iPad 上，列表和日记会并排显示。

Plus（年或月订阅）
• 没有广告，每篇最多可放30张照片。
• 多4种心情主题，主题颜色也能自由挑选。
• 可使用待办清单、高级统计，以及像书一样排版的 PDF。
• 只想移除广告？也有一次性购买。

联系我们：sjunh812@naver.com

关于 Plus
• 除非在续订日至少24小时前取消，否则会按所选方案每年或每月自动续订。
• 可在“设置”>“Apple 账号”>“订阅”管理或取消。

使用条款：https://sjunh812.pages.dev/en/1day1diary/terms/
隐私政策：https://sjunh812.pages.dev/en/1day1diary/privacy/
```


- 스크린샷과 가로 그림은 간체 화면으로 새로 찍는다(`docs/release.md` 스크린샷). 새로운 기능·인앱 상품 이름 간체도 그 업데이트 때 함께 쓴다.

### 스페인어(중남미 중립, es-MX·es-419, tú)

- Play 이름: 1 Day 1 Diary: Diario personal (30자)
- Play 간단한 설명: ¿Nada que contar? Elige cómo te sientes. ¿Mucho que contar? Agrega fotos. (73자)
- App Store 이름: 1Day1Diary - Diario simple (26자)
- App Store 부제: Crea el hábito de escribir (26자)
- App Store 키워드 (97자):

```text
personal,íntimo,journal,ánimo,emociones,notas,fotos,privado,secreto,contraseña,gratitud,recuerdos
```

App Store 홍보 문구 (129자)

```text
Escribe y verás cómo se van sumando las insignias.
Tu primera entrada, un mes perfecto, la primera nevada.
¿Cuál será la próxima?
```

Play 자세한 설명 (1852자)

```text
¿También tienes un diario que dejaste a los pocos días?
En 1Day1Diary basta con una línea.
Si no hay mucho que contar, elige solo tu ánimo. Si hay mucho, agrega fotos y escribe todo lo que quieras.

<b>Escribe poco, también vale</b>
• Elige entre 15 estados de ánimo y crea tu diario de emociones.
• Agrega hasta 10 fotos por entrada y haz un diario con fotos.
• Completa automáticamente el clima de hoy y el lugar donde estás.
• Si sales a mitad de una entrada, el borrador se guarda.

<b>Anímate a seguir</b>
• Gana insignias, desde tu primera entrada hasta un mes perfecto.
• Mira cuántos días seguidos llevas escribiendo y compártelo con tus amigos.
• Recibe un recordatorio a la hora que elijas.

<b>Vuelve a esos días</b>
• Mira los ánimos de todo un mes en un solo calendario.
• Descubre cuáles se repitieron más cada semana, mes y año.
• Encuentra una entrada antigua en segundos con la búsqueda.
• ¿Borraste algo por error? Tienes 30 días para restaurarlo.

<b>Solo para ti</b>
• Bloquea tu diario con un código o biometría.
• Empieza sin registrarte y guarda una copia de tus entradas y fotos en tu propio Google Drive.
• ¿Cambias de dispositivo? Restaura la copia y sigue donde te quedaste.
• Exporta tu diario en PDF o archivo de texto para conservarlo.

<b>A tu gusto</b>
• Elige entre 9 temas de ánimo, 7 colores de tema y distintas fuentes. 4 de los temas de ánimo son exclusivos de Plus.
• Destaca lo importante con color del texto y resaltado.
• En tablets, ve la lista y la entrada lado a lado.

<b>Plus (suscripción anual o mensual)</b>
• Escribe sin anuncios y agrega hasta 30 fotos por entrada.
• Disfruta de 4 temas de ánimo más y elige el color de tema que quieras.
• Usa listas de tareas, estadísticas avanzadas y PDF con diseño de libro.
• ¿Solo quieres quitar los anuncios? También hay una compra única.

Contacto: sjunh812@naver.com
```

App Store 설명 (2180자)

```text
¿También tienes un diario que dejaste a los pocos días?
En 1Day1Diary basta con una línea.
Si no hay mucho que contar, elige solo tu ánimo. Si hay mucho, agrega fotos y escribe todo lo que quieras.

Escribe poco, también vale
• Elige entre 15 estados de ánimo y crea tu diario de emociones.
• Agrega hasta 10 fotos por entrada y haz un diario con fotos.
• Completa automáticamente el clima de hoy y el lugar donde estás.
• Si sales a mitad de una entrada, el borrador se guarda.

Anímate a seguir
• Gana insignias, desde tu primera entrada hasta un mes perfecto.
• Mira cuántos días seguidos llevas escribiendo y compártelo con tus amigos.
• Recibe un recordatorio a la hora que elijas.

Vuelve a esos días
• Mira los ánimos de todo un mes en un solo calendario.
• Descubre cuáles se repitieron más cada semana, mes y año.
• Encuentra una entrada antigua en segundos con la búsqueda.
• ¿Borraste algo por error? Tienes 30 días para restaurarlo.

Solo para ti
• Bloquea tu diario con un código o biometría.
• Empieza sin registrarte y guarda una copia de tus entradas y fotos en tu propio Google Drive.
• ¿Cambias de dispositivo? Restaura la copia y sigue donde te quedaste.
• Exporta tu diario en PDF o archivo de texto para conservarlo.

A tu gusto
• Elige entre 9 temas de ánimo, 7 colores de tema y distintas fuentes. 4 de los temas de ánimo son exclusivos de Plus.
• Destaca lo importante con color del texto y resaltado.
• En iPad, ve la lista y la entrada lado a lado.

Plus (suscripción anual o mensual)
• Escribe sin anuncios y agrega hasta 30 fotos por entrada.
• Disfruta de 4 temas de ánimo más y elige el color de tema que quieras.
• Usa listas de tareas, estadísticas avanzadas y PDF con diseño de libro.
• ¿Solo quieres quitar los anuncios? También hay una compra única.

Contacto: sjunh812@naver.com

Acerca de Plus
• Se renueva automáticamente cada año o cada mes, según tu plan, salvo que la canceles al menos 24 horas antes de la fecha de renovación.
• Adminístrala o cancélala en Configuración > Cuenta de Apple > Suscripciones.

Términos de uso: https://sjunh812.pages.dev/en/1day1diary/terms/
Política de privacidad: https://sjunh812.pages.dev/en/1day1diary/privacy/
```

### 브라질 포르투갈어(pt-BR, você)

- Play 이름: 1 Day 1 Diary: Diário pessoal (29자)
- Play 간단한 설명: Sem assunto? Escolha só o humor. Muito para contar? Coloque fotos também. (73자)
- App Store 이름: 1Day1Diary - Diário simples (27자)
- App Store 부제: Crie o hábito de escrever (25자)
- App Store 키워드 (88자):

```text
pessoal,journal,humor,emoções,notas,fotos,privado,secreto,senha,gratidão,memórias,rotina
```

App Store 홍보 문구 (128자)

```text
Continue escrevendo e as insígnias vão se acumulando.
A primeira entrada, um mês completo, a primeira neve.
Qual será a próxima?
```

Play 자세한 설명 (1741자)

```text
Você também já começou um diário e parou dias depois?
No 1Day1Diary, uma linha já basta.
Sem muito para contar? Escolha só o humor. Tem muita coisa? Coloque fotos e escreva à vontade.

<b>Pode ser curtinho</b>
• Escolha entre 15 humores e crie seu diário de emoções.
• Coloque até 10 fotos por entrada e faça um diário com fotos.
• Preencha automaticamente o clima de hoje e o lugar onde você está.
• Saiu no meio da escrita? O rascunho fica salvo.

<b>Vontade de continuar</b>
• Ganhe insígnias, da primeira entrada a um mês completo.
• Veja há quantos dias seguidos você escreve e compartilhe com os amigos.
• Receba um lembrete no horário que escolher.

<b>Reveja seus dias</b>
• Veja os humores do mês inteiro em um só calendário.
• Descubra quais apareceram mais em cada semana, mês e ano.
• Encontre uma entrada antiga em segundos com a busca.
• Apagou sem querer? Dá para restaurar em até 30 dias.

<b>Só para você</b>
• Bloqueie seu diário com senha ou biometria.
• Comece sem cadastro e faça backup das entradas e fotos no seu próprio Google Drive.
• Trocou de aparelho? Restaure o backup e continue de onde parou.
• Exporte seu diário em PDF ou arquivo de texto para guardar.

<b>Do seu jeito</b>
• Escolha entre 9 temas de humor, 7 cores de tema e várias fontes. 4 dos temas de humor são exclusivos do Plus.
• Realce o que importa com cor do texto e destaque.
• Em tablets, veja a lista e a entrada lado a lado.

<b>Plus (assinatura anual ou mensal)</b>
• Escreva sem anúncios e coloque até 30 fotos por entrada.
• Tenha mais 4 temas de humor e escolha a cor de tema que quiser.
• Use checklists, estatísticas avançadas e PDF com visual de livro.
• Só quer remover os anúncios? Também há uma compra única.

Contato: sjunh812@naver.com
```

App Store 설명 (2068자)

```text
Você também já começou um diário e parou dias depois?
No 1Day1Diary, uma linha já basta.
Sem muito para contar? Escolha só o humor. Tem muita coisa? Coloque fotos e escreva à vontade.

Pode ser curtinho
• Escolha entre 15 humores e crie seu diário de emoções.
• Coloque até 10 fotos por entrada e faça um diário com fotos.
• Preencha automaticamente o clima de hoje e o lugar onde você está.
• Saiu no meio da escrita? O rascunho fica salvo.

Vontade de continuar
• Ganhe insígnias, da primeira entrada a um mês completo.
• Veja há quantos dias seguidos você escreve e compartilhe com os amigos.
• Receba um lembrete no horário que escolher.

Reveja seus dias
• Veja os humores do mês inteiro em um só calendário.
• Descubra quais apareceram mais em cada semana, mês e ano.
• Encontre uma entrada antiga em segundos com a busca.
• Apagou sem querer? Dá para restaurar em até 30 dias.

Só para você
• Bloqueie seu diário com senha ou biometria.
• Comece sem cadastro e faça backup das entradas e fotos no seu próprio Google Drive.
• Trocou de aparelho? Restaure o backup e continue de onde parou.
• Exporte seu diário em PDF ou arquivo de texto para guardar.

Do seu jeito
• Escolha entre 9 temas de humor, 7 cores de tema e várias fontes. 4 dos temas de humor são exclusivos do Plus.
• Realce o que importa com cor do texto e destaque.
• No iPad, veja a lista e a entrada lado a lado.

Plus (assinatura anual ou mensal)
• Escreva sem anúncios e coloque até 30 fotos por entrada.
• Tenha mais 4 temas de humor e escolha a cor de tema que quiser.
• Use checklists, estatísticas avançadas e PDF com visual de livro.
• Só quer remover os anúncios? Também há uma compra única.

Contato: sjunh812@naver.com

Sobre o Plus
• A assinatura é renovada automaticamente todo ano ou todo mês, conforme o plano, a menos que seja cancelada pelo menos 24 horas antes da data de renovação.
• Gerencie ou cancele em Ajustes > Conta Apple > Assinaturas.

Termos de Uso: https://sjunh812.pages.dev/en/1day1diary/terms/
Política de Privacidade: https://sjunh812.pages.dev/en/1day1diary/privacy/
```

### 독일어(de-DE, du)

- Play 이름: 1 Day 1 Diary – Tagebuch-App (28자)
- Play 간단한 설명: Nichts zu erzählen? Wähl nur deine Stimmung. Viel erlebt? Nimm Fotos dazu. (74자)
- App Store 이름: 1Day1Diary: Einfaches Tagebuch (30자)
- App Store 부제: Jeden Tag eine Zeile schreiben (30자)
- App Store 키워드 (92자):

```text
journal,stimmung,gefühle,notizen,fotos,privat,geheim,passwort,dankbarkeit,tracker,persönlich
```

App Store 홍보 문구 (145자)

```text
Schreib weiter, und nach und nach kommen Abzeichen dazu.
Der erste Eintrag, ein voller Monat, der erste Schnee.
Welches bekommst du als Nächstes?
```

Play 자세한 설명 (1879자)

```text
Hast du auch ein Tagebuch, das nach ein paar Tagen liegen blieb?
Bei 1Day1Diary reicht eine einzige Zeile.
Nichts zu erzählen? Wähl nur deine Stimmung. Viel erlebt? Nimm Fotos dazu und schreib drauflos.

<b>Kurz ist völlig okay</b>
• Wähle aus 15 Stimmungen und führe dein Stimmungstagebuch.
• Füge bis zu 10 Fotos pro Eintrag hinzu und mach daraus ein Fototagebuch.
• Lass das heutige Wetter und deinen Ort automatisch eintragen.
• Mittendrin aufgehört? Dein Entwurf bleibt gespeichert.

<b>Dranbleiben macht Spaß</b>
• Sammle Abzeichen, vom ersten Eintrag bis zum vollen Monat.
• Sieh, wie viele Tage in Folge du schon schreibst, und teile es mit Freunden.
• Lass dich zu deiner Wunschzeit ans Schreiben erinnern.

<b>Zurückblicken</b>
• Sieh die Stimmungen eines ganzen Monats in einem Kalender.
• Finde heraus, welche pro Woche, Monat und Jahr am häufigsten waren.
• Alte Einträge findest du über die Suche in Sekunden.
• Aus Versehen gelöscht? 30 Tage lang kannst du Einträge wiederherstellen.

<b>Nur für dich</b>
• Sperre dein Tagebuch mit Code oder Biometrie.
• Leg ohne Konto los und sichere Einträge und Fotos in deinem eigenen Google Drive.
• Neues Gerät? Stell dein Backup wieder her und schreib einfach weiter.
• Exportiere dein Tagebuch als PDF oder Textdatei.

<b>Ganz nach deinem Geschmack</b>
• Wähle aus 9 Stimmungsthemen, 7 Designfarben und verschiedenen Schriftarten. 4 der Stimmungsthemen gibt es mit Plus.
• Hebe Wichtiges mit Textfarbe und Markierung hervor.
• Auf Tablets stehen Liste und Eintrag nebeneinander.

<b>Plus (Jahres- oder Monatsabo)</b>
• Schreib ohne Werbung und füge bis zu 30 Fotos pro Eintrag hinzu.
• Freu dich auf 4 weitere Stimmungsthemen und wähle deine eigene Designfarbe.
• Nutze Checklisten, die erweiterte Statistik und PDFs im Buchdesign.
• Nur die Werbung stört? Die kannst du mit einem einmaligen Kauf entfernen.

Kontakt: sjunh812@naver.com
```

App Store 설명 (2231자)

```text
Hast du auch ein Tagebuch, das nach ein paar Tagen liegen blieb?
Bei 1Day1Diary reicht eine einzige Zeile.
Nichts zu erzählen? Wähl nur deine Stimmung. Viel erlebt? Nimm Fotos dazu und schreib drauflos.

Kurz ist völlig okay
• Wähle aus 15 Stimmungen und führe dein Stimmungstagebuch.
• Füge bis zu 10 Fotos pro Eintrag hinzu und mach daraus ein Fototagebuch.
• Lass das heutige Wetter und deinen Ort automatisch eintragen.
• Mittendrin aufgehört? Dein Entwurf bleibt gespeichert.

Dranbleiben macht Spaß
• Sammle Abzeichen, vom ersten Eintrag bis zum vollen Monat.
• Sieh, wie viele Tage in Folge du schon schreibst, und teile es mit Freunden.
• Lass dich zu deiner Wunschzeit ans Schreiben erinnern.

Zurückblicken
• Sieh die Stimmungen eines ganzen Monats in einem Kalender.
• Finde heraus, welche pro Woche, Monat und Jahr am häufigsten waren.
• Alte Einträge findest du über die Suche in Sekunden.
• Aus Versehen gelöscht? 30 Tage lang kannst du Einträge wiederherstellen.

Nur für dich
• Sperre dein Tagebuch mit Code oder Biometrie.
• Leg ohne Konto los und sichere Einträge und Fotos in deinem eigenen Google Drive.
• Neues Gerät? Stell dein Backup wieder her und schreib einfach weiter.
• Exportiere dein Tagebuch als PDF oder Textdatei.

Ganz nach deinem Geschmack
• Wähle aus 9 Stimmungsthemen, 7 Designfarben und verschiedenen Schriftarten. 4 der Stimmungsthemen gibt es mit Plus.
• Hebe Wichtiges mit Textfarbe und Markierung hervor.
• Auf dem iPad stehen Liste und Eintrag nebeneinander.

Plus (Jahres- oder Monatsabo)
• Schreib ohne Werbung und füge bis zu 30 Fotos pro Eintrag hinzu.
• Freu dich auf 4 weitere Stimmungsthemen und wähle deine eigene Designfarbe.
• Nutze Checklisten, die erweiterte Statistik und PDFs im Buchdesign.
• Nur die Werbung stört? Die kannst du mit einem einmaligen Kauf entfernen.

Kontakt: sjunh812@naver.com

Über Plus
• Das Abo verlängert sich je nach Tarif jährlich oder monatlich automatisch, wenn du nicht mindestens 24 Stunden vor dem Verlängerungsdatum kündigst.
• Verwalten oder kündigen kannst du es unter Einstellungen > Apple Account > Abonnements.

Nutzungsbedingungen: https://sjunh812.pages.dev/en/1day1diary/terms/
Datenschutzerklärung: https://sjunh812.pages.dev/en/1day1diary/privacy/
```

### 프랑스어(fr-FR, vous)

- Play 이름: 1 Day 1 Diary - Journal intime (30자)
- Play 간단한 설명: Rien à raconter ? Choisissez une humeur. Beaucoup à dire ? Ajoutez des photos. (78자)
- App Store 이름: 1Day1Diary - Journal simple (27자)
- App Store 부제: Prenez l’habitude d’écrire (26자)
- App Store 키워드 (92자):

```text
intime,carnet,humeur,émotions,notes,photos,privé,secret,verrou,gratitude,personnel,souvenirs
```

App Store 홍보 문구 (131자)

```text
Écrivez, et les badges s’ajoutent au fil des jours.
La première entrée, un mois complet, la première neige.
Quel sera le prochain ?
```

Play 자세한 설명 (2025자)

```text
Vous aussi, vous avez un journal abandonné au bout de quelques jours ?
Avec 1Day1Diary, une seule ligne suffit.
Rien à raconter ? Choisissez juste une humeur. Beaucoup à dire ? Ajoutez des photos et écrivez autant que vous voulez.

<b>Écrire, même un peu</b>
• Choisissez parmi 15 humeurs et tenez votre journal d’humeur.
• Ajoutez jusqu’à 10 photos par entrée pour en faire un journal photo.
• Laissez la météo du jour et votre lieu se remplir automatiquement.
• Vous quittez en cours de route ? Votre brouillon est enregistré.

<b>L’envie de continuer</b>
• Gagnez des badges, de la première entrée au mois complet.
• Voyez depuis combien de jours vous écrivez d’affilée et partagez-le avec vos amis.
• Recevez un rappel à l’heure de votre choix.

<b>Revoir les jours passés</b>
• Retrouvez les humeurs de tout un mois sur un seul calendrier.
• Découvrez celles qui reviennent le plus chaque semaine, mois et année.
• Retrouvez une ancienne entrée en quelques secondes grâce à la recherche.
• Supprimée par erreur ? Vous avez 30 jours pour la restaurer.

<b>Rien que pour vous</b>
• Verrouillez votre journal avec un code ou la biométrie.
• Commencez sans inscription et sauvegardez entrées et photos sur votre propre Google Drive.
• Nouvel appareil ? Restaurez votre sauvegarde et reprenez où vous en étiez.
• Exportez votre journal en PDF ou en fichier texte pour le garder.

<b>À votre goût</b>
• Choisissez parmi 9 thèmes d’humeur, 7 couleurs de thème et différentes polices. 4 thèmes d’humeur sont réservés à Plus.
• Faites ressortir ce qui compte avec la couleur du texte et le surlignage.
• Sur tablette, la liste et l’entrée s’affichent côte à côte.

<b>Plus (abonnement annuel ou mensuel)</b>
• Écrivez sans pub et ajoutez jusqu’à 30 photos par entrée.
• Profitez de 4 thèmes d’humeur en plus et de la couleur de thème de votre choix.
• Utilisez les listes à cocher, les statistiques avancées et les PDF mis en page comme un livre.
• Envie de retirer seulement la pub ? Un achat unique suffit.

Contact : sjunh812@naver.com
```

App Store 설명 (2388자)

```text
Vous aussi, vous avez un journal abandonné au bout de quelques jours ?
Avec 1Day1Diary, une seule ligne suffit.
Rien à raconter ? Choisissez juste une humeur. Beaucoup à dire ? Ajoutez des photos et écrivez autant que vous voulez.

Écrire, même un peu
• Choisissez parmi 15 humeurs et tenez votre journal d’humeur.
• Ajoutez jusqu’à 10 photos par entrée pour en faire un journal photo.
• Laissez la météo du jour et votre lieu se remplir automatiquement.
• Vous quittez en cours de route ? Votre brouillon est enregistré.

L’envie de continuer
• Gagnez des badges, de la première entrée au mois complet.
• Voyez depuis combien de jours vous écrivez d’affilée et partagez-le avec vos amis.
• Recevez un rappel à l’heure de votre choix.

Revoir les jours passés
• Retrouvez les humeurs de tout un mois sur un seul calendrier.
• Découvrez celles qui reviennent le plus chaque semaine, mois et année.
• Retrouvez une ancienne entrée en quelques secondes grâce à la recherche.
• Supprimée par erreur ? Vous avez 30 jours pour la restaurer.

Rien que pour vous
• Verrouillez votre journal avec un code ou la biométrie.
• Commencez sans inscription et sauvegardez entrées et photos sur votre propre Google Drive.
• Nouvel appareil ? Restaurez votre sauvegarde et reprenez où vous en étiez.
• Exportez votre journal en PDF ou en fichier texte pour le garder.

À votre goût
• Choisissez parmi 9 thèmes d’humeur, 7 couleurs de thème et différentes polices. 4 thèmes d’humeur sont réservés à Plus.
• Faites ressortir ce qui compte avec la couleur du texte et le surlignage.
• Sur iPad, la liste et l’entrée s’affichent côte à côte.

Plus (abonnement annuel ou mensuel)
• Écrivez sans pub et ajoutez jusqu’à 30 photos par entrée.
• Profitez de 4 thèmes d’humeur en plus et de la couleur de thème de votre choix.
• Utilisez les listes à cocher, les statistiques avancées et les PDF mis en page comme un livre.
• Envie de retirer seulement la pub ? Un achat unique suffit.

Contact : sjunh812@naver.com

À propos de Plus
• L’abonnement se renouvelle automatiquement chaque année ou chaque mois, selon votre formule, sauf résiliation au moins 24 heures avant la date de renouvellement.
• Gérez-le ou résiliez-le dans Réglages > Compte Apple > Abonnements.

Conditions d’utilisation : https://sjunh812.pages.dev/en/1day1diary/terms/
Politique de confidentialité : https://sjunh812.pages.dev/en/1day1diary/privacy/
```

### 검수 때 볼 것

- 스페인어는 중남미 기준이라 iOS 설정 앱 이름을 "Configuración"으로 썼다. 스페인 iOS는 "Ajustes"다.
- 독일어 iOS의 "Apple Account"가 그대로 영어인지, 프랑스어 "Compte Apple"·포르투갈어 "Conta Apple"·중국어 「Apple 帳號」「訂閱項目」이 지금 iOS 표기와 같은지 기기에서 본다.
