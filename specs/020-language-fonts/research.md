# 조사 결과

- 앱 언어를 기준으로 한다. 국가나 키보드는 화면 번역과 다를 수 있다. 일본어·중국어는 기본 시스템 글꼴을 유지하되 직접 선택한 글꼴을 덮어쓰지 않는다. [10年日記](https://apps.apple.com/jp/app/id6746846382)도 설정에서 일본어 글꼴을 고른다.
- [학교안심 그림일기](https://copyright.keris.or.kr/wft/fntDwnldView?fntGrpId=GFT202408200000000000001)은 실제 파일에서 한글 11,172자와 기본 영문·숫자를 확인했다. KERIS의 OFL 안내와 각 글꼴 배포본의 저작권 안내를 포함한다. 교보손글씨 2019는 기존 내보내기 제한을 지킨다.
- [My Diary](https://play.google.com/store/apps/details?id=com.uvdev.my_diary), [Journi](https://www.journiapp.com/de/acknowledgments/)의 손글씨 채택 사례를 참고했다. 국가별 인기나 모든 글꼴의 일기 앱 채택은 확인하지 못했다. 독일어 대문자 ẞ와 간체 일부 2급 한자 등은 대체 표기를 시험한다.
- [Play](https://developer.android.com/guide/playcore/feature-delivery/on-demand)와 [App Store](https://developer.apple.com/help/app-store-connect/reference/app-uploads/on-demand-resources-size-limits)에 원본을 나눠 올린다. Apple은 Background Assets 전환을 권장하지만 이번 기능은 기존 방식을 유지한다. 개발 빌드는 원본이 포함되므로 배포 크기의 근거로 쓰지 않는다.
- 기존 설정 하나만 백업하면 다른 언어에서 고른 값이 사라진다. ManifestCodec.kt가 미지 필드를 무시하므로 배지처럼 선택 항목을 추가한다. DB에 글꼴 파일을 넣거나 모든 글꼴을 복원 즉시 받을 필요가 없다.

## 원본 글꼴 검사

신규 30종 모두 영문 대소문자 52자와 숫자 10자를 지원한다. 저장소의 색 글자 검사에서 색 글자는 없었다. 빈 글자 검사에서는 辰宇落雁體의 U+010F(ď)와 Kalam의 사용자 정의 영역 U+F0001·U+F0002가 검출됐다. 이 문자는 빈칸으로 보일 수 있다. 辰宇落雁體는 OFL에서 이름을 보호하므로 배포 원본을 수정하지 않았다. Kalam도 배포 원본을 유지했다.
