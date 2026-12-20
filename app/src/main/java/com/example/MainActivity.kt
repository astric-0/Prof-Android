package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppPreferencesStore
import com.example.data.ProfRepository
import com.example.data.ProfThemeMode
import com.example.firebase.configureAppCheck
import com.example.overlay.OverlayPermissionHelper
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ProfWorkspaceScreen
import com.example.ui.theme.ProfTheme
import com.example.viewmodel.ProfViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var launchSessionId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent BEFORE any UI or ViewModels.
        configureAppCheck(this, intent)

        // Capture deep-link session ID if launched from the floating mini chat window
        launchSessionId.value = intent?.getStringExtra(OverlayPermissionHelper.EXTRA_SESSION_ID)

        // STEP 2: Enable true fullscreen edge-to-edge display including punch-hole/cutout area.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            ProfAppRoot(
                pendingSessionId = launchSessionId.value,
                onSessionConsumed = { launchSessionId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(OverlayPermissionHelper.EXTRA_SESSION_ID)?.let { sid ->
            launchSessionId.value = sid
        }
    }
}

@Composable
private fun ProfAppRoot(
    pendingSessionId: String?,
    onSessionConsumed: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        ProfTheme(themeMode = ProfThemeMode.DARK) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = currentUser!!.uid
        val userEmail = currentUser?.email
        val context = LocalContext.current.applicationContext

        key(uid) {
            val viewModel: ProfViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        ProfViewModel(
                            repository = ProfRepository(context),
                            localPrefsStore = AppPreferencesStore(context)
                        )
                    }
                }
            )
            LaunchedEffect(pendingSessionId) {
                if (!pendingSessionId.isNullOrBlank()) {
                    viewModel.selectSession(pendingSessionId)
                    onSessionConsumed()
                }
            }
            ProfWorkspaceScreen(
                viewModel = viewModel,
                userEmail = userEmail
            )
        }
    }
}
