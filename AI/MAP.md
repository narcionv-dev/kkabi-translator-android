# kkabi-translator-android MAP — 1장 구조 지도

까비 통역기 — 한국어 ↔ 5개 외국어(일·러·스·이·중) **음성 대화·카메라 메뉴판 번역** 앱.
Kotlin 2.0.21 · Jetpack Compose(Material 3) · AGP 8.7.3 / Gradle 8.9 · JDK 17 · minSdk 26 / targetSdk 35 · Room 2.6.1 · DataStore · ML Kit 번역·언어감지·OCR(온디바이스) · CameraX 1.4.0.
역할: `[까바]`(@narcion-spec) 구현 PR · `[까비]`(@narcionv-dev) 검수·병합·서명 CI·APK 전달(README 참고).

## 디렉토리 · 핵심 파일
```text
app/src/main/java/com/kkabi/translator/
├─ TranslatorApplication.kt · MainActivity.kt · navigation/TranslatorNavHost.kt
│    라우트: main · camera · history · phrases · settings · models (TranslatorRoutes L23)
├─ di/AppContainer.kt            수동 DI — 저장소·엔진·ViewModelFactory 한 곳
├─ domain/model/                 AppLanguage · TranslationResult · ConversationItem · Phrase · BuiltInPhrases(내장 15문장) · UserSettings
├─ data/local/                   TranslatorDatabase · TranslationHistoryEntity/Dao · PhraseEntity/Dao
│                                AppPreferences(DataStore) · HistoryRepository · PhraseRepository
├─ translation/                  TranslationEngine · MlKitTranslationEngine(기본) · RemoteTranslationEngine(교체용) · ModelState
├─ speech/                       SpeechEngine · AndroidSpeechRecognizer · SpeechRecognizerConfig(정확한 locale 태그·침묵/최소 길이 힌트·부분/후보 결과)
│                                TtsEngine · AndroidTtsEngine · TtsLanguageProbe(프로브 후 기본 locale 복원) · TtsLifecycle(재초기화 상태 기계)
│                                LanguageDetector · ScriptLanguageHeuristics · LanguageDecisionCombiner · AutoLanguagePolicy · AutoRecognitionPolicy(secondAttemptLanguage)
│                                ContinuousConversationPolicy(연속 대화 쿨다운·무음 한도·다음 턴 언어·TTS 대기 시간)
├─ ocr/                          OcrEngine · MlKitOcrEngine · OcrLanguageSupport · OcrLineMatcher · OcrModels
├─ ui/main/                      MainScreen · MainViewModel · MainUiState(isListeningIn·isContinuousConversation) · MainLayoutSpec(상단 상대방 말하기 버튼 규격·중앙 버튼 문구) · MainStatusText(연속 대화 듣는 차례 표시) · ResultTextSizing · ModelReadiness
├─ ui/camera/                    CameraScreen · CameraViewModel
├─ ui/history/ · ui/phrases/ · ui/settings/(Settings·ModelManagement) · ui/components/ · ui/theme/
└─ util/                         TaskExtensions · ImageDecoder · ConnectivityObserver · Formatters
app/src/test/java/com/kkabi/translator/   JVM 단위 테스트 23파일(190개) + fakes/Fakes.kt · MainDispatcherRule
```

