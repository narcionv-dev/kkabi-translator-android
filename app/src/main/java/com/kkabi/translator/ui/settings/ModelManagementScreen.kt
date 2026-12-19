package com.kkabi.translator.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.ui.components.NoticeBar
import com.kkabi.translator.ui.components.ScreenHeader

/**
 * 오프라인 언어 모델 관리 화면.
 *
 * 언어별 [다운로드] / [삭제], 다운로드 중 진행 표시, Wi-Fi 권장 안내.
 * 처음에는 일본어(추천)부터 받도록 안내한다.
 */
@Composable
fun ModelManagementScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val modelStates by viewModel.modelStates.collectAsStateWithLifecycle()
    val busyModel by viewModel.busyModel.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<AppLanguage?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(title = "⬇️ 오프라인 언어 모델", onBack = onBack)
        message?.let { msg -> NoticeBar(text = msg, onDismiss = viewModel::dismissMessage) }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            text = "ML Kit 온디바이스 번역 모델입니다. 언어당 약 30MB이며 Wi-Fi 환경에서 다운로드하는 것을 권장합니다. 한 번 받아 두면 인터넷 없이 번역할 수 있습니다.",
                            fontSize = 16.sp,
                            lineHeight = 23.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "처음에는 일본어 모델부터 받아 보세요.",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        val needRecommended = AppLanguage.JAPANESE.let { modelStates[it] != ModelState.Installed } ||
                            modelStates[AppLanguage.KOREAN] != ModelState.Installed
                        if (needRecommended) {
                            Button(
                                onClick = viewModel::downloadRecommended,
                                enabled = busyModel == null,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 52.dp),
                            ) { Text("⬇️ 일본어·한국어 먼저 받기", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            items(AppLanguage.MODEL_DISPLAY_ORDER, key = { it.name }) { language ->
                ModelRow(
                    language = language,
                    state = modelStates[language] ?: ModelState.NotInstalled,
                    busy = busyModel != null,
                    onDownload = { viewModel.downloadModel(language) },
                    onDelete = { deleteTarget = language },
                )
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("모델 삭제", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "${target.koreanName} 모델을 삭제할까요? 삭제하면 이 언어의 오프라인 번역을 사용할 수 없으며, 나중에 다시 다운로드할 수 있습니다.",
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        viewModel.deleteModel(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("삭제", fontSize = 17.sp) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("취소", fontSize = 17.sp)
                }
            },
        )
    }
}

@Composable
private fun ModelRow(
    language: AppLanguage,
    state: ModelState,
    busy: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${language.flag} ${language.koreanName} · ${language.nativeName}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val (statusText, statusColor) = when (state) {
                        ModelState.Installed -> "✓ 설치됨" to MaterialTheme.colorScheme.primary
                        ModelState.NotInstalled -> "미설치" to MaterialTheme.colorScheme.onSurfaceVariant
                        ModelState.Downloading -> "⏳ 다운로드 중..." to MaterialTheme.colorScheme.primary
                        is ModelState.Failed -> "⚠️ ${state.message}" to MaterialTheme.colorScheme.error
                    }
                    Text(
                        text = statusText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                    )
                    if (language == AppLanguage.JAPANESE || language == AppLanguage.KOREAN) {
                        Text(
                            text = "처음 추천하는 모델",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                when (state) {
                    ModelState.Installed -> OutlinedButton(
                        onClick = onDelete,
                        enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("삭제", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error) }

                    ModelState.Downloading -> CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp)

                    else -> Button(
                        onClick = onDownload,
                        enabled = !busy,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("다운로드", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                }
            }
            if (state == ModelState.Downloading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                Text(
                    text = "Wi-Fi 연결을 권장합니다. 다운로드가 끝나면 바로 오프라인 번역을 쓸 수 있습니다.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
