package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.GlassGoogleSignInPopup
import com.example.auth.NomiSplashScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.resolveAccountDisplayName
import com.example.auth.signOut
import com.example.ui.ChatViewModel
import com.example.ui.HomeScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            NomiAskRootApp()
        }
    }
}

@Composable
private fun NomiAskRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ChatViewModel = viewModel()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val accentOption by viewModel.accentOption.collectAsState()
    val accountName by viewModel.accountName.collectAsState()
    val preferredLanguage by viewModel.preferredLanguage.collectAsState()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSplash by remember { mutableStateOf(true) }
    var showSignInPopup by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { user ->
                    currentUser = user ?: Firebase.auth.currentUser
                },
                onUnauthenticated = { /* Popup opens automatically after splash fades */ }
            )
        }
        delay(1800L)
        showSplash = false
        if (Firebase.auth.currentUser == null) {
            showSignInPopup = true
        }
    }

    LaunchedEffect(currentUser?.uid, currentUser?.displayName, currentUser?.email) {
        val active = currentUser
        viewModel.syncAuthSession(active)
        active?.let { user ->
            showSignInPopup = false
            val resolvedName = resolveAccountDisplayName(user, accountName)
            viewModel.syncGoogleAccountName(resolvedName)
        }
    }

    MyApplicationTheme(
        darkTheme = isDarkTheme,
        accentOption = accentOption
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val activeUser = currentUser

            // Main chat screen is always ready underneath so dismissing the popup with ✕ jumps right into chat
            HomeScreen(
                viewModel = viewModel,
                signedInEmail = activeUser?.email,
                isSignedIn = activeUser != null,
                onSignInClick = { showSignInPopup = true },
                onSignOutClick = {
                    viewModel.stopFirestoreListeners()
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = {
                            currentUser = null
                            viewModel.clearAccountName()
                            showSignInPopup = true
                        }
                    )
                }
            )

            // Dismissible Glassmorphism Google Sign-In popup with top-right ✕ close button
            AnimatedVisibility(
                visible = !showSplash && showSignInPopup && activeUser == null,
                enter = fadeIn(tween(250)),
                exit = fadeOut(tween(200))
            ) {
                GlassGoogleSignInPopup(
                    displayName = "",
                    onAuthSuccess = { user ->
                        val signedInUser = user ?: Firebase.auth.currentUser
                        currentUser = signedInUser
                        showSignInPopup = false
                        signedInUser?.let {
                            viewModel.syncGoogleAccountName(
                                resolveAccountDisplayName(it, "")
                            )
                        }
                    },
                    onDismiss = { showSignInPopup = false }
                )
            }

            // Splash screen always renders first on launch
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(380))
            ) {
                NomiSplashScreen(preferredLanguage = preferredLanguage)
            }
        }
    }
}
