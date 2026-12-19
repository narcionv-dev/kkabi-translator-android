package com.kkabi.translator

import android.app.Application
import com.kkabi.translator.di.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TranslatorApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 내장 '자주 쓰는 말' 15개를 최초 1회 넣고, 기기에 설치된 번역 모델 상태를 미리 확인한다.
        appScope.launch {
            try {
                container.phraseRepository.ensureSeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        appScope.launch {
            try {
                container.translationEngine.refreshModelStates()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }
}
