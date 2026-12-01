package com.sujanix.wallet.ui.screens.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sujanix.wallet.data.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shared OTP state machine: send, resend countdown, entry and verification. */
class OtpController(private val scope: CoroutineScope, private val auth: AuthRepository) {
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
            auth.sendOtp(mobile)
                .onSuccess { session ->
                    code = ""
                    demoOtp = session.demoOtp
                    startTimer(session.resendAfterSeconds)
                    onSent()
                }
                .onFailure { onError(it.message ?: "Could not send the code") }
            sending = false
        }
    }

    fun resend() {
        if (resendIn > 0) return
        send(mobile)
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
            val result = auth.verifyOtp(mobile, code).fold(onSuccess = { then() }, onFailure = { Result.failure(it) })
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
