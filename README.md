# 🌐 kkabi-translator-android (까비 통역기)

한국어 ↔ 5개 외국어(일본어·러시아어·스페인어·이탈리아어·중국어) **음성 대화·카메라 메뉴판 번역** Android 앱 (Kotlin + Jetpack Compose + ML Kit 온디바이스).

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
- **메인 화면**: 위 = 상대 언어(상대가 읽도록 **텍스트와 `🎤 [상대언어] 말하기` 버튼을 180도 회전**), 아래 = 한국어. 가운데 컴팩트 `🎤 말하기`(54dp, 터치 48dp 이상) + 한 줄 `자동 | 수동` 토글, 하단 액션 바(카메라·기록·텍스트 입력)
- **음성 통역**: `SpeechRecognizer` → 언어 감지 → 번역 → 큰 글씨 표시 → TTS. 자동/수동 모드 토글, 상단 상대방 말하기 버튼은 상대 언어 locale을 `EXTRA_LANGUAGE`로 직접 지정해 즉시 인식 → 한국어 번역 → 한국어 TTS. 자동 감지는 불확실하면 방향 고정 + 안내·수동 전환 버튼
- **번역 엔진**: `TranslationEngine` 인터페이스 — 1순위 `MlKitTranslationEngine`(언어별 모델 온디맨드 다운로드, 오프라인 동작), 향후 `RemoteTranslationEngine` 교체 가능
- **카메라 OCR**: ML Kit Text Recognition v2 — 줄 단위 원문↔번역문 1:1 표시. 러시아어(키릴 문자)는 ML Kit OCR 미지원이라 별도 엔진 또는 안내(텍스트 입력 유도) 중 정한 방침을 README "알려진 제한사항"에 기록
- **대화 기록**: 기기 내부 Room 저장 (날짜/시간·원문 언어·원문·번역 언어·번역문), 목록·상세·다시 듣기·삭제
- **자주 쓰는 말 15개**: 설치 시 기본 제공 + 사용자 추가
- **설정**: 자동/수동, TTS 속도, 글자 크기, 오프라인 번역 모델 관리, 음성 인식, 대화 기록, 개인정보 보호 안내, 앱 버전, 오픈소스 라이선스
- **권한**: `RECORD_AUDIO`·`CAMERA`는 사용 시점에만 요청, 거부 시 텍스트 대체 입력 제공
- **기술**: Kotlin · Jetpack Compose · Material 3 · minSdk 26 · Room · DataStore · ML Kit Translate/Text Recognition · Android TTS

---

# 1차 구현 (2026-12-20)

`[민균]` 프롬프트 18항목과 `[Muse]`·`[키링]`·`[까비]`·`[까바]` 합의사항을 반영한 실제 동작 구현이다.

## 1. 앱 소개

**까비 통역기**는 한국인과 외국인이 휴대폰 한 대를 사이에 두고 마주 앉아 대화할 수 있는 통역 앱이다.
화면 위쪽은 상대방 언어를 상대가 바로 읽도록 **텍스트와 상대방 말하기 버튼을 180도 회전**해 보여 주고, 아래쪽은 한국어를 보여 준다.
가운데 말하기 버튼을 누르고 말하면 **음성 인식 → 언어 감지 → 번역 → 큰 글씨 표시 → TTS**까지 자동으로 진행하고,
상대방은 위쪽의 180° 회전된 `🎤 日本語 말하기` 버튼을 눌러 자기 언어로 말하기만 하면 된다.
메뉴판·간판은 **카메라로 찍어 줄 단위로 번역**한다. 번역은 ML Kit **온디바이스**에서 처리한다.

## 2. 주요 기능

