package com.kkabi.translator.domain.model

import java.util.Locale

/**
 * 이 앱이 다루는 6개 언어.
 *
 * 기본 대화 방향은 항상 "한국어 ↔ 상대 언어 1개"이며, 상대 언어는 [PARTNER_LANGUAGES] 중에서 고른다.
 */
enum class AppLanguage(
    /** Android SpeechRecognizer·TTS·저장에 쓰는 BCP-47 태그. */
    val bcp47: String,
    /** ML Kit Translate / Language ID / Text Recognition v2 에서 쓰는 언어 코드. */
    val mlKitTag: String,
    /** 앱 안내에 쓰는 한국어 이름. */
    val koreanName: String,
    /** 상대방에게 보여 주는 원어 표기. */
    val nativeName: String,
    val flag: String,
) {
    KOREAN("ko-KR", "ko", "한국어", "한국어", "🇰🇷"),
    JAPANESE("ja-JP", "ja", "일본어", "日本語", "🇯🇵"),
    RUSSIAN("ru-RU", "ru", "러시아어", "Русский", "🇷🇺"),
    SPANISH("es-ES", "es", "스페인어", "Español", "🇪🇸"),
    ITALIAN("it-IT", "it", "이탈리아어", "Italiano", "🇮🇹"),
    CHINESE("zh-CN", "zh", "중국어", "中文", "🇨🇳");

    val locale: Locale get() = Locale.forLanguageTag(bcp47)

    /** 화면에 쓰는 짧은 표기: "🇯🇵 日本語" */
    val displayName: String get() = "$flag $nativeName"

    companion object {
        /** 상대 언어 선택 바에 노출하는 5개 언어(한국어 제외, 프롬프트의 지원 언어 순서). */
        val PARTNER_LANGUAGES: List<AppLanguage> = listOf(JAPANESE, RUSSIAN, SPANISH, ITALIAN, CHINESE)

        /** 언어 모델 관리 화면의 표시 순서(프롬프트 예시와 같게 한국어·일본어·중국어를 먼저). */
        val MODEL_DISPLAY_ORDER: List<AppLanguage> = listOf(KOREAN, JAPANESE, CHINESE, RUSSIAN, SPANISH, ITALIAN)

        /** BCP-47(`ko-KR`) 또는 ML Kit 코드(`ko`)를 언어로 바꾼다. 모르는 값이면 null. */
        fun fromTag(tag: String?): AppLanguage? {
            val normalized = tag?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            entries.firstOrNull { it.bcp47.equals(normalized, ignoreCase = true) }?.let { return it }
            // ML Kit Language ID는 "ko", "zh-Latn"처럼 기본 언어 코드나 변형 태그를 돌려준다.
            val primary = normalized.substringBefore('-').substringBefore('_').lowercase()
            return entries.firstOrNull { it.mlKitTag.equals(primary, ignoreCase = true) }
        }

        /** 저장된 태그를 읽을 때 쓰는 기본값 포함 변환(알 수 없는 값이면 [fallback]). */
        fun fromTagOrDefault(tag: String?, fallback: AppLanguage = JAPANESE): AppLanguage =
            fromTag(tag) ?: fallback
    }
}
