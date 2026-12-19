package com.kkabi.translator.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.ui.components.NoticeBar
import com.kkabi.translator.ui.components.ScreenHeader
import com.kkabi.translator.util.formatTimestamp

/** 대화 기록 목록·상세·다시 듣기·삭제(기기 안에만 저장된 기록). */
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onBack: () -> Unit,
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val speakingId by viewModel.speakingId.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ConversationItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(
            title = "🕘 대화 기록",
            onBack = onBack,
            action = {
                if (items.isNotEmpty()) {
                    TextButton(
                        onClick = { confirmDeleteAll = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("전체 삭제", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
        message?.let { msg ->
            NoticeBar(text = msg, onDismiss = viewModel::dismissMessage)
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "아직 저장된 대화 기록이 없습니다.\n메인 화면에서 대화하면 여기에 저장됩니다.",
                    fontSize = 19.sp,
                    lineHeight = 27.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    HistoryCard(
                        item = item,
                        isSpeaking = speakingId == item.id,
                        onClick = { viewModel.select(item) },
                        onSpeak = { viewModel.speak(item) },
                        onDelete = { deleteTarget = item },
                    )
                }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("대화 기록 전체 삭제", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "저장된 대화 ${items.size}개를 모두 삭제합니다. 삭제한 기록은 되돌릴 수 없습니다.",
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAll = false
                        viewModel.deleteAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("전체 삭제", fontSize = 17.sp) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("취소", fontSize = 17.sp)
                }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("기록 삭제", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text("이 대화 기록을 삭제할까요? 삭제하면 되돌릴 수 없습니다.", fontSize = 18.sp, lineHeight = 26.sp)
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        viewModel.delete(target)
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

    selected?.let { item ->
        HistoryDetailDialog(
            item = item,
            isSpeaking = speakingId == item.id,
            onSpeak = { viewModel.speak(item) },
            onDelete = {
                viewModel.closeDetail()
                deleteTarget = item
            },
            onDismiss = viewModel::closeDetail,
        )
    }
}

@Composable
private fun HistoryCard(
    item: ConversationItem,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    onSpeak: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = formatTimestamp(item.timestamp),
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            LanguageLine(language = item.sourceLanguage.displayName, text = item.sourceText, fontSize = 19)
            Spacer(Modifier.height(6.dp))
            LanguageLine(language = item.targetLanguage.displayName, text = item.translatedText, fontSize = 22)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onSpeak,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text(if (isSpeaking) "🔊 재생 중..." else "🔊 다시 듣기", fontSize = 16.sp)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "기록 삭제",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageLine(language: String, text: String, fontSize: Int) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = language,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(92.dp).padding(top = 3.dp),
        )
        Text(
            text = text,
            fontSize = fontSize.sp,
            lineHeight = (fontSize + 6).sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HistoryDetailDialog(
    item: ConversationItem,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("대화 기록", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(formatTimestamp(item.timestamp), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("${item.sourceLanguage.displayName} · 원문", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = item.sourceText,
                    fontSize = 22.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                Text("${item.targetLanguage.displayName} · 번역", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = item.translatedText,
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        confirmButton = {
            Button(onClick = onSpeak, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (isSpeaking) "🔊 재생 중..." else "🔊 다시 듣기", fontSize = 17.sp)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("삭제", fontSize = 17.sp, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("닫기", fontSize = 17.sp)
                }
            }
        },
    )
}
