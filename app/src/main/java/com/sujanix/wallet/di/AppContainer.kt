package com.sujanix.wallet.di

import android.content.Context
import com.sujanix.wallet.BuildConfig
import com.sujanix.wallet.data.local.LocalStore
import com.sujanix.wallet.data.model.OtpSession
import com.sujanix.wallet.data.payzark.PayzarkBackend
import com.sujanix.wallet.data.mock.MockPaySprintBackend
import com.sujanix.wallet.data.repository.AuthRepository
import com.sujanix.wallet.data.repository.BillRepository
import com.sujanix.wallet.data.repository.WalletRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Manual dependency container. Swap the backend for the PaySprint/BBPS API implementation
 * once the API layer is available; the UI only sees the repository interfaces.
 */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** True when running fully offline on the in-app mock (shows mock-only hints). */
    val demoMode: Boolean = BuildConfig.USE_MOCK_BACKEND

    val session = SessionManager()

    private val store = LocalStore(context.applicationContext)

    private val backend: Any = if (BuildConfig.USE_MOCK_BACKEND) {
        MockPaySprintBackend(store, appScope, demoMode = true)
    } else {
        PayzarkBackend(store, appScope, session, BuildConfig.PAYZARK_BASE_URL, debugLogging = BuildConfig.DEBUG)
    }

    val authRepository: AuthRepository = backend as AuthRepository
    val walletRepository: WalletRepository = backend as WalletRepository
    val billRepository: BillRepository = backend as BillRepository
}

/** Tracks whether the agent has unlocked the app with MPIN/biometrics in this process. */
class SessionManager {
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked
    fun unlock() { _unlocked.value = true }
    fun lock() { _unlocked.value = false }

    /** OTP already sent by an expired-session check, handed to the re-auth screen. */
    @Volatile var pendingOtp: OtpSession? = null
}
