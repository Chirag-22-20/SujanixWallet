package com.sujanix.wallet

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.sujanix.wallet.ui.components.LocalSnackbar
import com.sujanix.wallet.ui.navigation.AppNavHost
import com.sujanix.wallet.ui.navigation.Login
import com.sujanix.wallet.ui.navigation.Main
import com.sujanix.wallet.ui.navigation.SetMpin
import com.sujanix.wallet.ui.navigation.Welcome
import com.sujanix.wallet.ui.theme.SujanixTheme
import com.sujanix.wallet.ui.theme.SxColors

/** FragmentActivity (a ComponentActivity) so BiometricPrompt can attach. */
class MainActivity : FragmentActivity() {

    private val container by lazy { (application as SujanixApp).container }
    private var backgroundedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !container.authRepository.ready.value }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        setContent {
            SujanixTheme {
                val ready by container.authRepository.ready.collectAsState()
                val snackbar = remember { SnackbarHostState() }
                CompositionLocalProvider(LocalSnackbar provides snackbar) {
                    Box(Modifier.fillMaxSize()) {
                        if (ready) {
                            val start = remember { startDestination() }
                            AppNavHost(startDestination = start)
                        }
                        SnackbarHost(
                            hostState = snackbar,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(12.dp),
                                containerColor = SxColors.InkCard,
                                contentColor = androidx.compose.ui.graphics.Color.White,
                                actionColor = SxColors.Orange,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startDestination(): Any {
        val auth = container.authRepository
        return when {
            auth.agent.value == null -> Welcome
            !auth.hasMpin.value -> SetMpin(reset = false)
            container.session.unlocked.value -> Main
            else -> Login
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // Auto-lock after the app has been in the background for a while.
        if (backgroundedAt > 0 && SystemClock.elapsedRealtime() - backgroundedAt > AUTO_LOCK_MILLIS) {
            container.session.lock()
        }
        backgroundedAt = 0
    }

    private companion object {
        const val AUTO_LOCK_MILLIS = 3 * 60_000L
    }
}