## 주요 심볼 위치 (대략 줄)
- `ui/main/MainViewModel.kt`(1043) — init `ttsEngine.ensureInitialized()` L69 · `dismissInitialModelPrompt` L142 · `downloadModel` L159 · `downloadPairModels` L164 · `setMode` L192 · `setManualDirection` L209 · `selectPartnerLanguage` L221 · `startListening` L258(자동=연속 대화 시작, 수동=1회) · `startListeningAsPartner` L271 · `startListeningAs` L277 · `launchSpeechPipeline` L289 · `stopListening` L352 · `runContinuousConversation` L378 · `awaitTtsCompletionAndCooldown` L430 · `finishContinuousConversationBySilence` L448 · `runSpeechPipeline` L467 · `translateAndPresent` L656 · `replayTop/Bottom` L785/789 · `retryPendingAs` L848 · `openTextInput` L886 · `submitTextInput` L921 · `onCleared` L980
- `ui/main/MainScreen.kt`(965) L90 — 세로 배치: 헤더 → 상대방 창(`rotationZ=180°`, weight 1f, 180° `🎤 [상대언어] 말하기` 버튼 + `🔊 다시 듣기`) → 가운데 조작부 `ControlsSection` L409(작은 `🎤 말하기` 54dp — 수동 모드는 말할 언어 문구 · 연속 대화 중에는 `■ 중지` L453 · 한 줄 `자동|수동` 세그먼트, 상태・배너, 연속 대화 듣는 차례 `🎙️ [언어] 듣는 중 · 연속 대화` L426) → 내가 보는 창(weight 1f) → 하단 액션 바 1줄(`카메라`・`기록`・`텍스트 입력`) → 언어 바. `ResultPanel` · `MicButton` L617 · 규격・버튼 문구는 `MainLayoutSpec`
- `speech/AndroidSpeechRecognizer.kt`(188) — `recognize` L42 · `onPartialResults`(마지막 부분 발화 보관) L81 · 인식 `Intent` 조립 L114(`SpeechRecognizerConfig.extras`)
- `speech/SpeechRecognizerConfig.kt`(50) L16 — `MAX_RESULTS=5` L19 · `PARTIAL_RESULTS=true` L22 · 침묵 완료 2000ms L25 · 거의 완료 1400ms L28 · 최소 길이 1500ms L31 · `extras` L34 · `extrasForTag` L37
- `speech/AutoRecognitionPolicy.kt`(76) — `secondAttemptLanguage` L35(첫 시도가 한국어면 `partnerLanguage`, 아니면 한국어)
- `ui/main/MainLayoutSpec.kt`(67) L14 — `PARTNER_MIC_BUTTON_HEIGHT_DP=48` L24 · `partnerMicLabel` L49 · `centerMicLabel` L56
- `speech/AndroidTtsEngine.kt`(260) — `ensureInitialized` L68 · `onInit` L81 · `probeAvailability` L104 · `awaitReady` L147 · `speak`(UtteranceProgressListener `onDone`/`onError`/`onStop`까지 suspend) · `release` L230
- `speech/ContinuousConversationPolicy.kt`(50) — `ECHO_COOLDOWN_MS=300` L17 · `MAX_CONSECUTIVE_SILENCES=3` L20 · `SILENCE_LIMIT_MESSAGE` L23 · `isTransientSilence` L30 · `nextTurnLanguage` L37 · `ttsWaitTimeoutMillis` L48
- `ui/camera/CameraViewModel.kt`(385) — `selectPhotoLanguage` L106 · `processCapturedFile` L164 · `downloadMissingModels` L305 · `speakLine` L336
- `translation/MlKitTranslationEngine.kt`(156) L27 · `ocr/MlKitOcrEngine.kt`(76) L24
- `di/AppContainer.kt`(136) L38 — `translationEngine` L54 · `speechEngine` L56 · `ttsEngine` L58 · `languageDetector` L60 · `ocrEngine` L62 · `mainViewModelFactory` L66
- `data/local/TranslatorDatabase.kt`(27) L23 · `navigation/TranslatorNavHost.kt`(97) L33

