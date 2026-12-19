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
        if (!isChangingConfigurations) {
            container.release()
        }
    }
}
