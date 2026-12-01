package com.sujanix.wallet.ui.screens.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sujanix.wallet.data.model.OtpPurpose
import com.sujanix.wallet.data.model.RegistrationDraft
import com.sujanix.wallet.data.repository.AuthRepository
import kotlinx.serialization.json.Json

class RegistrationViewModel(
    private val auth: AuthRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {

    // The draft is kept in SavedStateHandle so it survives the OS killing the app
    // while the camera / photo picker is open (common on low-memory phones).
    var draft by mutableStateOf(
        saved.get<String>(KEY_DRAFT)?.let { runCatching { Json.decodeFromString<RegistrationDraft>(it) }.getOrNull() }
            ?: RegistrationDraft(),
    )
        private set
    var errors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var sendError by mutableStateOf<String?>(null)
        private set

    val otp = OtpController(viewModelScope, auth, OtpPurpose.REGISTER)

    val divisions = listOf(
        "Mysuru – North", "Mysuru – South", "Mysuru – East", "Mysuru – West",
        "Mandya – Central", "Chamarajanagar", "Hassan – Urban", "Kodagu – Madikeri",
    )

    fun update(transform: RegistrationDraft.() -> RegistrationDraft) {
        val before = draft
        draft = draft.transform()
        saved[KEY_DRAFT] = Json.encodeToString(draft)
        // Clear errors for fields that changed.
        if (errors.isNotEmpty()) {
            val changed = buildSet {
                if (before.fullName != draft.fullName) add(F_NAME)
                if (before.mobile != draft.mobile) add(F_MOBILE)
                if (before.email != draft.email) add(F_EMAIL)
                if (before.dob != draft.dob) add(F_DOB)
                if (before.aadhaar != draft.aadhaar) add(F_AADHAAR)
                if (before.pan != draft.pan) add(F_PAN)
                if (before.division != draft.division) add(F_DIVISION)
                if (before.address != draft.address) add(F_ADDRESS)
                if (before.aadhaarDocUri != draft.aadhaarDocUri || before.hasSelfie != draft.hasSelfie) add(F_DOCS)
                if (before.consent != draft.consent) add(F_CONSENT)
            }
            errors = errors - changed
        }
    }

    fun validateDetails(): Boolean {
        val e = buildMap {
            Validators.name(draft.fullName)?.let { put(F_NAME, it) }
            Validators.mobile(draft.mobile)?.let { put(F_MOBILE, it) }
            Validators.email(draft.email)?.let { put(F_EMAIL, it) }
            Validators.dob(draft.dob)?.let { put(F_DOB, it) }
        }
        errors = e
        return e.isEmpty()
    }

    fun validateKyc(): Boolean {
        val e = buildMap {
            Validators.aadhaar(draft.aadhaar)?.let { put(F_AADHAAR, it) }
            Validators.pan(draft.pan)?.let { put(F_PAN, it) }
            if (draft.division.isEmpty()) put(F_DIVISION, "Select your service division")
            Validators.address(draft.address)?.let { put(F_ADDRESS, it) }
            when {
                draft.aadhaarDocUri == null && !draft.hasSelfie -> put(F_DOCS, "Upload your Aadhaar and take a selfie")
                draft.aadhaarDocUri == null -> put(F_DOCS, "Upload a photo of your Aadhaar card")
                !draft.hasSelfie -> put(F_DOCS, "Take a selfie to complete eKYC")
            }
            if (!draft.consent) put(F_CONSENT, "Consent is required for agent onboarding")
        }
        errors = e
        return e.isEmpty()
    }

    fun sendOtp(onSent: () -> Unit) {
        sendError = null
        otp.send(draft.mobile, onSent = onSent, onError = { sendError = it })
    }

    /** After process death the OTP session is gone; send a fresh code. */
    fun ensureOtpSession() {
        if (otp.mobile.isEmpty() && draft.mobile.length == 10) otp.send(draft.mobile)
    }

    fun verifyAndRegister(onRegistered: () -> Unit) {
        otp.verify {
            auth.registerAgent(draft).map { }.onSuccess { onRegistered() }
        }
    }

    companion object {
        private const val KEY_DRAFT = "registration_draft"
        const val F_NAME = "name"
        const val F_MOBILE = "mobile"
        const val F_EMAIL = "email"
        const val F_DOB = "dob"
        const val F_AADHAAR = "aadhaar"
        const val F_PAN = "pan"
        const val F_DIVISION = "division"
        const val F_ADDRESS = "address"
        const val F_DOCS = "docs"
        const val F_CONSENT = "consent"
    }
}
