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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.NancyAiRouter
import com.example.ai.NancyVoiceEngine
import com.example.ai.configureAppCheck
import com.example.auth.AuthScreen
import com.example.data.LocalPreferences
import com.example.data.NanceRepository
import com.example.ui.screens.MainScaffold
import com.example.ui.theme.NanceGPTTheme
import com.example.viewmodel.NanceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check MUST run with launch intent before Compose UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NanceGPTTheme {
                NanceRootApp()
            }
        }
    }
}

@Composable
private fun NanceRootApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val authScope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        key(user.uid) {
            val vm: NanceViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        NanceViewModel(
                            repository = NanceRepository(db),
                            aiRouter = NancyAiRouter(),
                            voiceEngine = NancyVoiceEngine(app),
                            localPrefs = LocalPreferences(app),
                            currentUserId = user.uid,
                            displayName = user.displayName ?: "NanceGPT User",
                            userEmail = user.email,
                            photoUrl = user.photoUrl?.toString(),
                        )
                    }
                },
            )
            MainScaffold(
                viewModel = vm,
                authScope = authScope,
                onSignedOut = { currentUser = null },
            )
        }
    }
}
