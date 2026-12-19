package com.kkabi.translator.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.util.await
import kotlinx.coroutines.CancellationException

/**
 * ML Kit Text Recognition v2 기반 OCR 엔진.
 *
 * · 선택 언어에 맞는 문자 모델을 자동으로 고른다
 *   (한국어·일본어·중국어는 전용 모델, 스페인어·이탈리아어는 라틴 모델).
 * · 러시아어(키릴 문자)는 ML Kit이 지원하지 않아 [OcrFailureReason.UNSUPPORTED_LANGUAGE]로 돌려준다.
 * · 결과는 블록이 아니라 "줄" 단위로 잘라 돌려주어 원문↔번역을 1:1로 맞출 수 있게 한다.
 * · 호출마다 인식기를 만들고 끝나면 바로 close() 해 메모리를 오래 잡지 않는다.
 */
class MlKitOcrEngine : OcrEngine {

    override fun isLanguageSupported(language: AppLanguage): Boolean =
        OcrLanguageSupport.isSupported(language)

    override suspend fun recognize(bitmap: Bitmap, language: AppLanguage): OcrResult {
        if (bitmap.isRecycled) {
            return OcrResult.Failure(OcrFailureReason.ENGINE_ERROR, OcrLanguageSupport.NO_TEXT_MESSAGE)
        }
        if (!isLanguageSupported(language)) {
            return OcrResult.Failure(
                OcrFailureReason.UNSUPPORTED_LANGUAGE,
                OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE,
            )
        }
        val recognizer: TextRecognizer = createRecognizer(language)
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = recognizer.process(image).await()
            val lines = result.textBlocks
                .flatMap { block -> block.lines }
                .map { line ->
                    val box = line.boundingBox?.let { rect ->
                        OcrBoundingBox(rect.left, rect.top, rect.right, rect.bottom)
                    }
                    OcrLine(line.text, box)
                }
                .filter { it.text.isNotBlank() }
            if (lines.isEmpty()) {
                OcrResult.Failure(OcrFailureReason.NO_TEXT, OcrLanguageSupport.NO_TEXT_MESSAGE)
            } else {
                OcrResult.Success(lines)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            OcrResult.Failure(OcrFailureReason.ENGINE_ERROR, OcrLanguageSupport.NO_TEXT_MESSAGE)
        } finally {
            try {
                recognizer.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun createRecognizer(language: AppLanguage): TextRecognizer = when (OcrLanguageSupport.modelFor(language)) {
        OcrModel.KOREAN -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        OcrModel.JAPANESE -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        OcrModel.CHINESE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        OcrModel.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        OcrModel.UNSUPPORTED -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
}
