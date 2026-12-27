package com.au.launcher

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.au.launcher.utils.Constants
import kotlinx.coroutines.flow.first
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.au.launcher.ui.screens.HomeScreen
import com.au.launcher.ui.screens.ImportScreen
import com.au.launcher.ui.screens.SettingsScreen
import com.au.launcher.ui.screens.UploadScreen
import com.au.launcher.ui.theme.AULauncherTheme
import com.au.launcher.utils.SoundHelper
import com.au.launcher.viewmodel.GameViewModel
import com.au.launcher.viewmodel.SettingsViewModel

class MainActivity : AppCompatActivity() {
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // Permission granted
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundHelper.init(this)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        enableEdgeToEdge()
        setContent {
            AULauncherTheme {
                AppNavigation()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        SoundHelper.release()
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val settingsViewModel: SettingsViewModel = viewModel()
    val gameViewModel: GameViewModel = viewModel()

    LaunchedEffect(gameViewModel, settingsViewModel) {
        settingsViewModel.isRegionDetected.first { it }
        gameViewModel.regionReady(Constants.isChinaRegion)
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        LauncherBackground(settingsViewModel)
        NavHost(navController = navController, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    viewModel = gameViewModel,
                    settingsViewModel = settingsViewModel,
                    onNavigateToSettings = { navController.navigate("settings") },
                    onNavigateToUpload = { navController.navigate("upload") },
                    onNavigateToImport = { navController.navigate("import") }
                )
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("upload") {
                UploadScreen(onBack = { navController.popBackStack() })
            }
            composable("import") {
                ImportScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun LauncherBackground(settings: SettingsViewModel) {
    val uri by settings.bgImageUri.collectAsStateWithLifecycle()
    if (uri == null) return
    val blur by settings.bgBlur.collectAsStateWithLifecycle()
    val opacity by settings.bgOpacity.collectAsStateWithLifecycle()
    val mask by settings.maskColor.collectAsStateWithLifecycle()
    AsyncImage(
        model = uri, contentDescription = null,
        modifier = Modifier.fillMaxSize().blur(blur.dp), contentScale = ContentScale.Crop
    )
    Box(Modifier.fillMaxSize().background(Color(mask).copy(alpha = 1f - opacity)))
}
