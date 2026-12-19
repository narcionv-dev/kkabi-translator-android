package com.kkabi.translator.translation

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.TranslationResult
import kotlinx.coroutines.flow.StateFlow

/**
 * 번역 엔진 계약.
 *
 * 기본 구현은 ML Kit 온디바이스 번역([MlKitTranslationEngine])이며,
 * 나중에 외부 번역 API를 연결할 때는 [RemoteTranslationEngine]을 구현해 이 자리에 끼운다.
 */
interface TranslationEngine {

    /** 기록·안내에 남길 엔진 이름. */
    val engineName: String

    /** 번역할 때 네트워크가 필요한 엔진인지(ML Kit 온디바이스는 false). */
    val requiresNetwork: Boolean

    /** 언어별 모델을 미리 받아 두고 지우는 관리 기능을 제공하는지. */
    val supportsOfflineModels: Boolean

    /** 언어별 오프라인 모델 상태. 아직 확인 전이면 비어 있을 수 있다. */
    val modelStates: StateFlow<Map<AppLanguage, ModelState>>

    /** 기기에 있는 모델 목록을 다시 읽는다. */
    suspend fun refreshModelStates()

    /** [language] 모델을 내려받는다. 실패하면 [TranslationException.ModelDownloadFailed]. */
    suspend fun downloadModel(language: AppLanguage)

    /** [language] 모델을 삭제한다. 실패하면 [TranslationException.ModelDeleteFailed]. */
    suspend fun deleteModel(language: AppLanguage)

    /**
     * [text]를 [source]에서 [target]로 번역한다.
     *
     * @throws TranslationException.EmptyInput 빈 입력
     * @throws TranslationException.MissingModel 모델 미설치
     * @throws TranslationException.EngineError 그 밖의 오류
     */
    suspend fun translate(text: String, source: AppLanguage, target: AppLanguage): TranslationResult
}
