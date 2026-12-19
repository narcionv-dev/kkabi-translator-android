package com.kkabi.translator.ocr

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.translation.TranslationEngine
import com.kkabi.translator.translation.TranslationException
import kotlinx.coroutines.CancellationException
import kotlin.math.abs

/**
 * OCR 줄 정렬과 1:1 번역 매칭.
 *
 * [까비] 보완 1: ML Kit 결과를 Y좌표(위→아래) 기준으로 줄 정렬하고, 같은 시각 줄에 있는
 * 조각들은 왼쪽→오른쪽으로 이어 붙여 원문 줄 순서와 번역 줄 순서가 1:1로 맞게 한다.
 */
object OcrLineMatcher {

    /**
     * 줄을 위→아래로 정렬한다. 같은 줄(세로 중심 차이가 줄 높이의 60% 이내)은 왼쪽→오른쪽.
     * 좌표가 없는 줄은 원래 순서를 지켜 맨 뒤에 둔다.
     */
    fun sortLines(lines: List<OcrLine>): List<OcrLine> {
        if (lines.size <= 1) return lines
        val withBox = lines.filter { it.boundingBox != null }
            .sortedWith(compareBy({ it.boundingBox!!.top }, { it.boundingBox!!.left }))
        val withoutBox = lines.filter { it.boundingBox == null }
        if (withBox.isEmpty()) return lines

        val result = mutableListOf<OcrLine>()
        val row = mutableListOf<OcrLine>()
        var topSum = 0
        var bottomSum = 0

        fun flushRow() {
            if (row.isNotEmpty()) {
                result.addAll(row.sortedWith(compareBy({ it.boundingBox!!.left }, { it.boundingBox!!.top })))
                row.clear()
                topSum = 0
                bottomSum = 0
            }
        }

        for (line in withBox) {
            val box = line.boundingBox!!
            if (row.isEmpty()) {
                row.add(line)
                topSum = box.top
                bottomSum = box.bottom
                continue
            }
            val avgTop = topSum / row.size
            val avgBottom = bottomSum / row.size
            val avgCenter = (avgTop + avgBottom) / 2f
            val avgHeight = maxOf(avgBottom - avgTop, 16)
            val tolerance = avgHeight * 0.6f
            if (abs(box.centerY - avgCenter) <= tolerance) {
                row.add(line)
                topSum += box.top
                bottomSum += box.bottom
            } else {
                flushRow()
                row.add(line)
                topSum = box.top
                bottomSum = box.bottom
            }
        }
        flushRow()
        result.addAll(withoutBox)
        return result
    }

    /**
     * 정렬된 줄을 하나씩 번역해 원문 줄 ↔ 번역 줄을 1:1로 맞춘다.
     *
     * · 모델이 없으면 전체를 [OcrTranslationOutcome.MissingModel]로 돌려준다(첫 줄에서 바로 감지).
     * · 한 줄만 번역에 실패하면 그 줄만 [OcrTranslatedLine.errorMessage]를 남기고 나머지는 계속한다.
     */
    suspend fun translateLines(
        lines: List<OcrLine>,
        source: AppLanguage,
        target: AppLanguage,
        engine: TranslationEngine,
    ): OcrTranslationOutcome {
        val usable = lines.filter { it.text.isNotBlank() }
        if (usable.isEmpty()) return OcrTranslationOutcome.Failed(OcrLanguageSupport.NO_TEXT_MESSAGE)

        val translated = ArrayList<OcrTranslatedLine>(usable.size)
        for (line in usable) {
            try {
                val result = engine.translate(line.text, source, target)
                translated.add(OcrTranslatedLine(original = line.text, translated = result.translatedText))
            } catch (e: CancellationException) {
                throw e
            } catch (e: TranslationException.MissingModel) {
                return OcrTranslationOutcome.MissingModel(e.languages)
            } catch (e: TranslationException.EmptyInput) {
                continue
            } catch (e: Exception) {
                translated.add(
                    OcrTranslatedLine(
                        original = line.text,
                        translated = null,
                        errorMessage = "이 줄을 번역하지 못했습니다.",
                    ),
                )
            }
        }
        if (translated.isEmpty()) return OcrTranslationOutcome.Failed("번역하지 못했습니다. 다시 시도해 주세요.")
        return OcrTranslationOutcome.Completed(translated)
    }
}
