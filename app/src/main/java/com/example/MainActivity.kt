package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.SurvivalRepository
import com.example.data.attemptAutoSignIn
import com.example.ui.AuthScreen
import com.example.ui.ZipGameScreen
import com.example.ui.ZipHomeScreen
import com.example.ui.ZipScreen
import com.example.ui.ZipViewModel
import com.example.ui.theme.TimberlineTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TimberlineTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) isGuestMode = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = CredentialManager.create(context),
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    isGuestMode = false
                },
                onUnauthenticated = { },
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null && !isGuestMode) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                isGuestMode = false
            },
            onContinueAsGuest = { isGuestMode = true }
        )
    } else {
        val isGuest = user == null
        val uid = user?.uid ?: "local_guest"
        val displayName = user?.displayName ?: if (isGuest) "Guest" else "Player"
        key(uid) {
            val viewModel: ZipViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val repo = if (isGuest) {
                            null
                        } else {
                            val databaseId = app.getString(R.string.firestore_database_id)
                            SurvivalRepository(FirebaseFirestore.getInstance(databaseId))
                        }
                        ZipViewModel(
                            repository = repo,
                            currentUserId = uid,
                            defaultDisplayName = displayName,
                            isGuestMode = isGuest
                        )
                    }
                }
            )
            val uiState by viewModel.ui.collectAsStateWithLifecycle()
            when (uiState.screen) {
                ZipScreen.HOME -> ZipHomeScreen(
                    viewModel = viewModel,
                    onSignedOut = {
                        currentUser = null
                        isGuestMode = false
                    }
                )
                ZipScreen.PLAY -> ZipGameScreen(viewModel = viewModel)
            }
        }
    }
}
