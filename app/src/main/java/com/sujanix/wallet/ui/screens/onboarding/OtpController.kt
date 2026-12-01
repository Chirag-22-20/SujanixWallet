package com.sujanix.wallet.ui.screens.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sujanix.wallet.data.model.OtpPurpose
import com.sujanix.wallet.data.model.OtpSession
import com.sujanix.wallet.data.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shared OTP state machine: send, resend countdown, entry and verification. */
class OtpController(
    private val scope: CoroutineScope,
    private val auth: AuthRepository,
    private val purpose: OtpPurpose,
) {
    var mobile by mutableStateOf("")
        private set
    var code by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var errorTick by mutableIntStateOf(0)
        private set
    var sending by mutableStateOf(false)
        private set
    var verifying by mutableStateOf(false)
        private set
    var resendIn by mutableIntStateOf(0)
        private set
    var demoOtp by mutableStateOf<String?>(null)
        private set

    private var timer: Job? = null

    fun send(mobile: String, onSent: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (sending) return
        this.mobile = mobile
        sending = true
        error = null
        scope.launch {
            auth.sendOtp(mobile, purpose)
                .onSuccess { session ->
                    startWith(session)
                    onSent()
                }
                .onFailure { onError(it.message ?: "Could not send the code") }
            sending = false
        }
    }

    /** Uses a code that was already sent elsewhere (e.g. by the expired-session check). */
    fun startWith(session: OtpSession) {
        mobile = session.mobile
        code = ""
        demoOtp = session.demoOtp
        startTimer(session.resendAfterSeconds)
    }

    fun resend() {
        if (resendIn > 0 || sending) return
        sending = true
        error = null
        scope.launch {
            auth.resendOtp(mobile, purpose)
                .onSuccess { startWith(it) }
                .onFailure {
                    error = it.message ?: "Could not resend the code"
                    errorTick++
                }
            sending = false
        }
    }

    fun input(digit: Char) {
        if (code.length >= LENGTH || verifying) return
        code += digit
        error = null
    }

    fun backspace() {
        if (verifying) return
        code = code.dropLast(1)
        error = null
    }

    fun setFromPaste(value: String) {
        code = value.filter(Char::isDigit).take(LENGTH)
    }

    val complete: Boolean get() = code.length == LENGTH

    /** Verifies the OTP, then runs [then] (e.g. account creation) while still showing progress. */
    fun verify(then: suspend () -> Result<Unit>) {
        if (!complete || verifying) return
        verifying = true
        error = null
        scope.launch {
            val result = auth.verifyOtp(mobile, code, purpose).fold(onSuccess = { then() }, onFailure = { Result.failure(it) })
            result.onFailure {
                error = it.message ?: "Verification failed"
                errorTick++
                code = ""
            }
            verifying = false
        }
    }

    private fun startTimer(seconds: Int) {
        timer?.cancel()
        resendIn = seconds
        timer = scope.launch {
            while (resendIn > 0) {
                delay(1000)
                resendIn--
            }
        }
    }

    companion object {
        const val LENGTH = 6
    }
}
