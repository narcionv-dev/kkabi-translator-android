package com.kkabi.translator.ocr

/** OCR이 찾은 글자 상자의 좌표(픽셀). Android 클래스에 기대지 않는 순수 값이라 단위 테스트로 정렬을 검증할 수 있다. */
data class OcrBoundingBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = bottom - top
}

/** OCR 원문 한 줄. */
data class OcrLine(
    val text: String,
    val boundingBox: OcrBoundingBox? = null,
)

/** 원문 한 줄과 그 번역을 1:1로 묶은 결과. 줄 번역이 실패하면 [translated]는 null이고 [errorMessage]가 있다. */
data class OcrTranslatedLine(
    val original: String,
    val translated: String?,
    val errorMessage: String? = null,
)

enum class OcrFailureReason {
    UNSUPPORTED_LANGUAGE,
    NO_TEXT,
    ENGINE_ERROR,
}

/** OCR 결과. */
sealed interface OcrResult {
    data class Success(val lines: List<OcrLine>) : OcrResult

    data class Failure(
        val reason: OcrFailureReason,
        val message: String,
    ) : OcrResult
}

/** OCR + 줄별 번역 전체 결과. */
sealed interface OcrTranslationOutcome {
    data class Completed(val lines: List<OcrTranslatedLine>) : OcrTranslationOutcome
    data class MissingModel(val languages: List<com.kkabi.translator.domain.model.AppLanguage>) : OcrTranslationOutcome
    data class Failed(val message: String) : OcrTranslationOutcome
}
