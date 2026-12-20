package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ProfRepository
import com.example.data.ProfThemeMode
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ProfWorkspaceScreen
import com.example.ui.theme.ProfTheme
import com.example.viewmodel.ProfViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent BEFORE any UI or ViewModels.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display for phones and tablets.
        enableEdgeToEdge()

        setContent {
            ProfAppRoot()
        }
    }
}

@Composable
private fun ProfAppRoot() {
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
                        ProfViewModel(repository = ProfRepository(context))
                    }
                }
            )
            ProfWorkspaceScreen(
                viewModel = viewModel,
                userEmail = userEmail
            )
        }
    }
}
