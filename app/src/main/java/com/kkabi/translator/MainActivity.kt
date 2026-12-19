package com.kkabi.translator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.kkabi.translator.di.AppContainer
import com.kkabi.translator.navigation.TranslatorNavHost
import com.kkabi.translator.ui.theme.KkabiTranslatorTheme

class MainActivity : ComponentActivity() {

    private val container: AppContainer by lazy { (application as TranslatorApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 최근 앱에서 다시 열어 TTS 엔진이 이전에 release()된 상태로 남아 있어도 화면 진입 시 다시 초기화한다.
        container.ttsEngine.ensureInitialized()
        setContent {
            KkabiTranslatorTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    TranslatorNavHost(container = container)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 화면 회전 등 구성 변경이 아닌 실제 종료일 때만 TTS·음성 인식 자원을 정리한다.
        // (프로세스가 살아 남아 최근 앱에서 다시 열리면 위 ensureInitialized()·awaitReady()가 다시 초기화한다.)
        if (!isChangingConfigurations) {
            container.release()
        }
    }
}
