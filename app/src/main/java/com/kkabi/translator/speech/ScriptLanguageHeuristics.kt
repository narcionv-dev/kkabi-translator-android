package com.kkabi.translator.speech

/** 문자 종류별 글자 수. */
data class ScriptProfile(
    val hangul: Int = 0,
    val kana: Int = 0,
    val han: Int = 0,
    val cyrillic: Int = 0,
    val latin: Int = 0,
) {
    val totalLetters: Int get() = hangul + kana + han + cyrillic + latin
}

/** 문자셋만으로 내리는 1차 추정. */
enum class ScriptGuess {
    KOREAN,
    JAPANESE,
    RUSSIAN,
    /** 한자만 있어 중국어인지 일본어인지 문자만으로는 모른다(ML Kit이 판단). */
    CHINESE_OR_JAPANESE,
    /** 라틴 문자: 스페인어·이탈리아어 중 어느 것인지 ML Kit이 판단한다. */
    LATIN_ES_IT,
    UNKNOWN,
}

/**
 * 문자셋 보조 판별기([까바] 보완 2).
 *
 * ML Kit Language ID는 짧은 말에서 흔들릴 수 있어, 문자 종류(한글·가나·한자·키릴·라틴)를
 * 함께 본다. 가나(ひらがな·カタカナ)는 일본어에만, 키릴 문자는 러시아어에만 쓰이므로
 * 이 둘이 보이면 언어를 거의 확정할 수 있다.
 */
object ScriptLanguageHeuristics {

    fun profile(text: String): ScriptProfile {
        var hangul = 0
        var kana = 0
        var han = 0
        var cyrillic = 0
        var latin = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            when {
                isHangul(cp) -> hangul++
                isKana(cp) -> kana++
                isHan(cp) -> han++
                isCyrillic(cp) -> cyrillic++
                isLatin(cp) -> latin++
            }
        }
        return ScriptProfile(hangul, kana, han, cyrillic, latin)
    }

    fun guess(text: String, profile: ScriptProfile = profile(text)): ScriptGuess {
        if (profile.totalLetters == 0) return ScriptGuess.UNKNOWN
        // 가나는 일본어에만 쓰인다(일본어 문장에 한자가 더 많아도 일본어).
        if (profile.kana > 0) return ScriptGuess.JAPANESE
        // 한글이 있으면 한국어(한자 섞임은 무시).
        if (profile.hangul > 0) return ScriptGuess.KOREAN
        // 키릴 문자가 가장 많으면 러시아어.
        if (profile.cyrillic > 0 && profile.cyrillic >= maxOf(profile.han, profile.latin)) {
            return ScriptGuess.RUSSIAN
        }
        return when {
            profile.han > 0 && profile.han >= profile.latin -> ScriptGuess.CHINESE_OR_JAPANESE
            profile.latin > 0 -> ScriptGuess.LATIN_ES_IT
            profile.cyrillic > 0 -> ScriptGuess.RUSSIAN
            else -> ScriptGuess.UNKNOWN
        }
    }

    /** ñ·Ñ·¿·¡ 는 스페인어에서만 쓰는 표지다. */
    fun hasSpanishMarker(text: String): Boolean =
        text.any { it == 'ñ' || it == 'Ñ' || it == '¿' || it == '¡' }

    private fun isHangul(cp: Int): Boolean =
        (cp in 0xAC00..0xD7A3) || (cp in 0x1100..0x11FF) || (cp in 0x3130..0x318F) || (cp in 0xA960..0xA97F)

    private fun isKana(cp: Int): Boolean =
        (cp in 0x3040..0x309F) || (cp in 0x30A0..0x30FF) || (cp in 0x31F0..0x31FF) || (cp in 0xFF66..0xFF9D)

    private fun isHan(cp: Int): Boolean =
        (cp in 0x4E00..0x9FFF) || (cp in 0x3400..0x4DBF) || (cp in 0xF900..0xFAFF) || (cp in 0x20000..0x2A6DF)

    private fun isCyrillic(cp: Int): Boolean =
        (cp in 0x0400..0x04FF) || (cp in 0x0500..0x052F)

    private fun isLatin(cp: Int): Boolean =
        (cp in 'A'.code..'Z'.code) ||
            (cp in 'a'.code..'z'.code) ||
            (cp in 0x00C0..0x00FF && cp != 0x00D7 && cp != 0x00F7 && cp != 0x00BF && cp != 0x00A1) ||
            (cp in 0x0100..0x017F)
}
