package com.kkabi.translator.ui.main

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.kkabi.translator.domain.model.FontScaleOption

/**
 * 번역 결과 글자 크기 자동 조절(프롬프트 21번).
 *
 * · 짧은 문장(20자 이하, 한 줄): 64sp
 * · 일반 문장(60자 이하): 46sp
 * · 긴 문장: 32sp
 * 설정의 "큰 글씨"(1.0배) / "더 큰 글씨"(1.25배)를 곱한다.
 *
 * 상단(상대 언어) 영역은 텍스트만 정확히 180도 회전한다.
 */
object ResultTextSizing {

    const val TOP_PANEL_ROTATION_DEGREES = 180f
    const val SHORT_MAX_CHARS = 20
    const val NORMAL_MAX_CHARS = 60

    const val SHORT_FONT_SP = 64f
    const val NORMAL_FONT_SP = 46f
    const val LONG_FONT_SP = 34f

    fun baseFontSizeSp(text: String): Float {
        val trimmed = text.trim()
        val length = trimmed.length
        val lineCount = trimmed.count { it == '\n' } + 1
        return when {
            length <= SHORT_MAX_CHARS && lineCount == 1 -> SHORT_FONT_SP
            length <= NORMAL_MAX_CHARS -> NORMAL_FONT_SP
            else -> LONG_FONT_SP
        }
    }

    fun fontSizeFor(text: String, option: FontScaleOption): TextUnit =
        (baseFontSizeSp(text) * option.scale).sp
}