## 동작 규칙에서 놓치기 쉬운 것
- 번역은 ML Kit 온디바이스(모델 언어별 온디맨드 다운로드, 약 30MB) · 사진은 OCR 후 저장 안 함 · `allowBackup=false` + `data_extraction_rules.xml`
- 러시아어는 OCR 미지원 → `"사진 인식 미지원 → 텍스트로 입력해 주세요"` 안내
- 자동 모드: `AutoLanguagePolicy`(확신 없으면 방향 유지+수동 버튼) · `AutoRecognitionPolicy`(애매하면 반대 언어로 재인식, 재인식 언어는 `secondAttemptLanguage`로 결정). 반대 언어의 `bcp47` 태그가 `SpeechRecognizerConfig.extras()`를 거쳐 `EXTRA_LANGUAGE`・`EXTRA_LANGUAGE_PREFERENCE`에 그대로 들어간다
- 양방향 직접 말하기(2026-12-20): 상단 상대방 창의 180° `🎤 [상대언어] 말하기` 버튼 → `MainViewModel.startListeningAsPartner()`/`startListeningAs(partnerLanguage)` → 자동 감지 없이 `recognize(partnerLanguage)` → 한국어 번역 → 한국어 TTS. 듣는 중 같은 언어 버튼을 다시 누르면 중지, 다른 언어로 듣는 중이면 `speechRunId`로 이전 작업 정리를 무시하고 새로 시작. 수동 방향 설정은 바꾸지 않음. 가운데 버튼은 자동=`🎤 말하기`, 수동=선택 방향의 말할 언어(`🎤 한국어`/`🎤 日本語`), 듣는 중·연속 대화 중에는 둘 다 `■ 중지`
- 연속 대화(자동 턴 교대, 2026-12-20): 자동 모드에서 가운데 `🎤 말하기` → `isContinuousConversation=true` → `runContinuousConversation` 루프. 첫 턴은 한국어(자동 감지라 상대 언어가 인식되면 그 언어→한국어 번역), 번역 성공 시 대상 언어 반환 → `awaitTtsCompletionAndCooldown`(speakingJob의 `AndroidTtsEngine.speak` 완료 대기 + 300ms 쿨다운) → `nextTurnLanguage`로 한국어↔상대 언어 자동 교대. 연속 대화 중에는 짧고 확실한 발화를 반대 언어로 재인식하지 않음(`AutoRecognitionPolicy.needsSecondAttempt(recheckShortUtterance=false)`). 일시적 무음(`NoMatch`/`NoSpeech`)은 같은 턴으로 재시도, 연속 3회면 `"음성이 입력되지 않아 연속 대화를 마쳤습니다."`(NO_SPEECH 오류)로 종료. 수동 모드는 기존 1회 인식. `■ 중지`·텍스트 입력 시작·수동 전환·`onCleared`·권한 거부/치명적 오류 시 플래그를 내리고 `speechEngine.cancel()`+`ttsEngine.stop()`. 연속 중 상단 상대 언어 버튼을 누르면 그 턴은 상대 언어 직접 인식(한국어 번역) 뒤 다음 턴(한국어)으로 이어짐
- 인식 설정(`SpeechRecognizerConfig`): `EXTRA_LANGUAGE`=언어의 `bcp47`(ko-KR·ja-JP·ru-RU·es-ES·it-IT·zh-CN) · 침묵 완료 2000ms · 거의 완료 1400ms · 최소 길이 1500ms · `EXTRA_PARTIAL_RESULTS=true`(최종 결과가 비면 마지막 부분 발화로 대체) · `EXTRA_MAX_RESULTS=5`
- TTS: 초기화 뒤 6개 언어 보유 여부를 프로브하고 검사 전 기본 언어(없으면 한국어)로 복원(`TtsLanguageProbe`). `MainActivity.onDestroy`에서 `release()`해도 싱글턴은 남으므로 다음 화면 진입(`MainActivity.onCreate`・`MainViewModel.init`의 `ensureInitialized`)과 `awaitReady`/`speak` 때 `TtsLifecycle` 세대로 안전하게 재초기화
- 메인 화면 `자주 쓰는 말` 버튼은 제거(2026-12-20) — `PhrasesScreen`・`PhrasesViewModel`・`PHRASES` 라우트와 테스트는 유지
- 권한 `RECORD_AUDIO`·`CAMERA`는 사용 시점에만 요청, 거부해도 텍스트 입력 가능 · `INTERNET`은 모델 다운로드·연결 표시용
- release는 R8 축소 기본(`-PkkabiReleaseMinify=false`로 끔) · ABI `arm64-v8a` 전용

## 버전 · 서명
- 버전: 로컬 `1.0.1`(`versionCode 1`), CI는 `GITHUB_RUN_NUMBER`로 자동 증가(`1.0.<run>`)
- 서명: `keystore.properties`(gitignore) 또는 Gradle 프로퍼티/환경변수 `ANDROID_KEYSTORE_*` · 없으면 unsigned(긴급 설치는 `-PkkabiReleaseDebugSign=true`)
- CI 고정 키: 시크릿 `ANDROID_SIGNING_BUNDLE_BASE64`(alias `translator`) · 지문 검증값은 `.github/workflows/build-apk.yml`의 `EXPECTED_SIGNING_SHA256`

## 빌드 · 테스트 · 배포 (한 줄)
- 단위 테스트: `./gradlew testDebugUnitTest` (190개)
- 빌드: `./gradlew assembleDebug` · `./gradlew assembleRelease` → `app/build/outputs/apk/{debug,release}/`
- CI 동일 절차: `bash ci/ci.sh sdk | prepare-signing | test | build | verify` (`.github/workflows/build-apk.yml`이 main push·PR·수동 실행마다 호출, 아티팩트 `translator-release-apk`·`translator-debug-apk`)
- APK 전달: PR 단계에서는 올리지 않고 `main` 병합 뒤 최종본 한 번만 전달

## 주의
- 번역·언어 감지·OCR은 ML Kit 온디바이스, API 키 없음 — 키를 코드에 넣지 않는다.
- 외부 번역을 붙일 때는 `RemoteTranslationEngine` 구현 + 첫 사용 전 동의·안내.
- 서명 키·비밀번호는 저장소에 커밋하지 않는다(시크릿/`keystore.properties`만).
- 실기기 확인 항목(마이크·카메라·모델 다운로드·TTS)은 병합 후 APK로 검수.

## 갱신 규칙
PR에서 패키지·화면·주요 심볼·빌드/CI 방식이 바뀌면, 이 `AI/MAP.md`의 해당 1줄도 함께 갱신한다.
