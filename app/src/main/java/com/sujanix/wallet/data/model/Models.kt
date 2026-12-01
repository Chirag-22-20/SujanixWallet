package com.sujanix.wallet.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class AgentType(val label: String) {
    FIELD_COLLECTOR("Field collector"),
    RETAIL_OUTLET("Retail outlet"),
}

@Serializable
enum class KycStatus(val label: String) { SUBMITTED("KYC under review"), VERIFIED("KYC verified"), REJECTED("KYC rejected") }

@Serializable
data class AgentProfile(
    val fullName: String,
    val mobile: String,
    val email: String?,
    val dob: String,
    val agentType: AgentType,
    val aadhaarLast4: String,
    val pan: String,
    val division: String,
    val address: String,
    val virtualId: String,
    val registeredAt: Long,
    val kycStatus: KycStatus = KycStatus.SUBMITTED,
    /** Payzark wallet id (e.g. WALLDEMO0001). */
    val walletId: String? = null,
    /** UPI id agents can be paid on (e.g. PAYZARK.9999999999@icici). */
    val upiId: String? = null,
    /** Virtual bank account that credits the agent wallet. */
    val virtualAccountNo: String? = null,
) {
    val firstName: String get() = fullName.trim().substringBefore(' ')
    val initials: String
        get() {
            val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                parts.isEmpty() -> "A"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts.first().first()}${parts.last().first()}".uppercase()
            }
        }
    val maskedMobile: String
        get() = if (mobile.length == 10) "+91 ${mobile.take(5)} •••${mobile.takeLast(2)}" else mobile
    val formattedMobile: String
        get() = if (mobile.length == 10) "+91 ${mobile.take(5)} ${mobile.takeLast(5)}" else mobile
}

/** Everything the agent fills in across the three registration steps. */
@Serializable
data class RegistrationDraft(
    val fullName: String = "",
    val mobile: String = "",
    val email: String = "",
    val dob: String = "",
    val agentType: AgentType = AgentType.FIELD_COLLECTOR,
    val aadhaar: String = "",
    val pan: String = "",
    val division: String = "",
    val address: String = "",
    val aadhaarDocUri: String? = null,
    val hasSelfie: Boolean = false,
    val consent: Boolean = false,
)

data class Biller(
    val id: String,
    val name: String,
    val shortName: String,
    val region: String,
    val consumerIdLabel: String,
    val consumerIdHint: String,
    val minLength: Int,
    val maxLength: Int,
)

data class Bill(
    val billerId: String,
    val billerName: String,
    val consumerId: String,
    val consumerName: String,
    val billNumber: String,
    /** Not returned by Payzark yet; null hides the row. */
    val billDate: Long?,
    val dueDate: Long,
    val billPeriod: String?,
    val unitsConsumed: Int?,
    val amountPaise: Long,
    val fetchRef: String?,
    /** Set when this bill number already has a successful/pending payment (duplicate guard). */
    val existingPayment: BillCollection? = null,
)

@Serializable
enum class CollectionStatus { SUCCESS, PENDING, FAILED }

@Serializable
data class BillCollection(
    val id: String,
    val txnRef: String,
    val bbpsRef: String?,
    val consumerName: String,
    val consumerId: String,
    val billerName: String,
    val billNumber: String,
    val amountPaise: Long,
    val status: CollectionStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val paymentMode: String = "Cash",
    val agentVirtualId: String,
    val receiptSent: Boolean = false,
    val failureReason: String? = null,
    val utr: String? = null,
    val bankRefNo: String? = null,
    val billerId: String? = null,
    val dueDate: Long? = null,
)

@Serializable
enum class LedgerType { CREDIT, DEBIT, REVERSAL }

@Serializable
data class LedgerEntry(
    val id: String,
    val ref: String,
    val type: LedgerType,
    val title: String,
    val subtitle: String,
    val amountPaise: Long,
    val balanceAfterPaise: Long,
    val createdAt: Long,
)

data class WalletSnapshot(
    val agentBalancePaise: Long = 0,
    val bbpsWalletActive: Boolean = true,
    val bbpsWalletHealthy: Boolean = true,
    val updatedAt: Long = 0,
    val lowBalanceThresholdPaise: Long = 500_00,
)

data class WalletCheck(
    val agentBalancePaise: Long,
    val requiredPaise: Long,
    val agentOk: Boolean,
    val bbpsOk: Boolean,
) {
    val passed: Boolean get() = agentOk && bbpsOk
    val agentShortfallPaise: Long get() = (requiredPaise - agentBalancePaise).coerceAtLeast(0)
}

enum class FundingSource(val title: String, val subtitle: String) {
    MASTER_WALLET("Sujanix master wallet", "Instant allocation from your parent account"),
    UPI("UPI / Net banking", "Pay via PaySprint secure gateway"),
}

/** Registration verifies the number with the /sms endpoints; login uses /agent/agentlogin + verifylogin. */
enum class OtpPurpose { REGISTER, LOGIN }

/** Result of checking the server session after a local MPIN / fingerprint unlock. */
sealed interface SessionCheck {
    data object Valid : SessionCheck
    /** The token expired: an OTP has been sent to [session].mobile and must be verified. */
    data class NeedsOtp(val session: OtpSession) : SessionCheck
    data class Failed(val message: String) : SessionCheck
}

/** Bill fetch found nothing to pay. */
class NoDuesException(message: String) : Exception(message)

data class OtpSession(val mobile: String, val demoOtp: String?, val resendAfterSeconds: Int = 30)

sealed interface MpinResult {
    data object Success : MpinResult
    data class Invalid(val attemptsLeft: Int) : MpinResult
    data class Locked(val untilMillis: Long) : MpinResult
}