- **메인 화면 (상하 2분할 · 세로 배치)**
  - 헤더: 제목 18sp·상태 12sp·설정 아이콘 48dp로 최소 높이
  - 상단 **상대방이 보는 창**: 상대 언어 결과. 텍스트와 **180° 회전된 `🎤 [상대언어] 말하기` 버튼**(높이 48dp)만 `rotationZ = 180°`, `🔊 다시 듣기` 버튼은 회전하지 않음. 상대방이 자기 버튼을 누르면 그 언어 locale을 바로 지정해 인식 → 한국어 번역 → 한국어 TTS
  - 가운데 조작부(슬림): 작은 **🎤 말하기** 버튼(높이 54dp, 터치 타깃 48dp 이상) + 한 줄 `자동 | 수동` 세그먼트 토글. 수동 모드에서는 가운데 버튼 문구가 선택한 방향의 말할 언어(`🎤 한국어` / `🎤 日本語` 등)를 보여 주고, 듣는 중에는 두 버튼 모두 `■ 중지`
  - 하단 **내가 보는 창 (한국어)**: 한국어 결과, 각 영역에 **🔊 다시 듣기**
  - 글자 크기 자동 조절(짧은 문장 64sp / 일반 46sp / 긴 문장 34sp) + 설정의 **큰 글씨 / 더 큰 글씨(×1.25)**
  - 긴 문장은 자동 줄바꿈 + 세로 스크롤, 높이 620dp 미만(작은 화면·가로 화면)에서는 컴팩트 스크롤 레이아웃(각 창 150dp)
  - 상태 표시: `🎤 듣는 중...` → `✏️ 음성을 글자로 바꾸는 중...` → `🌐 번역 중...` → `🔊 재생 중...` → `✅ 번역 완료`, 오류는 원인을 쉬운 한국어로 표시(아이콘+문구 병행, 색만으로 구분하지 않음)
  - 하단 액션 바 1줄(48dp): **📷 카메라 · 🕘 기록 · ⌨ 텍스트 입력** (`💬 자주 쓰는 말` 버튼은 메인에서 제거, `PhrasesScreen`·라우트·테스트는 유지)
  - 맨 아래 고정 **언어 선택 바**: `한국어 ↔` + 5개 상대 언어 칩(선택된 칩은 굵게 + ✓ 표시, 48dp 이상)
  - 상단 상태 표시: `● 오프라인 번역 가능` / `⚠ 번역 모델 필요` / `⏳ 번역 모델 다운로드 중` (네트워크 여부보다 "지금 번역 가능한 상태"를 안내)
- **음성 통역**
  - `SpeechEngine` 인터페이스 + `AndroidSpeechRecognizer` 구현(호출마다 생성·결과/취소 시 즉시 `destroy()`)
  - **인식 설정(`SpeechRecognizerConfig`)**: `EXTRA_LANGUAGE`·`EXTRA_LANGUAGE_PREFERENCE`에 선택 언어의 BCP-47 태그(`ko-KR`·`ja-JP`·`ru-RU`·`es-ES`·`it-IT`·`zh-CN`)를 정확히 넣는다. 외국어 발화가 문장 중간에 끊기지 않도록 침묵 완료 2000ms·거의 완료 1400ms·최소 길이 1500ms 힌트를 주고, `EXTRA_PARTIAL_RESULTS=true`(최종 결과가 비면 마지막 부분 발화 사용)·`EXTRA_MAX_RESULTS=5`로 후보를 받는다
  - **양방향 직접 말하기**: 상단 상대방 창의 180° 회전된 `🎤 [상대언어] 말하기` 버튼을 누르면 `MainViewModel.startListeningAsPartner()`가 `partnerLanguage`를 인식기에 바로 지정해 **자동 감지 없이** 상대 언어 → 한국어 번역 → 한국어 TTS까지 한 번에 진행한다. 같은 버튼을 듣는 중에 다시 누르면 중지, 다른 언어로 듣는 중이면 끊고 상대 언어로 다시 듣는다. 수동 모드 방향 설정은 바꾸지 않는다
  - **연속 대화(자동 턴 교대)**: 자동 모드에서 가운데 `🎤 말하기` 버튼을 누르면 `isContinuousConversation=true`로 연속 대화 세션이 시작되고 `■ 중지`를 누르거나 화면을 벗어나기 전까지 이어진다(수동 모드는 기존처럼 1회 인식 후 멈춤). 첫 턴은 한국어로 듣고(상대 언어가 인식되면 자동 감지가 그대로 한국어로 번역), 발화 인식 → 자동 언어 판별·번역 → 결과 표시 → **TTS 재생 완료 대기**(`AndroidTtsEngine.speak`는 `UtteranceProgressListener` 완료/오류/중지까지 suspend) → **300ms 에코 방지 쿨다운**(`ContinuousConversationPolicy.ECHO_COOLDOWN_MS`) → 방금 번역된 대상 언어(한국어 ↔ 상대 언어)로 다음 턴 `recognize()` 자동 시작. 연속 대화 중에는 짧고 확실한 발화를 반대 언어로 다시 듣지 않아 짧은 대답(`네`·`はい`)도 바로 번역한다. 일시적 무음(`NoMatch`/`NoSpeech`)은 같은 턴으로 다시 듣고 **연속 3회**(`MAX_CONSECUTIVE_SILENCES`)면 `"음성이 입력되지 않아 연속 대화를 마쳤습니다."` 안내와 함께 종료한다. 마이크 권한 거부·치명적 오류·`■ 중지`·텍스트 입력 시작·수동 전환·`onCleared()` 시 즉시 플래그를 내리고 `speechEngine.cancel()`+`ttsEngine.stop()`. 연속 대화 중 상단 상대 언어 버튼을 누르면 그 턴은 상대 언어로 직접 듣고 한국어로 번역한 뒤 다음 턴(한국어)으로 이어진다. 상태 띠에는 `🎙️ 한국어 듣는 중 · 연속 대화` / `🎙️ 日本語 듣는 중 · 연속 대화`처럼 현재 듣는 차례 언어를 표시하고 가운데 버튼은 `■ 중지`로 표시한다
  - **자동 모드**: 말한 글의 언어를 `ML Kit Language ID` + 문자셋 보조 판별(`ScriptLanguageHeuristics`: 한글 → 한국어, 가나 → 일본어, 키릴 → 러시아어, 한자만 → ML Kit으로 중국어/일본어, 라틴 → ML Kit으로 스페인어/이탈리아어, ñ·¿·¡는 스페인어 우대)로 감지해 방향 결정
  - **자동 감지 안정화**: 확신하지 못하면 방향을 바꾸지 않고 `"언어를 확실하게 감지하지 못했습니다. 현재 언어(한국어 ↔ ○○)를 유지합니다."` 안내 + **"한국어로 말했어요 / ○○로 말했어요"** 수동 버튼 표시. 다른 외국어로의 자동 전환은 매우 높은 신뢰도(0.95 이상, 가나·키릴 등)이거나 같은 결과가 연속 2번 쌓였을 때만 한다(`AutoLanguagePolicy`)
  - **`[Muse]` 반영 재인식**: 자동 모드에서 첫 인식 결과가 짧거나(8자 이하), 인식 신뢰도가 낮거나(0.6 미만), 감지가 애매하거나, 반대 언어로 보이면 **반대 언어로 한 번 더 인식**해 더 잘 맞는 쪽을 고른다(`AutoRecognitionPolicy.secondAttemptLanguage`). 첫 인식이 실패(NoMatch 등)해도 반대 언어로 다시 시도하며, 반대 언어의 정확한 locale 태그가 `EXTRA_LANGUAGE`로 들어간다
  - **수동 모드**: `한국어 → 日本語` / `日本語 → 한국어` 방향 버튼으로 직접 선택. 가운데 말하기 버튼 문구가 선택한 말할 언어를 보여 주고, 상단 상대방 버튼은 언제나 상대 언어로 바로 듣는다
  - 감지 상태 표시: `자동 감지 중` / `한국어 감지` / `일본어 감지` / `다른 언어 감지` / `언어 감지 실패`
