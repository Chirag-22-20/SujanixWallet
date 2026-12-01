package com.sujanix.wallet.di

import android.content.Context
import com.sujanix.wallet.data.local.LocalStore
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

    /** Shows the demo OTP on screen while running against the mock backend. */
    val demoMode: Boolean = true

    private val backend = MockPaySprintBackend(LocalStore(context.applicationContext), appScope, demoMode)

    val authRepository: AuthRepository = backend
    val walletRepository: WalletRepository = backend
    val billRepository: BillRepository = backend

    val session = SessionManager()
}

/** Tracks whether the agent has unlocked the app with MPIN/biometrics in this process. */
class SessionManager {
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked
    fun unlock() { _unlocked.value = true }
    fun lock() { _unlocked.value = false }
}
