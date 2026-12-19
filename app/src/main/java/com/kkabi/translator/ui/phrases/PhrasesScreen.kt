package com.kkabi.translator.ui.phrases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.Phrase
import com.kkabi.translator.ui.components.NoticeBar
import com.kkabi.translator.ui.components.ScreenHeader

/**
 * 자주 쓰는 말 화면.
 *
 * · 내장 15개는 검수된 고정 번역을 바로 보여 주고, 누르면 즉시 그 언어로 TTS 재생한다.
 * · 사용자가 추가한 문장은 누를 때 번역 엔진으로 번역해 말한다.
 * · 즐겨찾기(★)를 누르면 위로 올라가고, 사용자 문장은 삭제할 수 있다.
 */
@Composable
fun PhrasesScreen(
    viewModel: PhrasesViewModel,
    onOpenModelSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val phrases by viewModel.phrases.collectAsStateWithLifecycle()
    val partnerLanguage by viewModel.partnerLanguage.collectAsStateWithLifecycle()
    val speechResult by viewModel.speechResult.collectAsStateWithLifecycle()
    val busyPhraseId by viewModel.busyPhraseId.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val missingModels by viewModel.missingModels.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var newPhraseText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Phrase?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(
            title = "💬 자주 쓰는 말",
            onBack = onBack,
            action = {
                TextButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("추가", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            },
        )
        Text(
            text = "지금 말할 언어: ${partnerLanguage.displayName} · 문장을 누르면 바로 번역해 읽어 줍니다",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        message?.let { msg ->
            NoticeBar(text = msg, isError = missingModels.isNotEmpty(), onDismiss = viewModel::dismissMessage)
        }
        if (missingModels.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "이 문장을 말하려면 오프라인 번역 모델이 필요합니다.",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = onOpenModelSettings, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("모델 받기", fontSize = 16.sp)
                }
            }
        }

        speechResult?.let { result ->
            PhraseResultCard(result = result, onReplay = viewModel::replayLast)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(phrases, key = { it.id }) { phrase ->
                PhraseCard(
                    phrase = phrase,
                    partnerLanguage = partnerLanguage,
                    busy = busyPhraseId == phrase.id,
                    onClick = { viewModel.speakPhrase(phrase) },
                    onToggleFavorite = { viewModel.toggleFavorite(phrase) },
                    onDelete = { deleteTarget = phrase },
                )
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("자주 쓰는 말 추가", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "한국어로 문장을 입력하면 지금 선택한 상대 언어로 번역해 읽어 줍니다.",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = newPhraseText,
                        onValueChange = { newPhraseText = it },
                        placeholder = { Text("예: 이거 조금 깎아 주세요", fontSize = 18.sp) },
                        textStyle = TextStyle(fontSize = 20.sp),
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addPhrase(newPhraseText)
                        newPhraseText = ""
                        showAddDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("추가", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("취소", fontSize = 17.sp)
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("문장 삭제", style = MaterialTheme.typography.titleLarge) },
            text = { Text("“${target.korean}” 문장을 자주 쓰는 말에서 삭제할까요?", fontSize = 18.sp, lineHeight = 26.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        viewModel.deletePhrase(target)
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
private fun PhraseResultCard(result: PhraseSpeechResult, onReplay: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = "${result.partnerLanguage.displayName} · ${if (result.fromFixedCatalog) "검수된 고정 번역" else "온디바이스 번역"}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = result.translation,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = result.korean,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                modifier = Modifier.padding(top = 4.dp),
            )
            OutlinedButton(
                onClick = onReplay,
                modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp),
            ) { Text("🔊 다시 듣기", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun PhraseCard(
    phrase: Phrase,
    partnerLanguage: AppLanguage,
    busy: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    val fixed = phrase.fixedTranslation(partnerLanguage)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                Text(
                    text = if (phrase.isFavorite) "★" else "☆",
                    fontSize = 24.sp,
                    color = if (phrase.isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = phrase.korean,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                if (fixed != null) {
                    Text(
                        text = fixed,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = "누르면 ${partnerLanguage.koreanName}로 번역해 읽어 줍니다",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (busy) {
                CircularProgressIndicator(Modifier.size(30.dp).padding(end = 6.dp), strokeWidth = 3.dp)
            } else {
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) { Text("🔊", fontSize = 20.sp) }
            }
            if (!phrase.isBuiltIn) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "문장 삭제",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