- **번역**: `TranslationEngine` 인터페이스 — 기본 `MlKitTranslationEngine`(온디바이스, 모델 온디맨드 다운로드·삭제). 모델이 없으면 `"이 언어의 오프라인 번역 모델이 필요합니다."` + 다운로드 버튼. 실패해도 앱이 멈추지 않고 원인을 표시
- **TTS**: `TtsEngine` + `AndroidTtsEngine` — 언어별 locale(`ko-KR` 등), 속도 3단(느리게 0.75× / 보통 1.0× / 빠르게 1.3×), 다시 듣기, 첫 실행 시 6개 언어 음성 데이터 보유 여부 확인. 미지원 시 `"이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치..."` 안내(번역문은 그대로 표시)
- **카메라 OCR**: `OcrEngine` + `MlKitOcrEngine` — 선택 언어에 맞는 모델 자동 선택(한국어/일본어/중국어 전용 모델, 스페인어·이탈리아어는 라틴 모델). Y좌표 기준 줄 정렬(`OcrLineMatcher`)로 원문↔번역 1:1 매칭, 비트맵은 OCR 직후 `recycle()`, 원본 사진 파일은 읽자마자 삭제(저장하지 않음). 러시아어는 `"사진 인식 미지원 → 텍스트로 입력해 주세요"` 안내 + 텍스트 입력 이동
- **대화 기록**: Room 로컬 저장(날짜/시간·원문 언어·원문·번역 언어·번역문), 목록·상세·🔊 다시 듣기·삭제·전체 삭제(확인 창). 외부 서버로 보내지 않음
- **자주 쓰는 말**: 설치 시 기본 15개(번역 엔진을 거치지 않는 **검수된 고정 번역 5개 언어분**), 사용자 문장 추가(누르면 엔진이 번역)·즐겨찾기(★)·삭제, 누르면 즉시 번역 + TTS
- **설정**: 번역 모드(자동/수동), TTS 속도(+미리 듣기), 글자 크기, 오프라인 언어 모델 관리, 음성 인식·TTS 음성 데이터 안내(언어별 상태, 시스템 설정 열기), 대화 기록 관리, 개인정보 보호 안내, 앱 버전, 오픈소스 라이선스
- **오프라인 모델 관리**: 6개 언어별 `설치됨 / 미설치 / 다운로드 중 / 오류`, [다운로드]·[삭제](확인 창), 진행 표시, Wi-Fi 권장 안내, 첫 실행 시 **일본어·한국어 먼저 받기** 안내
- **권한**: `RECORD_AUDIO`는 말하기 버튼을 처음 누를 때, `CAMERA`는 카메라 화면에 들어올 때만 요청. 거부 시 `"마이크를 사용할 수 없습니다."` / `"카메라를 사용할 수 없습니다."` + **[텍스트로 입력] [권한 다시 요청]** 제공

