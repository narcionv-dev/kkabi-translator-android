package com.kkabi.translator.ui.main

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection

/**
 * 메인 통역 화면 — 세로 배치(위 → 아래).
 *
 * 1. 헤더(제목 · 오프라인/모델 상태 · 설정) — 최소 높이
 * 2. **상대방이 보는 창** — 상대 언어, 텍스트·`🎤 [상대언어] 말하기` 버튼은 180° 회전(다시 듣기 버튼은 그대로)
 *    상대방이 자기 쪽에서 말하기 버튼을 누르면 그 언어를 `EXTRA_LANGUAGE`로 직접 지정해 바로 인식한다.
 * 3. **가운데 조작부** — 작은 `🎤 말하기` 버튼 + 한 줄 `자동 | 수동` 세그먼트, 상태 표시·안내 배너
 *    (수동 모드에서는 가운데 버튼 문구가 선택한 방향의 말할 언어를 보여 준다)
 *    자동 모드에서 가운데 버튼을 누르면 **연속 대화(자동 턴 교대)**가 시작되고, 진행 중에는 `■ 중지`로 표시한다
 * 4. **내가 보는 창 (한국어)**
 * 5. 하단 액션 바 1줄 — `📷 카메라` | `🕘 기록` | `⌨ 텍스트 입력`
 * 6. 맨 아래 고정 언어 선택 바
 *
 * 두 번역 창이 남는 세로 공간을 나눠 갖도록(weight 1f) 조작부를 컴팩트하게 유지한다.
 * 작은 화면에서는 같은 순서를 세로 스크롤로 보여 준다.
 */
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenCamera: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 권한 요청 후 이어서 실행할 말하기 동작(중앙 버튼 또는 상단 상대방 언어 버튼).
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) {
            viewModel.onMicPermissionGranted()
            if (action != null) action() else viewModel.startListening()
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    fun requestMicThen(action: (() -> Unit)?) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onMicPermissionGranted()
            if (action != null) action() else viewModel.startListening()
        } else {
            // 기능 사용 시점(말하기 버튼을 처음 누를 때)에만 마이크 권한을 요청한다.
            pendingMicAction = action ?: { viewModel.startListening() }
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val requestMicAndStart: () -> Unit = { requestMicThen(null) }
    val requestPartnerMicAndStart: () -> Unit = { requestMicThen { viewModel.startListeningAsPartner() } }
    val onPartnerMic: () -> Unit = {
        if (state.isListeningIn(state.partnerLanguage)) viewModel.stopListening() else requestPartnerMicAndStart()
    }

    if (state.showTextInputDialog) {
        TextInputDialog(
            state = state,
            onDismiss = viewModel::closeTextInput,
            onTextChange = viewModel::updateTextInput,
            onDirectionChange = viewModel::setTextInputDirection,
            onSubmit = viewModel::submitTextInput,
            onDownloadModels = viewModel::downloadPairModels,
        )
    }

    if (state.showInitialModelPrompt) {
        InitialModelPromptDialog(
            onDownload = { viewModel.dismissInitialModelPrompt(downloadJapanese = true) },
            onLater = { viewModel.dismissInitialModelPrompt(downloadJapanese = false) },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < MainLayoutSpec.COMPACT_HEIGHT_THRESHOLD_DP.dp
            Column(Modifier.fillMaxSize()) {
                HeaderRow(state = state, onOpenSettings = onOpenSettings)

                val partnerPanelModifier = if (compact) {
                    Modifier.fillMaxWidth().height(MainLayoutSpec.COMPACT_PANEL_HEIGHT_DP.dp)
                } else {
                    Modifier.fillMaxWidth().weight(1f)
                }
                val myPanelModifier = if (compact) {
                    Modifier.fillMaxWidth().height(MainLayoutSpec.COMPACT_PANEL_HEIGHT_DP.dp)
                } else {
                    Modifier.fillMaxWidth().weight(1f)
                }

                if (compact) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        PartnerResultPanel(
                            state = state,
                            viewModel = viewModel,
                            onPartnerMic = onPartnerMic,
                            modifier = partnerPanelModifier,
                        )
                        ControlsSection(
                            state = state,
                            viewModel = viewModel,
                            requestMicAndStart = requestMicAndStart,
                        )
                        MyResultPanel(state = state, viewModel = viewModel, modifier = myPanelModifier)
                    }
                } else {
                    PartnerResultPanel(
                        state = state,
                        viewModel = viewModel,
                        onPartnerMic = onPartnerMic,
                        modifier = partnerPanelModifier,
                    )
                    ControlsSection(
                        state = state,
                        viewModel = viewModel,
                        requestMicAndStart = requestMicAndStart,
                    )
                    MyResultPanel(state = state, viewModel = viewModel, modifier = myPanelModifier)
                }

                BottomActionBar(
                    onOpenCamera = onOpenCamera,
                    onOpenHistory = onOpenHistory,
                    onOpenTextInput = viewModel::openTextInput,
                )
                LanguageBar(
                    partnerLanguage = state.partnerLanguage,
                    enabled = !state.isListening,
                    onSelect = viewModel::selectPartnerLanguage,
                )
            }
        }
    }
}

