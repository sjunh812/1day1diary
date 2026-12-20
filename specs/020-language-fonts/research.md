# 조사 결과

- 앱 언어를 기준으로 한다. 국가나 키보드는 화면 번역과 다를 수 있다. 일본어·중국어는 기본 시스템 글꼴을 유지하되 직접 선택한 글꼴을 덮어쓰지 않는다. [10年日記](https://apps.apple.com/jp/app/id6746846382)도 설정에서 일본어 글꼴을 고른다.
- [학교안심 그림일기](https://copyright.keris.or.kr/wft/fntDwnldView?fntGrpId=GFT202408200000000000001)은 실제 파일에서 한글 11,172자와 기본 영문·숫자를 확인했다. KERIS의 OFL 안내와 각 글꼴 배포본의 저작권 안내를 포함한다. 교보손글씨 2019는 기존 내보내기 제한을 지킨다.
- [My Diary](https://play.google.com/store/apps/details?id=com.uvdev.my_diary), [Journi](https://www.journiapp.com/de/acknowledgments/)의 손글씨 채택 사례를 참고했다. 국가별 인기나 모든 글꼴의 일기 앱 채택은 확인하지 못했다. 독일어 대문자 ẞ와 간체 일부 2급 한자 등은 대체 표기를 시험한다.
- [Play](https://developer.android.com/guide/playcore/feature-delivery/on-demand)와 [App Store](https://developer.apple.com/help/app-store-connect/reference/app-uploads/on-demand-resources-size-limits)에 원본을 나눠 올린다. Apple은 Background Assets 전환을 권장하지만 이번 기능은 기존 방식을 유지한다. 개발 빌드는 원본이 포함되므로 배포 크기의 근거로 쓰지 않는다.
- 기존 설정 하나만 백업하면 다른 언어에서 고른 값이 사라진다. ManifestCodec.kt가 미지 필드를 무시하므로 배지처럼 선택 항목을 추가한다. DB에 글꼴 파일을 넣거나 모든 글꼴을 복원 즉시 받을 필요가 없다.

## 원본 글꼴 검사

신규 30종 모두 영문 대소문자 52자와 숫자 10자를 지원한다. 저장소의 색 글자 검사에서 색 글자는 없었다. Kalam의 사용자 정의 영역 U+F0001·U+F0002는 빈칸으로 보일 수 있다.

## 번체 손글씨 교체

Android 36에서 辰宇落雁體를 고르면 설정 메뉴와 일기 일부가 사라지고 앱을 다시 열어도 그대로였다. 받은 파일은 원본과 SHA-256이 같았다. 별도 FreeType 검사에서도 원본을 렌더링할 때 `too many function definitions` 오류가 났다. iOS 26.2에서는 정상 표시됐다.

[대만 중화대학교가 소개한 清松手寫體](https://lis.chu.edu.tw/p/406-1052-25210%2Cr11.php?Lang=zh-tw) 중 8개 원본을 비교했다. [제작자가 공개한 1번](https://github.com/jasonhandwriting/JasonHandwriting/tree/e488583c07077850aa4a2a6280baa20374cccde2)은 둥근 볼펜 글씨다. 사용자가 선택한 1.48 원본은 8,921,060바이트다. SIL OFL에 따라 원본에 저작권과 이용허락 문구를 함께 제공한다. 대만 상용 한자 4,808자와 기본 영문·숫자·기호 94자를 17·45·51px로 각각 그려 빈 글자가 없음을 확인했다. 앱의 번체 예문 중 디자인 견본에만 나오는 昃은 기기 글꼴로 표시한다. 현지 추천 사례를 확인했으며 사용 순위는 확인하지 못했다.
