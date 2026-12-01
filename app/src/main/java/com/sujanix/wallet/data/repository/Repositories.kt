package com.sujanix.wallet.data.repository

import com.sujanix.wallet.data.model.AgentProfile
import com.sujanix.wallet.data.model.Bill
import com.sujanix.wallet.data.model.BillCollection
import com.sujanix.wallet.data.model.Biller
import com.sujanix.wallet.data.model.FundingSource
import com.sujanix.wallet.data.model.LedgerEntry
import com.sujanix.wallet.data.model.MpinResult
import com.sujanix.wallet.data.model.OtpPurpose
import com.sujanix.wallet.data.model.OtpSession
import com.sujanix.wallet.data.model.RegistrationDraft
import com.sujanix.wallet.data.model.SessionCheck
import com.sujanix.wallet.data.model.WalletCheck
import com.sujanix.wallet.data.model.WalletSnapshot
import kotlinx.coroutines.flow.StateFlow

/*
 * Contracts the UI depends on. Today they are backed by MockPaySprintBackend;
 * the PaySprint / BBPS API implementation will plug in behind these same interfaces.
 */

interface AuthRepository {
    /** True once persisted state has been read from disk. */
    val ready: StateFlow<Boolean>
    val agent: StateFlow<AgentProfile?>
    val hasMpin: StateFlow<Boolean>
    val biometricEnabled: StateFlow<Boolean>

    suspend fun sendOtp(mobile: String, purpose: OtpPurpose): Result<OtpSession>
    suspend fun resendOtp(mobile: String, purpose: OtpPurpose): Result<OtpSession>

    /** For [OtpPurpose.LOGIN] a successful verify also signs this device in (token + profile). */
    suspend fun verifyOtp(mobile: String, otp: String, purpose: OtpPurpose): Result<Unit>

    /** Registers the agent with PaySprint: creates the Virtual ID and the agent wallet. */
    suspend fun registerAgent(draft: RegistrationDraft): Result<AgentProfile>

    suspend fun setMpin(mpin: String): Result<Unit>
    suspend fun verifyMpin(mpin: String): MpinResult
    suspend fun setBiometricEnabled(enabled: Boolean)

    /** Removes the agent from this device ("Not you?"). The PaySprint account is kept. */
    suspend fun signOutDevice()

    /**
     * Called after a local MPIN / fingerprint unlock: confirms the server token is still valid,
     * otherwise starts an OTP re-login.
     */
    suspend fun ensureSession(): SessionCheck
}

interface WalletRepository {
    val wallet: StateFlow<WalletSnapshot>
    val ledger: StateFlow<List<LedgerEntry>>

    suspend fun refresh(): Result<WalletSnapshot>
    suspend fun addFunds(amountPaise: Long, source: FundingSource): Result<LedgerEntry>
}

interface BillRepository {
    val billers: List<Biller>
    val collections: StateFlow<List<BillCollection>>

    suspend fun fetchBill(billerId: String, consumerId: String): Result<Bill>

    /** Checks the agent virtual wallet and the Sujanix BBPS wallet (workflow step 6). */
    suspend fun validateWallets(amountPaise: Long): WalletCheck

    /** Pays through BBPS. [idempotencyKey] prevents duplicate debits on retries. */
    suspend fun payBill(bill: Bill, idempotencyKey: String): Result<BillCollection>

    suspend fun refreshStatus(collectionId: String): Result<BillCollection>
    suspend fun markReceiptSent(collectionId: String)
}