// --------------------------------------------------------------------------- 헤더

@Composable
private fun HeaderRow(state: MainUiState, onOpenSettings: () -> Unit) {
    val banner = ModelReadiness.describe(state.partnerLanguage, state.modelStates, state.isOnline)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 2.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "까비 통역기",
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "${banner.titleWithIcon} · ${banner.subtitle}",
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = if (banner.kind == ModelReadinessKind.READY_OFFLINE) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "설정",
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

// --------------------------------------------------------------------------- 번역 창 (위 상대방 · 아래 내가 보는 창)

@Composable
private fun PartnerResultPanel(
    state: MainUiState,
    viewModel: MainViewModel,
    onPartnerMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val partner = state.partnerLanguage
    ResultPanel(
        text = state.topText,
        language = state.topLanguage,
        placeholder = "상대방 언어 번역이 여기에 표시됩니다",
        rotated = true,
        fontScale = state.fontScale,
        onReplay = viewModel::replayTop,
        partnerMicLabel = MainLayoutSpec.partnerMicLabel(partner, listening = state.isListeningIn(partner)),
        onPartnerMic = onPartnerMic,
        modifier = modifier,
    )
}

@Composable
private fun MyResultPanel(
    state: MainUiState,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
) {
    ResultPanel(
        text = state.bottomText,
        language = AppLanguage.KOREAN,
        placeholder = "한국어 번역이 여기에 표시됩니다",
        rotated = false,
        fontScale = state.fontScale,
        onReplay = viewModel::replayBottom,
        modifier = modifier,
    )
}

@Composable
private fun ResultPanel(
    text: String,
    language: AppLanguage,
    placeholder: String,
    rotated: Boolean,
    fontScale: FontScaleOption,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier,
    partnerMicLabel: String? = null,
    onPartnerMic: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    // 상단(상대 언어)은 텍스트 영역만 정확히 180도 회전한다(버튼은 그대로).
                    .then(
                        if (rotated) {
                            Modifier.graphicsLayer { rotationZ = ResultTextSizing.TOP_PANEL_ROTATION_DEGREES }
                        } else {
                            Modifier
                        },
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(
                        top = if (partnerMicLabel != null) MainLayoutSpec.PANEL_BUTTON_RESERVED_DP.dp else 0.dp,
                        bottom = if (text.isNotBlank() || partnerMicLabel != null) {
                            MainLayoutSpec.PANEL_BUTTON_RESERVED_DP.dp
                        } else {
                            0.dp
                        },
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = language.displayName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                if (text.isBlank()) {
                    Text(
                        text = placeholder,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    val fontSize = ResultTextSizing.fontSizeFor(text, fontScale)
                    Text(
                        text = text,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.25f,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (partnerMicLabel != null && onPartnerMic != null) {
                // 상대방이 자기 쪽(화면 위쪽)에서 누를 수 있도록 버튼도 180° 회전해 왼쪽 위에 둔다.
                // 회전 후 상대방 눈에는 오른쪽 아래(자기 몸 가까이)에 오른쪽으로 읽히게 보인다.
                OutlinedButton(
                    onClick = onPartnerMic,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .graphicsLayer { rotationZ = ResultTextSizing.TOP_PANEL_ROTATION_DEGREES }
                        .heightIn(min = MainLayoutSpec.PARTNER_MIC_BUTTON_MIN_TOUCH_DP.dp)
                        .height(MainLayoutSpec.PARTNER_MIC_BUTTON_HEIGHT_DP.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = partnerMicLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
            if (text.isNotBlank()) {
                OutlinedButton(
                    onClick = onReplay,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("🔊 다시 듣기", fontSize = 15.sp)
                }
            }
        }
    }
}

// --------------------------------------------------------------------------- 가운데 조작부 (슬림)

@Composable
private fun ControlsSection(
    state: MainUiState,
    viewModel: MainViewModel,
    requestMicAndStart: () -> Unit,
) {
    val partner = state.partnerLanguage
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 상태 표시: 아이콘 + 문구 (색만으로 구분하지 않음). 자동 모드 감지 문구는 같은 띠에 합친다.
        // 연속 대화 중 듣는 차례에는 `🎙️ 한국어 듣는 중 · 연속 대화`를 깔끔하게 보여 준다.
        val detectionLabel = if (state.isContinuousConversation && state.translationState is TranslationUiState.Listening) {
            null
        } else {
            MainStatusText.detectionLabel(state.detection, partner, state.mode, state.translationState)
        }
        val status = MainStatusText.describe(state.translationState, partner, continuous = state.isContinuousConversation)
        val statusLine = buildString {
            if (detectionLabel != null) append("🔄 ").append(detectionLabel).append(" · ")
            append(status.icon).append(" ").append(status.text)
        }
        Surface(
            color = if (status.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = statusLine,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (status.isError) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                textAlign = TextAlign.Center,
            )
        }

        // 작아진 말하기 버튼 + 한 줄 자동 | 수동 세그먼트 토글
        // 연속 대화 중에는 번역·재생 중이어도 가운데 버튼이 `■ 중지`로 남아 즉시 멈출 수 있다.
        val micActive = state.isListening || state.isContinuousConversation
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MicButton(
                isListening = micActive,
                label = MainLayoutSpec.centerMicLabel(
                    mode = state.mode,
                    direction = state.manualDirection,
                    partner = partner,
                    listening = micActive,
                ),
                onClick = { if (micActive) viewModel.stopListening() else requestMicAndStart() },
                modifier = Modifier.weight(1.25f),
            )
            ModeSegmentedToggle(
                mode = state.mode,
                onSelect = viewModel::setMode,
                modifier = Modifier.weight(1f),
            )
        }

        // 수동 모드: 번역 방향 선택
        if (state.mode == InputMode.MANUAL) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DirectionButton(
                    label = "한국어 → ${partner.nativeName}",
                    selected = state.manualDirection == TranslationDirection.KOREAN_TO_PARTNER,
                    onClick = { viewModel.setManualDirection(TranslationDirection.KOREAN_TO_PARTNER) },
                    modifier = Modifier.weight(1f),
                )
                DirectionButton(
                    label = "${partner.nativeName} → 한국어",
                    selected = state.manualDirection == TranslationDirection.PARTNER_TO_KOREAN,
                    onClick = { viewModel.setManualDirection(TranslationDirection.PARTNER_TO_KOREAN) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 자동 감지 실패 → 사용자가 직접 방향을 골라 다시 번역
        val translationState = state.translationState
        if (translationState is TranslationUiState.Error &&
            translationState.kind == TranslationErrorKind.LANGUAGE_DETECT_FAILED &&
            translationState.pendingText != null
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.retryPendingAs(AppLanguage.KOREAN) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Text("한국어로 말했어요", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                OutlinedButton(
                    onClick = { viewModel.retryPendingAs(partner) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Text("${partner.koreanName}로 말했어요", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
        }

        // 마이크 권한 거부 → 텍스트 입력·권한 다시 요청 (컴팩트 카드)
        if (state.micPermissionDenied) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(8.dp)) {
                    Text("🎤 마이크를 사용할 수 없습니다.", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "텍스트로 입력하거나 권한을 다시 요청해 주세요.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = viewModel::openTextInput,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        ) { Text("⌨ 텍스트로 입력", fontSize = 14.sp) }
                        OutlinedButton(
                            onClick = requestMicAndStart,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        ) { Text("권한 다시 요청", fontSize = 14.sp) }
                    }
                }
            }
        }

        // 번역 모델 없음 → 다운로드 안내 (컴팩트 카드)
        if (state.isDownloadingPairModel) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(8.dp)) {
                    Text("⏳ 번역 모델 다운로드 중...", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                    Text("Wi-Fi 연결을 권장합니다.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (state.missingModelsForPair.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(8.dp)) {
                    Text(
                        text = "⚠ 이 언어의 오프라인 번역 모델이 필요합니다. (${state.missingModelsForPair.joinToString(", ") { it.koreanName }})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(
                        onClick = viewModel::downloadPairModels,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) { Text("⬇️ 번역 모델 다운로드", fontSize = 14.sp) }
                }
            }
        }

        state.modelDownloadError?.let { error ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = viewModel::dismissModelDownloadError),
            ) {
                Text(
                    text = "⚠️ $error (눌러서 닫기)",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }

        // TTS 미지원 안내
        if (state.partnerTtsSupported == false) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Text(
                    text = "🔇 이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요.",
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MicButton(
    isListening: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = MainLayoutSpec.MIC_BUTTON_MIN_TOUCH_DP.dp)
            .height(MainLayoutSpec.MIC_BUTTON_HEIGHT_DP.dp),
        shape = RoundedCornerShape(27.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            contentColor = if (isListening) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeSegmentedToggle(
    mode: InputMode,
    onSelect: (InputMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = MainLayoutSpec.MODE_TOGGLE_HEIGHT_DP.dp).clip(shape),
    ) {
        Row(
            modifier = Modifier.selectableGroup().height(MainLayoutSpec.MODE_TOGGLE_HEIGHT_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeSegment(
                label = MainLayoutSpec.MODE_LABELS[0],
                selected = mode == InputMode.AUTO,
                onClick = { onSelect(InputMode.AUTO) },
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.width(1.dp).height(26.dp).background(MaterialTheme.colorScheme.outlineVariant))
            ModeSegment(
                label = MainLayoutSpec.MODE_LABELS[1],
                selected = mode == InputMode.MANUAL,
                onClick = { onSelect(InputMode.MANUAL) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ModeSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun DirectionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = modifier.clip(shape).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (selected) "✓ $label" else label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

// --------------------------------------------------------------------------- 하단 액션 바 · 언어 선택 바

@Composable
private fun BottomActionBar(
    onOpenCamera: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTextInput: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShortcutButton("📷", MainLayoutSpec.ACTION_BAR_LABELS[0], onOpenCamera, Modifier.weight(1f))
        ShortcutButton("🕘", MainLayoutSpec.ACTION_BAR_LABELS[1], onOpenHistory, Modifier.weight(1f))
        ShortcutButton("⌨", MainLayoutSpec.ACTION_BAR_LABELS[2], onOpenTextInput, Modifier.weight(1f))
    }
}

@Composable
private fun ShortcutButton(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MainLayoutSpec.ACTION_BAR_BUTTON_HEIGHT_DP.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text(icon, fontSize = 16.sp, maxLines = 1)
        Spacer(Modifier.width(3.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun LanguageBar(
    partnerLanguage: AppLanguage,
    enabled: Boolean,
    onSelect: (AppLanguage) -> Unit,
) {
    Surface(
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "한국어 ↔",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppLanguage.PARTNER_LANGUAGES.forEach { language ->
                    val selected = language == partnerLanguage
                    FilterChip(
                        selected = selected,
                        onClick = { if (enabled) onSelect(language) },
                        label = {
                            Text(
                                text = "${language.flag} ${language.nativeName}",
                                fontSize = 16.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        leadingIcon = if (selected) {
                            { Text("✓", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        } else {
                            null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------------------- 텍스트 대체 입력 · 첫 실행 안내

@Composable
private fun TextInputDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onTextChange: (String) -> Unit,
    onDirectionChange: (TranslationDirection) -> Unit,
    onSubmit: () -> Unit,
    onDownloadModels: () -> Unit,
) {
    val partner = state.partnerLanguage
    val errorState = state.translationState as? TranslationUiState.Error
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⌨ 텍스트로 입력", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("번역 방향", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.padding(vertical = 6.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DirectionChip(
                        label = "한국어 → ${partner.koreanName}",
                        selected = state.manualDirection == TranslationDirection.KOREAN_TO_PARTNER,
                        onClick = { onDirectionChange(TranslationDirection.KOREAN_TO_PARTNER) },
                    )
                    DirectionChip(
                        label = "${partner.koreanName} → 한국어",
                        selected = state.manualDirection == TranslationDirection.PARTNER_TO_KOREAN,
                        onClick = { onDirectionChange(TranslationDirection.PARTNER_TO_KOREAN) },
                    )
                }
                OutlinedTextField(
                    value = state.textInputDraft,
                    onValueChange = onTextChange,
                    placeholder = { Text("번역할 내용을 입력하세요", fontSize = 18.sp) },
                    textStyle = TextStyle(fontSize = 20.sp),
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.textInputError?.let { error ->
                    Text(
                        text = "⚠️ $error",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    if (errorState != null && errorState.showDownloadAction) {
                        Button(
                            onClick = onDownloadModels,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        ) { Text("⬇️ 번역 모델 다운로드", fontSize = 16.sp) }
                    }
                }
                state.textInputResult?.let { result ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("원문 · ${result.sourceLanguage.koreanName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = result.sourceText,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text("↓", fontSize = 22.sp, modifier = Modifier.padding(vertical = 2.dp))
                            Text("번역문 · ${result.targetLanguage.koreanName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = result.translatedText,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onSubmit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("번역", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("닫기", fontSize = 18.sp)
            }
        },
    )
}

@Composable
private fun DirectionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 16.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
        leadingIcon = if (selected) {
            { Text("✓", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        } else {
            null
        },
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
private fun InitialModelPromptDialog(
    onDownload: () -> Unit,
    onLater: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("오프라인 번역 준비", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "까비 통역기는 인터넷 없이 기기 안에서 번역합니다.\n\n처음에는 일본어·한국어 모델을 먼저 내려받는 것을 추천합니다. 언어당 약 30MB이며 Wi-Fi 연결에서 받는 것을 권장합니다.\n\n나머지 언어는 필요할 때 설정 > 오프라인 언어 모델에서 받을 수 있습니다.",
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDownload, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("⬇️ 일본어·한국어 받기", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onLater, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("나중에", fontSize = 17.sp)
            }
        },
    )
}
