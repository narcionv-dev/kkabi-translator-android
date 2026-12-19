package com.kkabi.translator.translation

import com.kkabi.translator.domain.model.AppLanguage

/** 번역·모델 관리 중 생길 수 있는 실패. 화면에는 [message]를 사용자 안내로 보여 준다. */
sealed class TranslationException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** 번역할 내용이 비어 있다. */
    data object EmptyInput : TranslationException("번역할 내용을 입력해 주세요.")

    /**
     * 오프라인 번역 모델이 없다. 화면에는
     * "이 언어의 오프라인 번역 모델이 필요합니다." 안내와 다운로드 버튼을 보여 준다.
     */
    class MissingModel(val languages: List<AppLanguage>) : TranslationException(
        "이 언어의 오프라인 번역 모델이 필요합니다. (${languages.joinToString(", ") { it.koreanName }})",
    )

    /** 모델 다운로드 실패(네트워크 없음·저장 공간 부족 등). */
    class ModelDownloadFailed(val language: AppLanguage, val detail: String?) : TranslationException(
        "모델을 다운로드하지 못했습니다. 네트워크 연결을 확인한 뒤 다시 시도해 주세요." +
            if (detail.isNullOrBlank()) "" else " (${language.koreanName})",
    )

    /** 모델 삭제 실패. */
    class ModelDeleteFailed(val language: AppLanguage, val detail: String?) : TranslationException(
        "모델을 삭제하지 못했습니다. 잠시 후 다시 시도해 주세요.",
    )

    /** 그 밖의 번역 엔진 오류. */
    class EngineError(cause: Throwable? = null) : TranslationException(
        "번역하지 못했습니다. 다시 시도해 주세요.",
        cause,
    )
}
