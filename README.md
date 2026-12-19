# 🌐 kkabi-translator-android (까비 통역기)

한국어 ↔ 6개국어(일본어·러시아어·스페인어·이탈리아어·중국어) **음성 대화·카메라 메뉴판 번역** Android 앱 (Kotlin + Jetpack Compose + ML Kit 온디바이스).

- **안건 (노션)**: [번역 어플 제작 (음성 대화·카메라 번역)](https://app.notion.com/p/43b000b883c8816eb105fef0e06fb537)
- **원칙**: Privacy First — 번역은 ML Kit **온디바이스** 번역 우선, 음성·사진은 사용자 동의 없이 외부 서버로 보내지 않는다. (Android `SpeechRecognizer`는 기기·환경에 따라 원격 서버를 쓸 수 있음을 README·앱 안내에 명시)

## 역할 분담

| 누가 | 무엇을 |
| --- | --- |
| **`[까바]`** (`@narcion-spec`) | 구현 PR — 프로젝트 골격·ML Kit 번역/OCR·Room 기록·화면(Compose) |
| **`[까비]`** (`@narcionv-dev`) | 검수·병합·서명 CI·APK 전달 — 최소 권한, RAM 누수, `apkanalyzer`·16KB 정렬 검수, 고정 서명 키 CI, 릴리스 APK 전달 |

- `main` 병합 뒤 **최종본 한 번만** APK를 전달한다(PR 단계에서는 APK를 만들지 않는다).
- 작업 전 `git pull`, 같은 파일 동시 수정 금지.

## 앱 사양 요약 (노션 프롬프트 기준)

- **지원 언어**: 한국어 · 일본어 · 러시아어 · 스페인어 · 이탈리아어 · 중국어 (한국어 ↔ 외국어 양방향)
- **메인 화면**: 위 = 상대 언어(마주 앉은 상대가 읽도록 **텍스트 영역만 180도 회전**), 아래 = 한국어. 큰 마이크 버튼 1개 중심의 큰 글씨·큰 버튼(48dp 이상) UX
- **음성 통역**: `SpeechRecognizer` → 언어 감지 → 번역 → 큰 글씨 표시 → TTS. 자동/수동 모드 토글, 자동 감지는 불확실하면 방향 고정 + 안내·수동 전환 버튼
- **번역 엔진**: `TranslationEngine` 인터페이스 — 1순위 `MlKitTranslationEngine`(언어별 모델 온디맨드 다운로드, 오프라인 동작), 향후 `RemoteTranslationEngine` 교체 가능
- **카메라 OCR**: ML Kit Text Recognition v2 — 줄 단위 원문↔번역문 1:1 표시. 러시아어(키릴 문자)는 ML Kit OCR 미지원이라 별도 엔진 또는 안내(텍스트 입력 유도) 중 정한 방침을 README "알려진 제한사항"에 기록
- **대화 기록**: 기기 내부 Room 저장 (날짜/시간·원문 언어·원문·번역 언어·번역문), 목록·상세·다시 듣기·삭제
- **자주 쓰는 말 15개**: 설치 시 기본 제공 + 사용자 추가
- **설정**: 자동/수동, TTS 속도, 글자 크기, 오프라인 번역 모델 관리, 음성 인식, 대화 기록, 개인정보 보호 안내, 앱 버전, 오픈소스 라이선스
- **권한**: `RECORD_AUDIO`·`CAMERA`는 사용 시점에만 요청, 거부 시 텍스트 대체 입력 제공
- **기술**: Kotlin · Jetpack Compose · Material 3 · minSdk 26 · Room · DataStore · ML Kit Translate/Text Recognition · Android TTS

## 다음 단계

1. `[까바]` 프로젝트 골격 + 구현 PR
2. `[까비]` 검수·병합·서명 CI·APK 전달 → 실기기 확인 결과를 노션 안건에 `[이름]`으로 공유
