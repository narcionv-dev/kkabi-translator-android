package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.translation.ModelState

enum class ModelReadinessKind {
    READY_OFFLINE,
    DOWNLOADING,
    MODEL_REQUIRED_ONLINE,
    MODEL_REQUIRED_OFFLINE,
}

/** 상단에 보여 줄 "지금 번역 가능한 상태" 안내. */
data class ModelReadinessBanner(
    val kind: ModelReadinessKind,
    val icon: String,
    val title: String,
    val subtitle: String,
) {
    val titleWithIcon: String get() = "$icon $title"
}

/**
 * 네트워크 연결 여부 자체보다 "현재 번역 가능한 상태"를 알아보기 쉽게 보여 준다(프롬프트 18번).
 */
object ModelReadiness {

    fun missingForPair(partner: AppLanguage, states: Map<AppLanguage, ModelState>): List<AppLanguage> =
        listOf(AppLanguage.KOREAN, partner)
            .distinct()
            .filter { states[it] != ModelState.Installed }

    fun describe(
        partner: AppLanguage,
        states: Map<AppLanguage, ModelState>,
        isOnline: Boolean,
    ): ModelReadinessBanner {
        val downloading = listOf(AppLanguage.KOREAN, partner)
            .distinct()
            .filter { states[it] == ModelState.Downloading }
        if (downloading.isNotEmpty()) {
            return ModelReadinessBanner(
                kind = ModelReadinessKind.DOWNLOADING,
                icon = "⏳",
                title = "번역 모델 다운로드 중",
                subtitle = "${downloading.joinToString(", ") { it.koreanName }} 모델을 받고 있습니다. Wi-Fi 연결을 권장합니다.",
            )
        }
        val missing = missingForPair(partner, states)
        if (missing.isEmpty()) {
            return ModelReadinessBanner(
                kind = ModelReadinessKind.READY_OFFLINE,
                icon = "●",
                title = "오프라인 번역 가능",
                subtitle = "인터넷 없이 기기 안에서 번역합니다.",
            )
        }
        return if (isOnline) {
            ModelReadinessBanner(
                kind = ModelReadinessKind.MODEL_REQUIRED_ONLINE,
                icon = "⚠",
                title = "번역 모델 필요",
                subtitle = "온라인입니다. ${missing.joinToString(", ") { it.koreanName }} 번역 모델(약 30MB)을 받으면 오프라인에서도 번역할 수 있습니다.",
            )
        } else {
            ModelReadinessBanner(
                kind = ModelReadinessKind.MODEL_REQUIRED_OFFLINE,
                icon = "⚠",
                title = "번역 모델 필요",
                subtitle = "오프라인 상태입니다. 인터넷에 연결한 뒤 ${missing.joinToString(", ") { it.koreanName }} 모델을 받아 주세요.",
            )
        }
    }
}
