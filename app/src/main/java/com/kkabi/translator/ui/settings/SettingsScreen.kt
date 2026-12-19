package com.kkabi.translator.ui.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.BuildConfig
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.ui.components.NoticeBar
import com.kkabi.translator.ui.components.RadioChoiceRow
import com.kkabi.translator.ui.components.ScreenHeader

/** 설정 화면: 자동/수동, TTS 속도, 글자 크기, 모델 관리, 음성 인식·TTS 안내, 기록 관리, 개인정보, 버전, 라이선스. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenModelManagement: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val modelStates by viewModel.modelStates.collectAsStateWithLifecycle()
    val ttsAvailability by viewModel.ttsAvailability.collectAsStateWithLifecycle()
    val ttsReady by viewModel.ttsReady.collectAsStateWithLifecycle()
    val historyCount by viewModel.historyCount.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var confirmClearHistory by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(title = "⚙️ 설정", onBack = onBack)
        message?.let { msg -> NoticeBar(text = msg, onDismiss = viewModel::dismissMessage) }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item {
                SettingsSection(title = "번역 모드") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RadioChoiceRow(
                            title = "🔄 자동",
                            subtitle = "말한 언어를 감지해 번역 방향을 정합니다",
                            selected = settings.mode == InputMode.AUTO,
                            onClick = { viewModel.setMode(InputMode.AUTO) },
                        )
                        RadioChoiceRow(
                            title = "👉 수동",
                            subtitle = "직접 고른 방향으로만 번역합니다",
                            selected = settings.mode == InputMode.MANUAL,
                            onClick = { viewModel.setMode(InputMode.MANUAL) },
                        )
                    }
                }
            }

            item {
                SettingsSection(title = "TTS 읽기 속도") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TtsSpeed.entries.forEach { speed ->
                            RadioChoiceRow(
                                title = speed.label,
                                subtitle = when (speed) {
                                    TtsSpeed.SLOW -> "천천히 또박또박 읽습니다"
                                    TtsSpeed.NORMAL -> "기본 속도로 읽습니다"
                                    TtsSpeed.FAST -> "빠르게 읽습니다"
                                },
                                selected = settings.ttsSpeed == speed,
                                onClick = { viewModel.setTtsSpeed(speed) },
                            )
                        }
                        OutlinedButton(
                            onClick = viewModel::previewTts,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("🔊 이 속도로 미리 듣기", fontSize = 17.sp) }
                    }
                }
            }

            item {
                SettingsSection(title = "글자 크기") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FontScaleOption.entries.forEach { option ->
                            RadioChoiceRow(
                                title = option.label,
                                subtitle = if (option == FontScaleOption.EXTRA_LARGE) "번역 결과를 25% 더 크게 보여 줍니다" else "기본 크기로 보여 줍니다",
                                selected = settings.fontScale == option,
                                onClick = { viewModel.setFontScale(option) },
                            )
                        }
                    }
                }
            }

            item {
                val installedCount = AppLanguage.entries.count { modelStates[it] == ModelState.Installed }
                SettingsSection(title = "오프라인 언어 모델", onClick = onOpenModelManagement) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "설치됨 ${installedCount} / ${AppLanguage.entries.size}개 언어",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "언어별 모델을 내려받거나 삭제합니다 (모델 관리로 이동)",
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("›", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                SettingsSection(title = "음성 인식 · TTS 음성 데이터") {
                    Column {
                        Text(
                            text = "음성 인식은 Android SpeechRecognizer를 사용합니다. 기기·음성 서비스 설정에 따라 인식 과정에서 원격 서버가 사용될 수 있으며, 기기에 따라 오프라인 언어 팩이 필요할 수 있습니다.",
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("언어별 TTS 음성 데이터", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        AppLanguage.entries.forEach { language ->
                            val supported = ttsAvailability[language]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${language.flag} ${language.koreanName}", fontSize = 16.sp, modifier = Modifier.weight(1f))
                                val (label, color) = when {
                                    !ttsReady -> "확인 중..." to MaterialTheme.colorScheme.onSurfaceVariant
                                    supported == true -> "✓ 사용 가능" to MaterialTheme.colorScheme.primary
                                    else -> "음성 데이터 없음 · 설정 > TTS 음성 데이터 설치" to MaterialTheme.colorScheme.error
                                }
                                Text(label, fontSize = 14.sp, color = color, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { openSystemSettings(context, Settings.ACTION_VOICE_INPUT_SETTINGS) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("음성 인식 설정", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                            OutlinedButton(
                                onClick = { openSystemSettings(context, TTS_SETTINGS_ACTION) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("TTS 음성 데이터 설치", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "대화 기록 관리") {
                    Column {
                        Text(
                            text = "저장된 대화 ${historyCount}개 · 기록은 기기 안에만 저장되며 외부로 보내지 않습니다.",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { confirmClearHistory = true },
                            enabled = historyCount > 0,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
                        ) { Text("🗑 대화 기록 전체 삭제", fontSize = 17.sp, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            item {
                SettingsSection(title = "개인정보 보호 안내", onClick = { showPrivacy = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "어떤 데이터가 어디에서 처리·저장되는지 확인합니다",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text("›", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                SettingsSection(title = "앱 정보") {
                    Column {
                        Text("앱 버전 ${BuildConfig.VERSION_NAME}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "빌드 번호 ${BuildConfig.VERSION_CODE}",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                SettingsSection(title = "오픈소스 라이선스", onClick = { showLicenses = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ML Kit · AndroidX · Kotlin · CameraX 라이선스",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text("›", fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("대화 기록 전체 삭제", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "저장된 대화 ${historyCount}개를 모두 삭제합니다. 삭제한 기록은 되돌릴 수 없습니다.",
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearHistory = false
                        viewModel.clearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("전체 삭제", fontSize = 17.sp) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("취소", fontSize = 17.sp)
                }
            },
        )
    }

    if (showPrivacy) {
        InfoDialog(
            title = "개인정보 보호 안내",
            body = PRIVACY_NOTICE,
            onDismiss = { showPrivacy = false },
        )
    }

    if (showLicenses) {
        InfoDialog(
            title = "오픈소스 라이선스",
            body = OPEN_SOURCE_LICENSES,
            onDismiss = { showLicenses = false },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(body, fontSize = 16.sp, lineHeight = 24.sp)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("확인", fontSize = 17.sp)
            }
        },
    )
}

private const val TTS_SETTINGS_ACTION = "com.android.settings.TTS_SETTINGS"

private fun openSystemSettings(context: Context, action: String) {
    val attempts = listOf(action, Settings.ACTION_VOICE_INPUT_SETTINGS, Settings.ACTION_SETTINGS)
    for (candidate in attempts) {
        try {
            val intent = Intent(candidate).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
            // 다음 후보(기기 설정)로 넘어간다.
        }
    }
}

private val PRIVACY_NOTICE = """
• 번역: 기본 번역은 ML Kit 온디바이스 번역을 사용하며, 입력한 텍스트를 외부 서버로 보내지 않습니다. 오프라인 모델을 한 번 내려받으면 인터넷 없이 번역합니다.

• 음성 인식: Android SpeechRecognizer를 사용합니다. 기기와 음성 서비스 설정에 따라 인식 과정에서 원격 서버가 사용될 수 있습니다. 앱은 음성을 녹음 파일로 저장하지 않습니다.

• 사진: 촬영한 사진은 글자 인식(ML Kit OCR)에만 사용하고 기기에 저장하지 않으며, 인식 직후 메모리에서 해제합니다.

• 대화 기록·설정·자주 쓰는 말: 기기 안에만 저장하며 클라우드 백업·기기 간 전송·외부 업로드를 하지 않습니다(allowBackup=false).

• 권한: 마이크(RECORD_AUDIO)와 카메라(CAMERA)는 해당 기능을 처음 사용할 때만 요청합니다. 권한을 거부해도 텍스트 입력으로 번역할 수 있습니다.

• 외부 번역 API: 기본 앱에는 연결되어 있지 않습니다. 나중에 외부 API를 연결하더라도 사용자 동의 없이 자동으로 전송하지 않으며, 어떤 데이터가 전송되는지 화면에 먼저 안내합니다.
""".trimIndent()

private val OPEN_SOURCE_LICENSES = """
이 앱은 아래 오픈소스 소프트웨어와 Google ML Kit를 사용합니다.

• AndroidX · Jetpack Compose · Material 3 · Room · DataStore · Navigation · CameraX
  Apache License 2.0

• Kotlin · kotlinx.coroutines
  Apache License 2.0

• Google ML Kit (Translate, Language Identification, Text Recognition v2)
  Google APIs Terms of Service / ML Kit 약관에 따라 기기 안에서 동작합니다.

Apache License 2.0 안내문
Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with the License. You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
""".trimIndent()
