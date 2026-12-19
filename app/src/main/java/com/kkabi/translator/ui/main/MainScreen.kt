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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.translation.ModelState

/**
 * 메인 통역 화면.
 *
 * 위 = 상대 언어(상대가 마주 읽도록 텍스트 영역만 180° 회전), 아래 = 한국어.
 * 가운데 아래에 큰 마이크 버튼, 자동/수동 토글, 텍스트 대체 입력, 카메라·기록·자주 쓰는 말 진입,
 * 맨 아래 고정 언어 선택 바.
 */
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenCamera: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPhrases: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.onMicPermissionGranted()
            viewModel.startListening()
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    val requestMicAndStart: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onMicPermissionGranted()
            viewModel.startListening()
        } else {
            // 기능 사용 시점(말하기 버튼을 처음 누를 때)에만 마이크 권한을 요청한다.
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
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
            val compact = maxHeight < 620.dp
            Column(Modifier.fillMaxSize()) {
                HeaderRow(state = state, onOpenSettings = onOpenSettings)
                if (compact) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        ResultPanels(state = state, viewModel = viewModel, compact = true, modifier = Modifier.fillMaxWidth())
                        ControlsSection(
                            state = state,
                            viewModel = viewModel,
                            requestMicAndStart = requestMicAndStart,
                            onOpenCamera = onOpenCamera,
                            onOpenHistory = onOpenHistory,
                            onOpenPhrases = onOpenPhrases,
                            compact = true,
                        )
                    }
                } else {
                    ResultPanels(
                        state = state,
                        viewModel = viewModel,
                        compact = false,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                    ControlsSection(
                        state = state,
                        viewModel = viewModel,
                        requestMicAndStart = requestMicAndStart,
                        onOpenCamera = onOpenCamera,
                        onOpenHistory = onOpenHistory,
                        onOpenPhrases = onOpenPhrases,
                        compact = false,
                    )
                }
                LanguageBar(
                    partnerLanguage = state.partnerLanguage,
                    enabled = !state.isListening,
                    onSelect = viewModel::selectPartnerLanguage,
                )
            }
        }
    }
}

// --------------------------------------------------------------------------- 상단바

@Composable
private fun HeaderRow(state: MainUiState, onOpenSettings: () -> Unit) {
    val banner = ModelReadiness.describe(state.partnerLanguage, state.modelStates, state.isOnline)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "까비 통역기",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "${banner.titleWithIcon} · ${banner.subtitle}",
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = if (banner.kind == ModelReadinessKind.READY_OFFLINE) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(56.dp)) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "설정",
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

// --------------------------------------------------------------------------- 결과 영역

