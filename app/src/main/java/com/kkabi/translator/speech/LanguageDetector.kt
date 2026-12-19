package com.kkabi.translator.speech

import com.google.mlkit.nl.languageid.IdentifiedLanguage
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.kkabi.translator.util.await
import kotlinx.coroutines.CancellationException

/** 말하거나 입력한 글의 언어를 감지한다. */
interface LanguageDetector {
    suspend fun detect(text: String): LanguageDetection
}

/** ML Kit Language ID + 문자셋 보조 판별([ScriptLanguageHeuristics])을 합친 기본 구현. */
class MlKitLanguageDetector : LanguageDetector {

    private val client by lazy { LanguageIdentification.getClient() }

    override suspend fun detect(text: String): LanguageDetection {
        if (text.isBlank()) {
            return LanguageDecisionCombiner.combine(text, emptyList(), mlKitAvailable = false)
        }
        val results: List<Pair<String, Float>> = try {
            val identified: List<IdentifiedLanguage> = client.identifyPossibleLanguages(text).await()
            val pairs = ArrayList<Pair<String, Float>>(identified.size)
            for (item in identified) {
                pairs.add(item.languageTag to item.confidence)
            }
            pairs
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ML Kit을 못 쓰는 환경에서도 문자셋 판별로 계속 동작한다.
            emptyList()
        }
        return LanguageDecisionCombiner.combine(text, results, mlKitAvailable = results.isNotEmpty())
    }
}
