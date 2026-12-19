package com.kkabi.translator.translation

/** 언어별 오프라인 번역 모델 상태. */
sealed interface ModelState {
    data object Installed : ModelState
    data object NotInstalled : ModelState
    data object Downloading : ModelState
    data class Failed(val message: String) : ModelState
}
