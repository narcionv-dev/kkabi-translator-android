package com.kkabi.translator.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.ocr.OcrLanguageSupport
import com.kkabi.translator.ui.components.ScreenHeader
import java.io.File

/**
 * 카메라 메뉴판·간판 번역 화면.
 *
 * · 카메라 권한은 이 화면에 들어올 때(기능 사용 시점) 한 번만 요청한다.
 * · 촬영 → "텍스트를 분석하는 중..." → "번역하는 중..." → 원문↔번역 1:1 목록.
 * · 러시아어(키릴 문자)는 ML Kit OCR이 지원하지 않아 "사진 인식 미지원 → 텍스트로 입력해 주세요"로 안내한다.
 */
@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onBack: () -> Unit,
    onOpenTextInput: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(title = "📷 카메라 번역", onBack = onBack)
        PhotoLanguageChips(
            photoLanguage = state.photoLanguage,
            onSelect = viewModel::selectPhotoLanguage,
        )

        when {
            !hasPermission -> CameraPermissionFallback(
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenTextInput = onOpenTextInput,
                modifier = Modifier.weight(1f),
            )

            state.phase == CameraPhase.UNSUPPORTED -> UnsupportedLanguagePanel(
                onOpenTextInput = onOpenTextInput,
                modifier = Modifier.weight(1f),
            )

            state.phase == CameraPhase.DONE -> CameraResultList(
                state = state,
                onSpeakLine = viewModel::speakLine,
                onReset = viewModel::reset,
                onOpenTextInput = onOpenTextInput,
                modifier = Modifier.weight(1f),
            )

            else -> CameraCapturePanel(
                state = state,
                onCaptured = viewModel::processCapturedFile,
                onCaptureFailed = viewModel::onCaptureFailed,
                onReset = viewModel::reset,
                onDownloadModels = viewModel::downloadMissingModels,
                onOpenTextInput = onOpenTextInput,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PhotoLanguageChips(
    photoLanguage: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(
            text = "사진 속 글의 언어를 고르세요",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppLanguage.entries.forEach { language ->
                val selected = language == photoLanguage
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(language) },
                    label = {
                        Text(
                            text = "${language.flag} ${language.nativeName}",
                            fontSize = 15.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    leadingIcon = if (selected) {
                        { Text("✓", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun CameraCapturePanel(
    state: CameraUiState,
    onCaptured: (File) -> Unit,
    onCaptureFailed: (String?) -> Unit,
    onReset: () -> Unit,
    onDownloadModels: () -> Unit,
    onOpenTextInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    val busy = state.phase == CameraPhase.ANALYZING || state.phase == CameraPhase.TRANSLATING

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black),
        ) {
            AndroidView(
                factory = { ctx ->
                    val view = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                    previewView = view
                    val executor = ContextCompat.getMainExecutor(ctx)
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener(
                        {
                            try {
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                                val capture = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture,
                                )
                                imageCapture = capture
                            } catch (e: Exception) {
                                onCaptureFailed(e.message)
                            }
                        },
                        executor,
                    )
                    view
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (busy) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                ) {
                    Text(
                        text = state.message ?: "텍스트를 분석하는 중...",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
            }

            if (state.phase == CameraPhase.ERROR && state.message != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = "⚠️ ${state.message}",
                            fontSize = 17.sp,
                            lineHeight = 23.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.missingModels.isNotEmpty()) {
                                Button(
                                    onClick = onDownloadModels,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) { Text("⬇️ 모델 다운로드", fontSize = 16.sp) }
                            }
                            OutlinedButton(
                                onClick = onReset,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text("다시 촬영", fontSize = 16.sp) }
                            OutlinedButton(
                                onClick = onOpenTextInput,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text("⌨ 텍스트 입력", fontSize = 16.sp) }
                        }
                    }
                }
            }
        }

        Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                state.message?.takeIf { state.phase != CameraPhase.ERROR && !busy }?.let { notice ->
                    Text(
                        text = "ℹ️ $notice",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Text(
                    text = "${state.photoLanguage.displayName} → ${state.targetLanguage.displayName}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        val capture = imageCapture
                        val view = previewView
                        if (capture != null && !busy) {
                            capture.targetRotation = view?.display?.rotation ?: Surface.ROTATION_0
                            val photoFile = File(context.cacheDir, "ocr_capture_${System.currentTimeMillis()}.jpg")
                            val options = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                            capture.takePicture(
                                options,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        onCaptured(photoFile)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        photoFile.delete()
                                        onCaptureFailed(exception.message)
                                    }
                                },
                            )
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 60.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Text(
                        text = if (busy) "⏳ 처리 중..." else "📷 사진 촬영",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraResultList(
    state: CameraUiState,
    onSpeakLine: (Int) -> Unit,
    onReset: () -> Unit,
    onOpenTextInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${state.photoLanguage.displayName} → ${state.targetLanguage.displayName}",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text("원문 ↔ 번역 ${state.lines.size}줄", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.message?.let { notice ->
            Text(
                text = "ℹ️ $notice",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            itemsIndexed(state.lines) { index, line ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = line.original,
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            if (line.translated != null) {
                                Text(
                                    text = line.translated,
                                    fontSize = 24.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            } else {
                                Text(
                                    text = "⚠️ ${line.errorMessage ?: "이 줄을 번역하지 못했습니다."}",
                                    fontSize = 17.sp,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onSpeakLine(index) },
                            modifier = Modifier.padding(start = 6.dp).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(if (state.speakingLineIndex == index) "🔊 듣는 중" else "🔊", fontSize = 18.sp)
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onReset,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text("📷 다른 사진 찍기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = onOpenTextInput,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text("⌨ 텍스트로 입력", fontSize = 17.sp) }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    onRequestPermission: () -> Unit,
    onOpenTextInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("📷", fontSize = 56.sp)
        Text(
            text = "카메라를 사용할 수 없습니다.",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "카메라 권한을 허용하거나, 텍스트로 입력해 번역할 수 있습니다.",
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        Button(
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text("권한 다시 요청", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenTextInput,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text("⌨ 텍스트로 입력", fontSize = 20.sp) }
    }
}

@Composable
private fun UnsupportedLanguagePanel(
    onOpenTextInput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🚫", fontSize = 56.sp)
        Text(
            text = "사진 인식 미지원 → 텍스트로 입력해 주세요",
            fontSize = 24.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        Text(
            text = "러시아어(키릴 문자)는 ML Kit 글자 인식이 지원하지 않습니다.\n위에서 다른 언어를 고르거나 텍스트로 입력해 주세요.",
            fontSize = 17.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onOpenTextInput,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text("⌨ 텍스트로 입력", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        Text(
            text = OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
