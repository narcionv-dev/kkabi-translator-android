package com.kkabi.translator.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kkabi.translator.di.AppContainer
import com.kkabi.translator.ui.camera.CameraScreen
import com.kkabi.translator.ui.camera.CameraViewModel
import com.kkabi.translator.ui.history.HistoryScreen
import com.kkabi.translator.ui.history.HistoryViewModel
import com.kkabi.translator.ui.main.MainScreen
import com.kkabi.translator.ui.main.MainViewModel
import com.kkabi.translator.ui.phrases.PhrasesScreen
import com.kkabi.translator.ui.phrases.PhrasesViewModel
import com.kkabi.translator.ui.settings.ModelManagementScreen
import com.kkabi.translator.ui.settings.SettingsScreen
import com.kkabi.translator.ui.settings.SettingsViewModel

/** 화면 경로. */
object TranslatorRoutes {
    const val MAIN = "main"
    const val CAMERA = "camera"
    const val HISTORY = "history"
    const val PHRASES = "phrases"
    const val SETTINGS = "settings"
    const val MODELS = "models"
}

@Composable
fun TranslatorNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = TranslatorRoutes.MAIN) {
        composable(TranslatorRoutes.MAIN) { entry ->
            val viewModel: MainViewModel = viewModel(
                viewModelStoreOwner = entry,
                factory = container.mainViewModelFactory,
            )
            MainScreen(
                viewModel = viewModel,
                onOpenCamera = { navController.navigate(TranslatorRoutes.CAMERA) },
                onOpenHistory = { navController.navigate(TranslatorRoutes.HISTORY) },
                onOpenPhrases = { navController.navigate(TranslatorRoutes.PHRASES) },
                onOpenSettings = { navController.navigate(TranslatorRoutes.SETTINGS) },
            )
        }

        composable(TranslatorRoutes.CAMERA) {
            val cameraViewModel: CameraViewModel = viewModel(factory = container.cameraViewModelFactory)
            // 카메라 화면에서 "텍스트로 입력"을 누르면 메인 화면의 같은 ViewModel에 입력 창을 열게 한다.
            val mainEntry = remember { navController.getBackStackEntry(TranslatorRoutes.MAIN) }
            val mainViewModel: MainViewModel = viewModel(
                viewModelStoreOwner = mainEntry,
                factory = container.mainViewModelFactory,
            )
            CameraScreen(
                viewModel = cameraViewModel,
                onBack = { navController.popBackStack() },
                onOpenTextInput = {
                    mainViewModel.openTextInput()
                    navController.popBackStack(TranslatorRoutes.MAIN, inclusive = false)
                },
            )
        }

        composable(TranslatorRoutes.HISTORY) {
            val viewModel: HistoryViewModel = viewModel(factory = container.historyViewModelFactory)
            HistoryScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        composable(TranslatorRoutes.PHRASES) {
            val viewModel: PhrasesViewModel = viewModel(factory = container.phrasesViewModelFactory)
            PhrasesScreen(
                viewModel = viewModel,
                onOpenModelSettings = { navController.navigate(TranslatorRoutes.MODELS) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(TranslatorRoutes.SETTINGS) {
            val viewModel: SettingsViewModel = viewModel(factory = container.settingsViewModelFactory)
            SettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenModelManagement = { navController.navigate(TranslatorRoutes.MODELS) },
            )
        }

        composable(TranslatorRoutes.MODELS) {
            val viewModel: SettingsViewModel = viewModel(factory = container.settingsViewModelFactory)
            ModelManagementScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
    }
}
