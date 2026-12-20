# 처음 소개 개편 계획

Android와 iOS 공통 Kotlin·Compose Multiplatform, Compottie와 기존 생성기를 쓴다. 최소 단위는 신규 폰 전체 경로다.

1. Figma에서 네 경로와 끝 그림을 확인받고 디자인을 점검한다.
2. shared/feature/welcome의 OnboardingScreen에서 진입 유형과 기존 두 칸 기준으로 장 목록을 만든다. 장의 의미를 키로 삼고 창 변경 시 마지막 유효 위치를 고른다. WelcomeGate의 완료 처리는 유지한다.
3. scripts/lottie/make_onboarding.py에서 기존 그림 함수를 활용해 새 장면 다섯 개를 벡터로 생성한다. OnboardingArt는 기존 DiaryLottie에 한 장씩 전달한다. 동작 줄이기 전환 시 끝으로 보낸다. 파일 실패 시 문구와 탐색은 독립적으로 동작한다.
4. 두 플랫폼에서 스토리보드의 시점과 실제 렌더링을 비교한다. 버튼을 누른 순간 그림이 끝나기를 기다리지 않는다.

## Constitution Check

I 이전과 복원 코드는 그대로 둔다. II 예시만 쓴다. III 무료 그림과 광고 없는 흐름을 유지한다. IV 외부 요청이 없다. V 기존 색과 글자 스타일을 쓴다. VI 창 크기 변경과 두 플랫폼을 시험한다. VII 조사와 확정 후 디자인 검사를 거친다. 설계 전후 위반 없음.
