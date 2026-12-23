package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AaiyraViewModel
import com.example.ui.AaiyraVoiceScreen
import com.example.ui.theme.AaiyraTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AaiyraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch Intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge display for obsidian velvet voice surface.
        enableEdgeToEdge()

        setContent {
            AaiyraTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val runtimeState by viewModel.runtimeState.collectAsStateWithLifecycle()
                val permissions by viewModel.permissions.collectAsStateWithLifecycle()

                val multiPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.refreshPermissions()
                    viewModel.autoStartWakeGuardIfReady()
                }

                val singlePermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissions()
                    viewModel.autoStartWakeGuardIfReady()
                }

                // Refresh permissions on resume (e.g. after returning from battery settings)
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Start background wake-word guard smoothly once microphone permission is granted
                LaunchedEffect(Unit) {
                    viewModel.autoStartWakeGuardIfReady()
                }

                AaiyraVoiceScreen(
                    runtimeState = runtimeState,
                    permissions = permissions,
                    onOrbClick = {
                        viewModel.onOrbTapped {
                            singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onToggleBackgroundService = {
                        viewModel.onToggleBackgroundService {
                            singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onToggleMute = { viewModel.onToggleMute() },
                    onSelectVoice = { viewModel.onSelectVoice(it) },
                    onToggleWakeWord = { enabled ->
                        viewModel.onToggleWakeWordPreference(enabled) {
                            singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onSensitivityChange = { viewModel.onUpdateSensitivity(it) },
                    onRequestAllPermissions = {
                        val missing = viewModel.missingRuntimePermissions()
                        if (missing.isNotEmpty()) {
                            multiPermissionLauncher.launch(missing)
                        }
                    },
                    onRequestSinglePermission = { permission ->
                        singlePermissionLauncher.launch(permission)
                    },
                    onRequestBatteryUnrestricted = {
                        runCatching {
                            context.startActivity(viewModel.createBatteryOptimizationIntent())
                        }
                    },
                )
            }
        }
    }
}