## 3. 지원 언어

| 언어 | 태그 | 비고 |
| --- | --- | --- |
| 한국어 | `ko-KR` | 기준 언어(화면 아래 영역) |
| 일본어 | `ja-JP` | 첫 실행 추천 모델 |
| 러시아어 | `ru-RU` | OCR(사진 인식) 미지원 → 텍스트 입력 안내 |
| 스페인어 | `es-ES` | 라틴 문자 OCR |
| 이탈리아어 | `it-IT` | 라틴 문자 OCR |
| 중국어 | `zh-CN` | 중국어 OCR 모델 |

기본 방향은 **한국어 ↔ 외국어**이며 외국어 ↔ 한국어 양방향을 지원한다.

## 4. 기술 스택

- Kotlin 2.0.21 · Jetpack Compose(BOM 2024.10.01, Material 3 1.3.1) · AGP 8.7.3 · Gradle 8.9 · JDK 17
- minSdk 26 / targetSdk 35 / compileSdk 35
- MVVM + 수동 DI(`di/AppContainer`) — 화면과 비즈니스 로직 분리
- Room 2.6.1(KSP 2.0.21-1.0.28) · DataStore Preferences 1.1.1 · Navigation Compose 2.8.4
- ML Kit: `translate:17.0.3`, `language-id:17.0.6`, `text-recognition:16.0.1`, `text-recognition-japanese/chinese/korean:16.0.1`
- CameraX 1.4.0 (PreviewView + ImageCapture)
- 단위 테스트: JUnit 4.13.2 · kotlinx-coroutines-test 1.8.1

### 프로젝트 구조

```
app/src/main/java/com/kkabi/translator/
├─ TranslatorApplication.kt · MainActivity.kt
├─ di/AppContainer.kt
├─ domain/model/        AppLanguage · TranslationResult · ConversationItem · Phrase · BuiltInPhrases · UserSettings
├─ data/local/          TranslationHistoryEntity/Dao · PhraseEntity/Dao · TranslatorDatabase
│                       AppPreferences(DataStore) · HistoryRepository · PhraseRepository
├─ translation/         TranslationEngine · MlKitTranslationEngine · RemoteTranslationEngine · ModelState · TranslationException
├─ speech/              SpeechEngine · AndroidSpeechRecognizer · TtsEngine · AndroidTtsEngine
│                       LanguageDetector · MlKitLanguageDetector · ScriptLanguageHeuristics
│                       LanguageDecisionCombiner · AutoLanguagePolicy · AutoRecognitionPolicy
├─ ocr/                 OcrEngine · MlKitOcrEngine · OcrLanguageSupport · OcrLineMatcher · OcrModels
├─ ui/main/             MainScreen · MainViewModel · MainUiState · MainStatusText · ResultTextSizing · ModelReadiness
├─ ui/camera/           CameraScreen · CameraViewModel
├─ ui/history/          HistoryScreen · HistoryViewModel
├─ ui/phrases/          PhrasesScreen · PhrasesViewModel
├─ ui/settings/         SettingsScreen · ModelManagementScreen · SettingsViewModel
├─ ui/components/       CommonComponents
├─ ui/theme/            Theme
├─ navigation/          TranslatorNavHost
└─ util/                TaskExtensions · ImageDecoder · ConnectivityObserver · Formatters

app/src/test/java/com/kkabi/translator/   ← JVM 단위 테스트 190개 (fakes 포함)
```

## 5. Android Studio에서 열기

1. Android Studio(최신 안정판, JDK 17 포함)를 실행한다.
2. **File > Open**에서 이 저장소 폴더(`kkabi-translator-android`)를 연다.
3. Gradle Sync가 끝나면 실행 구성에서 `app`을 고르고 기기/에뮬레이터에서 실행한다.
4. `local.properties`(`sdk.dir=...`)는 Android Studio가 자동으로 만들며 Git에 커밋하지 않는다(`.gitignore`).

## 6. Gradle 빌드 방법

```bash
# 프로젝트 루트에서
./gradlew assembleDebug          # Debug APK
./gradlew testDebugUnitTest      # JVM 단위 테스트
./gradlew assembleRelease        # Release APK (서명 설정 필요 — 아래 참고)
```

Windows:

```bat
gradlew.bat assembleDebug
```

## 7. Debug APK 빌드 방법

