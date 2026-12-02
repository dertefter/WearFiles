package com.dertefter.wearfiles

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.dertefter.wearfiles.data.TransferRepository
import com.dertefter.wearfiles.presentation.AboutScreen
import com.dertefter.wearfiles.presentation.LogsScreen
import com.dertefter.wearfiles.presentation.MainScreen
import com.dertefter.wearfiles.presentation.MainViewModel
import com.dertefter.wearfiles.ui.theme.WearFilesTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {

        installSplashScreen()

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            WearFilesTheme {

                val navController = rememberNavController()

                NavHost(
                    modifier = Modifier.background(MaterialTheme.colorScheme.background),
                    navController = navController,
                    startDestination = "main",
                    enterTransition = { slideInHorizontally(initialOffsetX = { it }) + fadeIn() },
                    exitTransition = { slideOutHorizontally(targetOffsetX = { -it }) + fadeOut() },
                    popEnterTransition = { slideInHorizontally(initialOffsetX = { -it }) + fadeIn() },
                    popExitTransition = { slideOutHorizontally(targetOffsetX = { it }) + fadeOut() },
                    predictivePopEnterTransition = { it ->
                        val t = if (it == 0) -1 else 1
                        slideInHorizontally(initialOffsetX = { t*it/6 }) + fadeIn()
                    },
                    predictivePopExitTransition = {
                        val t = if (it == 0) 1 else -1
                        slideOutHorizontally(targetOffsetX = { t*it/2 }) + fadeOut()
                    },

                ) {
                    composable("main") {
                        MainScreen(
                            availableNodes = TransferRepository.availableNodes,
                            selectedNodeId = TransferRepository.selectedNodeId,
                            sharedUris = viewModel.sharedUris,
                            showGooglePlayServicesDialog = viewModel.showGooglePlayServicesDialog,
                            onDismissGooglePlayServicesDialog = { viewModel.dismissGooglePlayServicesDialog() },
                            onNodeSelected = { viewModel.onNodeSelected(it) },
                            onMenuClick = { navController.navigate("about") },
                            widthSizeClass = windowSizeClass.widthSizeClass,
                            onLogsClick = { navController.navigate("logs") }
                        )
                    }
                    composable("about") {
                        AboutScreen(
                            onBackClick = { navController.popBackStack() },
                            onLogsClick = { navController.navigate("logs") }
                        )
                    }
                    composable("logs") {
                        LogsScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                viewModel.updateSharedUris(listOfNotNull(uri))
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                viewModel.updateSharedUris(uris ?: emptyList())
            }
        }
    }
}


