package com.kkabi.translator.ocr

import com.kkabi.translator.domain.model.AppLanguage

/** ML Kit Text Recognition v2 에서 쓰는 문자 모델. */
enum class OcrModel {
    KOREAN,
    JAPANESE,
    CHINESE,
    LATIN,
    /** 지원하는 ML Kit 모델이 없음(키릴 문자). */
    UNSUPPORTED,
}

/**
 * 선택 언어에 맞는 OCR 모델 자동 선택 + 러시아어 안내([키링] 2안).
 *
 * ML Kit Text Recognition v2 공식 지원 문자: 라틴·한국어·일본어·중국어·데바나가리.
 * 키릴 문자(러시아어)는 지원하지 않으므로 사진 인식 대신 텍스트 입력으로 안내한다.
 */
object OcrLanguageSupport {

    const val RUSSIAN_UNSUPPORTED_MESSAGE = "사진 인식 미지원 → 텍스트로 입력해 주세요"
    const val NO_TEXT_MESSAGE = "텍스트를 인식하지 못했습니다. 글자가 잘 보이도록 다시 촬영해 주세요."

    fun modelFor(language: AppLanguage): OcrModel = when (language) {
        AppLanguage.KOREAN -> OcrModel.KOREAN
        AppLanguage.JAPANESE -> OcrModel.JAPANESE
        AppLanguage.CHINESE -> OcrModel.CHINESE
        AppLanguage.SPANISH, AppLanguage.ITALIAN -> OcrModel.LATIN
        AppLanguage.RUSSIAN -> OcrModel.UNSUPPORTED
    }

    fun isSupported(language: AppLanguage): Boolean = modelFor(language) != OcrModel.UNSUPPORTED
}