```bash
./gradlew assembleDebug
```

- 결과물: `app/build/outputs/apk/debug/app-debug.apk`
- `keystore.properties`(또는 고정 서명 환경변수)가 준비돼 있으면 debug 빌드도 그 키로 서명된다.

## 8. Release APK 빌드 방법

```bash
./gradlew assembleRelease
```

- 결과물: `app/build/outputs/apk/release/app-release.apk`
- 기본값은 R8 축소·난독화·리소스 축소 켜짐(`isMinifyEnabled = true`, `isShrinkResources = true`, 규칙 `app/proguard-rules.pro`).
- 서명 키가 없으면 **unsigned** APK가 나온다(설치하려면 서명 필요).
- 긴급하게 R8 없이 빌드: `./gradlew assembleRelease -PkkabiReleaseMinify=false`
- 서명 키 없이 기기 설치·확인용으로 debug 키 서명: `./gradlew assembleRelease -PkkabiReleaseDebugSign=true`
- `versionName`/`versionCode`는 Gradle에서 관리한다. 로컬 빌드는 `1.0.1`(`versionCode 1`), CI에서는 `GITHUB_RUN_NUMBER`로 자동 증가(`versionName 1.0.<run>`, `versionCode <run>`).

## 9. APK 설치 방법

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 또는 릴리스
adb install -r app/build/outputs/apk/release/app-release.apk
```

- 기기에 파일을 복사해 설치하려면 **알 수 없는 앱 설치** 권한을 허용해야 한다.
- 같은 서명 키로 서명하면 `versionCode`가 더 높은 APK를 덮어써 설치할 수 있다(고정 서명 키 사용 권장).

## 10. Release 서명 방법

`app/build.gradle.kts`는 아래 우선순위로 서명 정보를 읽는다.

1. **`keystore.properties`** (저장소 루트, **커밋 금지**)

   ```properties
   storeFile=/절대/또는/상대/경로/release-keystore.jks
   storePassword=키스토어-비밀번호
   keyAlias=kkabi
   keyPassword=키-비밀번호
   ```

2. **Gradle 프로퍼티 / 환경변수**(고정 서명 CI용 — 까비 CI와 같은 이름)
   - `-PkkabiSigningStoreFile=...` 또는 `ANDROID_KEYSTORE_PATH`
   - `-PkkabiSigningStorePassword=...` 또는 `ANDROID_KEYSTORE_PASSWORD`
   - `-PkkabiSigningKeyAlias=...` 또는 `ANDROID_KEY_ALIAS`
   - `-PkkabiSigningKeyPassword=...` 또는 `ANDROID_KEY_PASSWORD`

값이 준비되면 `release`(그리고 `debug`) 빌드가 그 키로 서명된다(`enableV1Signing`, `enableV2Signing`).
`keystore.properties`·`*.jks`·`*.keystore`는 `.gitignore`에 있어 실수로 커밋되지 않는다.

### 고정 서명 CI (`.github/workflows/build-apk.yml` · `ci/ci.sh`)

- `main` 푸시·PR·수동 실행마다 `ci/ci.sh`의 단계(`sdk` → `prepare-signing` → `test` → `build` → `verify`)를 실행해 debug·release APK를 빌드하고 아티팩트 `translator-release-apk`·`translator-debug-apk`로 올린다.
- 서명 키는 저장소 시크릿 `ANDROID_SIGNING_BUNDLE_BASE64`(keystore + `signing.properties` tar.gz → base64, alias `translator`)로 복원하며 키·비밀번호는 저장소에 커밋하지 않는다. 시크릿이 비면 debug 키로 폴백한다.
- `verify` 단계에서 release APK의 서명 인증서 SHA-256이 `EXPECTED_SIGNING_SHA256`(`182bbd58cfb08a96b0bf99b6c4eb73bb722d6fed31a9d072db940d67ce0da8e3`)과 일치하는지 확인한다.
- 로컬에서 같은 절차로 검증할 때: `ANDROID_KEYSTORE_PATH=<jks> ANDROID_KEY_ALIAS=translator ANDROID_KEYSTORE_PASSWORD=... bash ci/ci.sh build <jks>` 후 `EXPECTED_SIGNING_SHA256=<지문> bash ci/ci.sh verify <jks>`.
- 고정 서명 키 파일은 `downloads/translator-signing/translator-release.jks`에 보관하고 비밀번호는 사용자 볼트(`TRANSLATOR_KEYSTORE_PASSWORD`)에 있다.

## 11. Keystore 생성 방법

```bash
keytool -genkeypair -v -keystore release-keystore.jks -alias kkabi \
  -keyalg RSA -keysize 2048 -validity 10000