@Composable
private fun ResultPanels(
    state: MainUiState,
    viewModel: MainViewModel,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        ResultPanel(
            text = state.topText,
            language = state.topLanguage,
            placeholder = "상대방 언어 번역이 여기에 표시됩니다",
            rotated = true,
            fontScale = state.fontScale,
            onReplay = viewModel::replayTop,
            modifier = if (compact) Modifier.fillMaxWidth().height(150.dp) else Modifier.fillMaxWidth().weight(1f),
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        ResultPanel(
            text = state.bottomText,
            language = AppLanguage.KOREAN,
            placeholder = "한국어 번역이 여기에 표시됩니다",
            rotated = false,
            fontScale = state.fontScale,
            onReplay = viewModel::replayBottom,
            modifier = if (compact) Modifier.fillMaxWidth().height(150.dp) else Modifier.fillMaxWidth().weight(1f),
        )
    }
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
) {
    Surface(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .padding(bottom = if (text.isNotBlank()) 44.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = language.displayName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(6.dp))
                if (text.isBlank()) {
                    Text(
                        text = placeholder,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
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

// --------------------------------------------------------------------------- 조작 영역

@Composable
private fun ControlsSection(
    state: MainUiState,
    viewModel: MainViewModel,
    requestMicAndStart: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPhrases: () -> Unit,
    compact: Boolean,
) {
    val partner = state.partnerLanguage
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val detectionLabel = MainStatusText.detectionLabel(state.detection, partner, state.mode, state.translationState)
        if (detectionLabel != null) {
            Text(
                text = "🔄 $detectionLabel",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        // 상태 표시: 아이콘 + 문구 (색만으로 구분하지 않음)
        val status = MainStatusText.describe(state.translationState, partner)
        Surface(
            color = if (status.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "${status.icon} ${status.text}",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (status.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                textAlign = TextAlign.Center,
            )
        }

        // 자동 감지 실패 → 사용자가 직접 방향을 골라 다시 번역
        val translationState = state.translationState
        if (translationState is TranslationUiState.Error &&
            translationState.kind == TranslationErrorKind.LANGUAGE_DETECT_FAILED &&
            translationState.pendingText != null
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.retryPendingAs(AppLanguage.KOREAN) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) {
                    Text("한국어로 말했어요", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                OutlinedButton(
                    onClick = { viewModel.retryPendingAs(partner) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) {
                    Text("${partner.koreanName}로 말했어요", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
        }

        // 마이크 권한 거부 → 텍스트 입력·권한 다시 요청
        if (state.micPermissionDenied) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("🎤 마이크를 사용할 수 없습니다.", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "텍스트로 입력하거나 권한을 다시 요청해 주세요.",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = viewModel::openTextInput,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("⌨ 텍스트로 입력", fontSize = 16.sp) }
                        OutlinedButton(
                            onClick = requestMicAndStart,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("권한 다시 요청", fontSize = 16.sp) }
                    }
                }
            }
        }

        // 번역 모델 없음 → 다운로드 안내
        if (state.isDownloadingPairModel) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("⏳ 번역 모델 다운로드 중...", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                    Text("Wi-Fi 연결을 권장합니다.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (state.missingModelsForPair.isNotEmpty()) {
            Card(Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = "⚠ 이 언어의 오프라인 번역 모델이 필요합니다. (${state.missingModelsForPair.joinToString(", ") { it.koreanName }})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(
                        onClick = viewModel::downloadPairModels,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                    ) { Text("⬇️ 번역 모델 다운로드", fontSize = 17.sp) }
                }
            }
        }

        state.modelDownloadError?.let { error ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = viewModel::dismissModelDownloadError),
            ) {
                Text(
                    text = "⚠️ $error (눌러서 닫기)",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // TTS 미지원 안내
        if (state.partnerTtsSupported == false) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Text(
                    text = "🔇 이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요.",
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        // 자동 / 수동 토글
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModeOptionCard(
                icon = "🔄",
                title = "자동",
                subtitle = "말한 언어를 감지해 번역",
                selected = state.mode == InputMode.AUTO,
                showSubtitle = !compact,
                onClick = { viewModel.setMode(InputMode.AUTO) },
                modifier = Modifier.weight(1f),
            )
            ModeOptionCard(
                icon = "👉",
                title = "수동",
                subtitle = "직접 방향 선택",
                selected = state.mode == InputMode.MANUAL,
                showSubtitle = !compact,
                onClick = { viewModel.setMode(InputMode.MANUAL) },
                modifier = Modifier.weight(1f),
            )
        }

        // 수동 모드: 번역 방향 선택
        if (state.mode == InputMode.MANUAL) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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

        // 큰 마이크 버튼 + 텍스트 대체 입력
        if (compact) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MicButton(
                    isListening = state.isListening,
                    onClick = { if (state.isListening) viewModel.stopListening() else requestMicAndStart() },
                    height = 64.dp,
                    modifier = Modifier.weight(2f),
                )
                OutlinedButton(
                    onClick = viewModel::openTextInput,
                    modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Text("⌨ 텍스트", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            MicButton(
                isListening = state.isListening,
                onClick = { if (state.isListening) viewModel.stopListening() else requestMicAndStart() },
                height = 104.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            OutlinedButton(
                onClick = viewModel::openTextInput,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("⌨ 텍스트로 입력", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 카메라 · 기록 · 자주 쓰는 말
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShortcutButton("📷", "카메라", onOpenCamera, Modifier.weight(1f))
            ShortcutButton("🕘", "기록", onOpenHistory, Modifier.weight(1f))
            ShortcutButton("💬", "자주 쓰는 말", onOpenPhrases, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MicButton(
    isListening: Boolean,
    onClick: () -> Unit,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).height(height),
        shape = RoundedCornerShape(32.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            contentColor = if (isListening) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Text(
            text = if (isListening) "■ 중지" else "🎤 말하기",
            fontSize = if (height >= 90.dp) 28.sp else 22.sp,
            fontWeight = FontWeight.Bold,
        )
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
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 20.sp)
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ModeOptionCard(
    icon: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    showSubtitle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier.clip(shape).clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(Modifier.weight(1f)) {
                Text("$icon $title", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (showSubtitle) {
                    Text(subtitle, fontSize = 13.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (selected) {
                Text("✓", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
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
        modifier = modifier.clip(shape).clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp).heightIn(min = 28.dp),
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
    }
}

// --------------------------------------------------------------------------- 하단 고정 언어 선택 바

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