```

생성한 키스토어는 저장소 밖 안전한 곳에 보관하고, 위 `keystore.properties`에 경로와 비밀번호를 적는다.
**한 번 배포한 키는 바꾸지 말 것** — 바꾸면 기존 앱 위에 덮어쓰기 업데이트가 되지 않는다.

## 12. API Key가 필요한 경우 설정 방법

- 기본 앱은 **API 키가 필요 없다**. 번역·언어 감지·OCR 모두 ML Kit 온디바이스 기능이며 키를 코드에 하드코딩하지 않는다.
- 나중에 외부 번역 API를 붙일 때는 `RemoteTranslationEngine` 인터페이스를 구현하고:
  - 키는 코드·저장소에 넣지 말고 `local.properties`에서 `BuildConfig`로 주입하거나 서버 프록시를 쓴다(`buildFeatures.buildConfig = true`).
  - 첫 사용 전에 `"외부 번역 서비스를 사용합니다. 입력한 텍스트가 외부 서버로 전송될 수 있습니다."` 안내와 동의를 받고, 어떤 API·어떤 데이터가·왜 전송되고 저장되는지를 화면에 표시한다.

## 13. 개인정보 보호

- **번역**: ML Kit 온디바이스 번역 — 입력한 텍스트를 외부 서버로 보내지 않는다. 모델을 한 번 받으면 오프라인에서 동작한다.
- **음성**: `SpeechRecognizer`에 넘기며, 앱은 음성을 녹음 파일로 저장하지 않는다.
- **사진**: 촬영 사진은 OCR에만 쓰고 **기기에 저장하지 않으며** 캐시 파일도 읽는 즉시 삭제, 비트맵은 OCR 직후 `recycle()`한다.
- **저장**: 대화 기록·자주 쓰는 말은 Room, 설정은 DataStore로 **기기 안에만** 저장한다. OCR은 결과 텍스트만 기록에 남긴다.
- **백업 차단**: `android:allowBackup="false"` + `res/xml/data_extraction_rules.xml`로 클라우드 백업·기기 간 전송에서 앱 데이터를 제외한다.
- **권한 최소화**: `RECORD_AUDIO`·`CAMERA`는 기능 사용 시점에만 요청하고, 거부해도 텍스트 입력으로 사용할 수 있다. `INTERNET`·`ACCESS_NETWORK_STATE`는 모델 다운로드와 연결 상태 표시에만 쓴다. `usesCleartextTraffic="false"`.
- 앱 안내: **설정 > 개인정보 보호 안내**.

## 14. 음성 인식의 서버 사용 가능성

- 음성 인식은 Android 표준 `SpeechRecognizer`(`RecognizerIntent.ACTION_RECOGNIZE_SPEECH`)를 사용한다.
- **실제 인식은 기기의 음성 서비스(Google 앱 등)가 처리**하므로, 기기·설정·언어 팩 유무에 따라 **인식 과정에서 원격 서버가 사용될 수 있다.** 앱이 이를 강제로 막거나 켜지 않고 기기 기본값을 따르며, 이 사실을 README와 **설정 > 음성 인식 · TTS 음성 데이터**·개인정보 보호 안내에 명시한다.
- `SpeechEngine`을 인터페이스로 두어 나중에 온디바이스 전용 인식기로 교체할 수 있다.

## 15. 오프라인 번역 모델 설치 방법

1. 앱 첫 실행 시 **"오프라인 번역 준비"** 안내에서 **[⬇️ 일본어·한국어 받기]**를 누른다(아니면 [나중에]).
2. 또는 **설정 > 오프라인 언어 모델**에서 언어별 **[다운로드]** / **[삭제]**.
   - 표시 순서: 한국어 · 일본어 · 중국어 · 러시아어 · 스페인어 · 이탈리아어
   - 언어당 약 30MB, **Wi-Fi 연결 권장**(모바일 데이터에서도 받을 수 있음)
   - 다운로드 중에는 진행 표시가 나타나고, 끝나면 `✓ 설치됨`
3. 처음에는 **일본어**를 먼저 받고, 나머지 언어는 필요할 때 그때그때 받는다. 한국어↔외국어 번역에는 두 언어 모델이 모두 필요하다.
4. 메인 화면 상단에서 현재 상태를 확인한다: `● 오프라인 번역 가능` / `⚠ 번역 모델 필요` / `⏳ 번역 모델 다운로드 중`.
5. 모델을 한 번 받으면 인터넷이 없어도 번역된다. 필요 없는 모델은 삭제해 저장 공간을 줄일 수 있다.

## 16. 알려진 제한사항

- **러시아어 사진(OCR) 인식 미지원**: ML Kit Text Recognition v2는 라틴·한국어·일본어·중국어·데바나가리만 지원하고 **키릴 문자는 지원하지 않는다**(`[키링]` 2안). 카메라 화면에서 러시아어를 고르면 `"사진 인식 미지원 → 텍스트로 입력해 주세요"` 안내와 [텍스트로 입력] 버튼을 보여 준다.
- **SpeechRecognizer의 서버 사용 가능성**: 위 14번 참고. 기기에 따라 오프라인 언어 팩이 없으면 네트워크가 필요할 수 있고, 반대로 일부 기기에서는 오프라인 인식만 될 수도 있다.
- **ML Kit 번역 품질**: 오프라인·개인정보에는 강점이 있으나 고유명사·긴 문장·구어체(특히 러시아어·스페인어·이탈리아어)는 직역·어색할 수 있다. ML Kit은 영어를 경유해 번역하며, 원문·번역문 두 언어 모델만 확인한다. `RemoteTranslationEngine` 인터페이스로 교체 여지 유지.
- **자동 언어 감지**: 짧은 발화는 ML Kit Language ID가 흔들릴 수 있어 반대 언어로 한 번 더 인식해 비교하지만, 완전히 다른 제3의 언어(예: 영어)는 지원하지 않는 언어로 처리해 방향을 유지하고 수동 버튼을 보여 준다.
- **TTS 음성 데이터**: 기기 TTS 엔진에 이탈리아어·러시아어 등 음성 데이터가 없으면 무음이 될 수 있다. 이때 앱은 안내를 띄우고 번역 텍스트는 그대로 보여 준다.
- **모델 다운로드 진행률**: ML Kit `RemoteModelManager.download()`는 세부 진행률 콜백이 없어 "다운로드 중..." 표시(불확정 진행 막대)로 보여 준다.
- **테스트 범위**: JVM 단위 테스트(190개)로 언어 감지·자동 모드·양방향 직접 말하기·연속 대화(자동 턴 교대)·인식 설정(언어 태그·침묵 힌트)·번역 방향·모델 관리·기록·자주 쓰는 말·OCR 정렬/매칭·상태 표시를 검증했다. 실제 마이크·카메라·ML Kit 모델 다운로드·TTS 재생·연속 대화의 실제 에코 방지는 실기기 확인이 필요하다(실기기 E2E는 `[까비]`·`[키링]` 확인 항목).
- **Android Studio UI 테스트 없음**: Compose UI 테스트(instrumented)는 기기/에뮬레이터가 필요해 이번 1차 구현에는 포함하지 않았다.
- **ABI**: 16KB 페이지 크기 기기 지원과 용량 절감을 위해 `arm64-v8a`(64비트 ARM) 전용으로 빌드한다. ML Kit이 함께 배포하는 32비트 라이브러리는 LOAD 정렬이 4KB라 제외했다(최신 안드로이드 폰은 모두 arm64-v8a).

## 17. 문제 해결 방법

| 증상 | 해결 |
| --- | --- |
| `"이 언어의 오프라인 번역 모델이 필요합니다."` | 표시된 **[⬇️ 번역 모델 다운로드]** 또는 설정 > 오프라인 언어 모델에서 해당 언어와 한국어 모델을 받는다. 네트워크 연결 확인 |
| 모델 다운로드 실패 | Wi-Fi/모바일 데이터 연결 확인 후 다시 시도. 실패한 모델은 `⚠️` 상태로 남고 [다운로드]를 다시 누를 수 있다 |
| `"음성을 인식하지 못했습니다."` | 조용한 곳에서 마이크 버튼을 누르고 조금 더 길게 말한다. 또는 **[⌨ 텍스트로 입력]** |
| 마이크/카메라 권한 거부 | 안내 카드의 **[권한 다시 요청]** 또는 Android 설정 > 앱 > 까비 통역기 > 권한에서 허용. 거부 상태에서도 텍스트 입력은 가능 |
| `"이 언어의 음성 출력을 사용할 수 없습니다."` | **설정 > TTS 음성 데이터 설치**(또는 설정 화면의 [TTS 음성 데이터 설치] 버튼)에서 음성 데이터를 설치. 번역 결과는 정상 표시 |
| `"텍스트를 인식하지 못했습니다."` | 글자가 크고 또렷하게, 그림자 없이 밝은 곳에서 다시 촬영. 카메라 화면에서 사진 속 언어를 올바르게 고른다 |
| 언어가 자동으로 안 바뀜 | 상단의 감지 상태와 수동 전환 버튼을 확인하거나, **수동** 모드로 방향을 직접 고른다 |
| 앱이 커서 설치 공간이 부족 | release 빌드는 R8로 축소되며, 필요 없는 모델은 설정 > 오프라인 언어 모델에서 삭제 |
| 빌드 시 OutOfMemory | `gradle.properties`의 `org.gradle.jvmargs` 조정, `--no-daemon --max-workers=1`로 빌드 |

## 18. Release APK

- Release 빌드: `./gradlew assembleRelease`
- 결과물 경로: **`app/build/outputs/apk/release/app-release.apk`**
- 서명: 10번·11번 참고(`keystore.properties` 또는 고정 서명 프로퍼티/환경변수). 서명 정보가 없으면 unsigned로 생성된다.
- 로컬 확인용 debug 키 서명: `./gradlew assembleRelease -PkkabiReleaseDebugSign=true` → 같은 경로에 설치 가능한 APK 생성
- 저장소 정책상 PR 단계에서는 APK를 올리지 않고, `main` 병합 뒤 최종본 한 번만 `[까비]`가 전달한다.

---

## 구현 검증 (2026-12-20, PR #4 연속 대화 반영 후 로컬)

- `./gradlew testDebugUnitTest` — **190개 테스트 모두 통과**
  - 언어 태그·로케일(`AppLanguageTest`), 내장 15문장 검수 번역(`BuiltInPhrasesTest`)
  - 문자셋 판별·결합 감지(`ScriptLanguageHeuristicsTest`, `LanguageDecisionCombinerTest`)
  - 인식 언어 태그(`ko-KR`·`ja-JP`·`ru-RU`·`es-ES`·`it-IT`·`zh-CN`)·침묵/최소 길이 힌트·부분/후보 결과·자동 재인식 태그(`SpeechRecognizerConfigTest`)
  - 자동 언어 전환 정책·반대 언어 재인식(`AutoLanguagePolicyTest`, `AutoRecognitionPolicyTest`)
  - 수동 6개 언어 양방향·양방향 직접 말하기(상대 언어 직접 지정 → 한국어 번역·한국어 TTS, 수동 방향 덮어쓰기, 듣는 중 중지·전환)·자동 모드 외국어 재인식·감지 실패 수동 전환·모델 없음·TTS 미지원·기록 실패·권한 거부·텍스트 입력·다시 듣기·설정 유지·첫 실행 안내(`MainViewModelTest`)
  - 연속 대화(자동 턴 교대): 한국어 → 상대 언어 번역+TTS → TTS 완료·300ms 쿨다운 뒤 상대 언어 턴 자동 전환 → 상대 언어 → 한국어 번역+TTS → 한국어 턴 자동 전환, TTS 재생 중에는 다음 턴을 시작하지 않음, `■ 중지`(듣는 중·TTS 중) 즉시 종료, 연속 무음 3회 종료 안내, 일시적 무음 1회 같은 턴 재시도, 연속 중 상대 언어 말하기 버튼 끼어들기 뒤 한국어 턴 계속, 수동 모드 1회 유지, 텍스트 입력 시작 시 종료, 수동 전환 시 종료, 상태 문구 `🎙️ 한국어/日本語 듣는 중 · 연속 대화`(`ContinuousConversationPolicyTest`, `MainViewModelTest`, `MainStatusTextTest`)
  - OCR 모델 자동 선택·러시아어 미지원·Y좌표 정렬·1:1 매칭·줄별 실패(`OcrLanguageSupportTest`, `OcrLineMatcherTest`, `CameraViewModelTest`)
  - 대화 기록·자주 쓰는 말·설정·모델 관리(`HistoryViewModelTest`, `PhrasesViewModelTest`, `SettingsViewModelTest`)
  - 글자 크기 자동 조절·180도 회전 상수·상태 문구·오프라인 상태(`ResultTextSizingTest`, `MainStatusTextTest`, `ModelReadinessTest`)
  - 메인 레이아웃 규격·상단 상대방 말하기 버튼(44~48dp/터치 48dp)·중앙 말하기 문구(`MainLayoutSpecTest`)
  - DataStore 설정 매핑(`AppPreferencesMappingTest`)
- `./gradlew assembleDebug` — 성공 (`app/build/outputs/apk/debug/app-debug.apk`)
- `./gradlew assembleRelease -PkkabiReleaseMinify=false -PkkabiReleaseDebugSign=true` — 성공 (`app/build/outputs/apk/release/app-release.apk`, release 빌드 설정·서명 경로 확인)
  - 기본 R8 축소 release는 이 로컬 샌드박스의 JVM 메모리 제한으로 R8 단계가 끝나지 않아 **까비 CI에서 확인이 필요**하다(코드 오류가 아닌 환경 메모리 한계).
- PR 단계에서는 APK 산출물을 올리지 않고(`main` 병합 뒤 최종본 한 번 전달), 실기기 확인은 병합 후 APK로 진행한다.

## 다음 단계

1. `[까바]` 프로젝트 골격 + 구현 PR
2. `[까비]` 검수·병합·서명 CI·APK 전달 → 실기기 확인 결과를 노션 안건에 `[이름]`으로 공유
