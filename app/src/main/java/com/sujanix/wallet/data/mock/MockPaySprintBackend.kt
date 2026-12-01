package com.sujanix.wallet.data.mock

import com.sujanix.wallet.data.local.LocalStore
import com.sujanix.wallet.data.local.PersistedState
import com.sujanix.wallet.data.model.AgentProfile
import com.sujanix.wallet.data.model.Bill
import com.sujanix.wallet.data.model.BillCollection
import com.sujanix.wallet.data.model.Biller
import com.sujanix.wallet.data.model.CollectionStatus
import com.sujanix.wallet.data.model.FundingSource
import com.sujanix.wallet.data.model.KycStatus
import com.sujanix.wallet.data.model.LedgerEntry
import com.sujanix.wallet.data.model.LedgerType
import com.sujanix.wallet.data.model.MpinResult
import com.sujanix.wallet.data.model.NoDuesException
import com.sujanix.wallet.data.model.OtpPurpose
import com.sujanix.wallet.data.model.SessionCheck
import com.sujanix.wallet.data.model.OtpSession
import com.sujanix.wallet.data.model.RegistrationDraft
import com.sujanix.wallet.data.model.WalletCheck
import com.sujanix.wallet.data.model.WalletSnapshot
import com.sujanix.wallet.data.repository.AuthRepository
import com.sujanix.wallet.data.repository.BillRepository
import com.sujanix.wallet.data.repository.WalletRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.abs

/**
 * In-app stand-in for the PaySprint wallet/agent APIs and the BBPS bill APIs.
 * State is persisted so balances, collections and the MPIN survive restarts.
 *
 * Demo consumer IDs (any biller):
 *  - ending in "000"  -> no outstanding dues
 *  - starting "9999"  -> biller temporarily unavailable
 *  - ending in "7"    -> BBPS confirmation pending (resolves on "Check status")
 *  - ending in "13"   -> BBPS declines; agent wallet is auto-reversed
 */
class MockPaySprintBackend(
    private val store: LocalStore,
    private val scope: CoroutineScope,
    private val demoMode: Boolean,
) : AuthRepository, WalletRepository, BillRepository {

    private val mutex = Mutex()
    private val random = SecureRandom()
    private val state = MutableStateFlow(PersistedState())
    private val pendingOtps = mutableMapOf<String, String>()
    private val paidKeys = mutableMapOf<String, String>() // idempotencyKey -> collectionId

    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready

    init {
        scope.launch {
            state.value = store.load()
            _ready.value = true
        }
    }

    private fun <T> derive(f: (PersistedState) -> T): StateFlow<T> =
        state.map(f).stateIn(scope, SharingStarted.Eagerly, f(state.value))

    private suspend fun mutate(block: (PersistedState) -> PersistedState): PersistedState =
        mutex.withLock {
            val next = block(state.value)
            state.value = next
            store.save(next)
            next
        }

    private suspend fun network(min: Long = 450, max: Long = 1100) =
        delay(min + random.nextInt((max - min).toInt()).toLong())

    // ---------------------------------------------------------------- Auth

    override val agent: StateFlow<AgentProfile?> = derive { if (it.deviceBound) it.agent else null }
    override val hasMpin: StateFlow<Boolean> = derive { it.mpinHash != null }
    override val biometricEnabled: StateFlow<Boolean> = derive { it.biometricEnabled }

    override suspend fun sendOtp(mobile: String, purpose: OtpPurpose): Result<OtpSession> {
        if (purpose == OtpPurpose.LOGIN) {
            lookupAgent(mobile).onFailure { return Result.failure(it) }
        }
        network()
        val otp = (100000 + random.nextInt(900000)).toString()
        pendingOtps[mobile] = otp
        return Result.success(OtpSession(mobile, if (demoMode) otp else null))
    }

    override suspend fun resendOtp(mobile: String, purpose: OtpPurpose): Result<OtpSession> = sendOtp(mobile, purpose)

    override suspend fun ensureSession(): SessionCheck = SessionCheck.Valid

    override suspend fun verifyOtp(mobile: String, otp: String, purpose: OtpPurpose): Result<Unit> {
        val result = verifyCode(mobile, otp)
        if (result.isSuccess && purpose == OtpPurpose.LOGIN) return bindDevice(mobile).map { }
        return result
    }

    private suspend fun verifyCode(mobile: String, otp: String): Result<Unit> {
        network()
        val expected = pendingOtps[mobile]
            ?: return Result.failure(IllegalStateException("Code expired. Tap resend to get a new one."))
        return if (expected == otp) {
            pendingOtps.remove(mobile)
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Incorrect code. Please check and try again."))
        }
    }

    override suspend fun registerAgent(draft: RegistrationDraft): Result<AgentProfile> {
        network(900, 1600)
        val virtualId = "SJX-AG-" + (100 + random.nextInt(900_000)).toString().padStart(6, '0')
        val profile = AgentProfile(
            fullName = draft.fullName.trim().replace(Regex("\\s+"), " "),
            mobile = draft.mobile,
            email = draft.email.trim().ifEmpty { null },
            dob = draft.dob,
            agentType = draft.agentType,
            aadhaarLast4 = draft.aadhaar.takeLast(4),
            pan = draft.pan.uppercase(),
            division = draft.division,
            address = draft.address.trim(),
            virtualId = virtualId,
            registeredAt = System.currentTimeMillis(),
            kycStatus = KycStatus.SUBMITTED,
        )
        mutate {
            PersistedState(
                agent = profile,
                deviceBound = true,
                agentBalancePaise = 0,
                bbpsBalancePaise = 2_50_000_00,
                walletUpdatedAt = System.currentTimeMillis(),
            )
        }
        paidKeys.clear()
        return Result.success(profile)
    }

    override suspend fun setMpin(mpin: String): Result<Unit> {
        delay(400)
        val salt = UUID.randomUUID().toString()
        mutate { it.copy(mpinSalt = salt, mpinHash = hash(salt, mpin), failedMpinAttempts = 0, mpinLockedUntil = 0) }
        return Result.success(Unit)
    }

    override suspend fun verifyMpin(mpin: String): MpinResult {
        delay(350)
        val s = state.value
        val now = System.currentTimeMillis()
        if (s.mpinLockedUntil > now) return MpinResult.Locked(s.mpinLockedUntil)
        val ok = s.mpinHash != null && s.mpinSalt != null && hash(s.mpinSalt, mpin) == s.mpinHash
        if (ok) {
            if (s.failedMpinAttempts != 0) mutate { it.copy(failedMpinAttempts = 0, mpinLockedUntil = 0) }
            return MpinResult.Success
        }
        val attempts = s.failedMpinAttempts + 1
        return if (attempts >= MAX_MPIN_ATTEMPTS) {
            val until = now + MPIN_LOCK_MILLIS
            mutate { it.copy(failedMpinAttempts = 0, mpinLockedUntil = until) }
            MpinResult.Locked(until)
        } else {
            mutate { it.copy(failedMpinAttempts = attempts) }
            MpinResult.Invalid(MAX_MPIN_ATTEMPTS - attempts)
        }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        mutate { it.copy(biometricEnabled = enabled) }
    }

    override suspend fun signOutDevice() {
        mutate {
            it.copy(
                deviceBound = false,
                mpinHash = null,
                mpinSalt = null,
                biometricEnabled = false,
                failedMpinAttempts = 0,
                mpinLockedUntil = 0,
            )
        }
        paidKeys.clear()
    }

    private suspend fun lookupAgent(mobile: String): Result<String> {
        network()
        val existing = state.value.agent
        return if (existing != null && existing.mobile == mobile) {
            Result.success(existing.fullName)
        } else {
            Result.failure(IllegalArgumentException("No agent account is registered with +91 $mobile. Register as an agent instead."))
        }
    }

    private suspend fun bindDevice(mobile: String): Result<AgentProfile> {
        network()
        val existing = state.value.agent
        if (existing == null || existing.mobile != mobile) {
            return Result.failure(IllegalStateException("Account not found"))
        }
        mutate { it.copy(deviceBound = true, walletUpdatedAt = System.currentTimeMillis()) }
        return Result.success(existing)
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    // ---------------------------------------------------------------- Wallet

    override val wallet: StateFlow<WalletSnapshot> = derive {
        WalletSnapshot(
            agentBalancePaise = it.agentBalancePaise,
            bbpsWalletActive = it.agent != null,
            bbpsWalletHealthy = it.bbpsBalancePaise >= BBPS_MIN_PAISE,
            updatedAt = it.walletUpdatedAt,
        )
    }
    override val ledger: StateFlow<List<LedgerEntry>> = derive { it.ledger }

    override suspend fun refresh(): Result<WalletSnapshot> {
        network(300, 700)
        mutate { it.copy(walletUpdatedAt = System.currentTimeMillis()) }
        return Result.success(wallet.value)
    }

    override suspend fun addFunds(amountPaise: Long, source: FundingSource): Result<LedgerEntry> {
        network(900, 1500)
        if (amountPaise < MIN_TOPUP_PAISE) return Result.failure(IllegalArgumentException("Minimum top-up is ₹100"))
        if (amountPaise > MAX_TOPUP_PAISE) return Result.failure(IllegalArgumentException("Maximum top-up is ₹2,00,000"))
        val now = System.currentTimeMillis()
        val entry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            ref = newTxnRef("TOP"),
            type = LedgerType.CREDIT,
            title = "Wallet top-up",
            subtitle = source.title,
            amountPaise = amountPaise,
            balanceAfterPaise = 0,
            createdAt = now,
        )
        val next = mutate {
            val balance = it.agentBalancePaise + amountPaise
            it.copy(
                agentBalancePaise = balance,
                ledger = listOf(entry.copy(balanceAfterPaise = balance)) + it.ledger,
                walletUpdatedAt = now,
            )
        }
        return Result.success(next.ledger.first())
    }

    // ---------------------------------------------------------------- Bills

    override val billers: List<Biller> = listOf(
        Biller("CESC", "Chamundeshwari Electricity Supply Corp.", "CESC Mysuru", "Karnataka", "Account ID", "e.g. 4512300871", 7, 12),
        Biller("BESCOM", "Bangalore Electricity Supply Co.", "BESCOM", "Karnataka", "Account ID / RR No.", "e.g. 9842016733", 7, 12),
        Biller("MESCOM", "Mangalore Electricity Supply Co.", "MESCOM", "Karnataka", "Account ID", "e.g. 2210045619", 7, 12),
        Biller("HESCOM", "Hubli Electricity Supply Co.", "HESCOM", "Karnataka", "Account ID", "e.g. 7300188425", 7, 12),
        Biller("GESCOM", "Gulbarga Electricity Supply Co.", "GESCOM", "Karnataka", "Account ID", "e.g. 6631027740", 7, 12),
    )

    override val collections: StateFlow<List<BillCollection>> = derive { it.collections }

    override suspend fun fetchBill(billerId: String, consumerId: String): Result<Bill> {
        network(800, 1500)
        val biller = billers.firstOrNull { it.id == billerId }
            ?: return Result.failure(IllegalArgumentException("Select an electricity board"))
        val id = consumerId.trim()
        if (id.length !in biller.minLength..biller.maxLength) {
            return Result.failure(IllegalArgumentException("${biller.consumerIdLabel} must be ${biller.minLength}–${biller.maxLength} digits"))
        }
        if (id.startsWith("9999")) {
            return Result.failure(IllegalStateException("${biller.shortName} is not responding right now. Please retry in a few minutes."))
        }
        if (id.endsWith("000")) {
            return Result.failure(NoDuesException("No outstanding dues for this consumer."))
        }
        val seed = abs(("$billerId|$id").hashCode().toLong())
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val billDate = today.minusDays(4 + seed % 10)
        val dueDate = billDate.plusDays(15)
        val units = 60 + (seed % 420).toInt()
        val amountRupees = (units * 7.4 + 95 + seed % 90).toLong()
        val billNumber = biller.id.take(3) + billDate.format(DateTimeFormatter.ofPattern("yyMM")) + id.takeLast(6).padStart(6, '0')
        val month = billDate.minusMonths(1).format(DateTimeFormatter.ofPattern("MMM yyyy"))
        val existing = state.value.collections.firstOrNull {
            it.billNumber == billNumber && it.status != CollectionStatus.FAILED
        }
        return Result.success(
            Bill(
                billerId = biller.id,
                billerName = biller.name,
                consumerId = id,
                consumerName = NAMES[(seed % NAMES.size).toInt()],
                billNumber = billNumber,
                billDate = billDate.atStartOfDay(zone).toInstant().toEpochMilli(),
                dueDate = dueDate.atStartOfDay(zone).toInstant().toEpochMilli(),
                billPeriod = month,
                unitsConsumed = units,
                amountPaise = amountRupees * 100,
                fetchRef = newTxnRef("BF"),
                existingPayment = existing,
            ),
        )
    }

    override suspend fun validateWallets(amountPaise: Long): WalletCheck {
        network(500, 900)
        val s = state.value
        return WalletCheck(
            agentBalancePaise = s.agentBalancePaise,
            requiredPaise = amountPaise,
            agentOk = s.agentBalancePaise >= amountPaise,
            bbpsOk = s.bbpsBalancePaise >= amountPaise,
        )
    }

    override suspend fun payBill(bill: Bill, idempotencyKey: String): Result<BillCollection> {
        paidKeys[idempotencyKey]?.let { existingId ->
            state.value.collections.firstOrNull { it.id == existingId }?.let { return Result.success(it) }
        }
        val agent = state.value.agent ?: return Result.failure(IllegalStateException("Session expired"))
        // Business rule 4: no duplicate bill payments.
        state.value.collections
            .firstOrNull { it.billNumber == bill.billNumber && it.status != CollectionStatus.FAILED }
            ?.let { return Result.failure(IllegalStateException("This bill is already paid (${it.txnRef}).")) }
        // Business rules 1 & 2: both wallets must hold enough balance.
        val s0 = state.value
        if (s0.agentBalancePaise < bill.amountPaise) {
            return Result.failure(IllegalStateException("Insufficient agent wallet balance"))
        }
        if (s0.bbpsBalancePaise < bill.amountPaise) {
            return Result.failure(IllegalStateException("Sujanix BBPS wallet is low. Contact operations."))
        }

        network(1400, 2200)
        val now = System.currentTimeMillis()
        val outcome = when {
            bill.consumerId.endsWith("13") -> CollectionStatus.FAILED
            bill.consumerId.endsWith("7") -> CollectionStatus.PENDING
            else -> CollectionStatus.SUCCESS
        }
        val collection = BillCollection(
            id = UUID.randomUUID().toString(),
            txnRef = newTxnRef("SJX"),
            bbpsRef = if (outcome == CollectionStatus.SUCCESS) newBbpsRef() else null,
            consumerName = bill.consumerName,
            consumerId = bill.consumerId,
            billerName = bill.billerName,
            billNumber = bill.billNumber,
            amountPaise = bill.amountPaise,
            status = outcome,
            createdAt = now,
            updatedAt = now,
            agentVirtualId = agent.virtualId,
            failureReason = if (outcome == CollectionStatus.FAILED) {
                "Declined by the biller (BBPS code 301). The amount was reversed to your wallet."
            } else {
                null
            },
        )
        mutate { s ->
            val afterDebit = s.agentBalancePaise - bill.amountPaise
            val debit = LedgerEntry(
                id = UUID.randomUUID().toString(), ref = collection.txnRef, type = LedgerType.DEBIT,
                title = "Bill payment · ${bill.consumerName}", subtitle = "CAN ${bill.consumerId}",
                amountPaise = bill.amountPaise, balanceAfterPaise = afterDebit, createdAt = now,
            )
            if (outcome == CollectionStatus.FAILED) {
                // Business rule 5: failed transactions are reversed and balances adjusted.
                val reversal = LedgerEntry(
                    id = UUID.randomUUID().toString(), ref = collection.txnRef, type = LedgerType.REVERSAL,
                    title = "Reversal · ${bill.consumerName}", subtitle = "BBPS declined payment",
                    amountPaise = bill.amountPaise, balanceAfterPaise = s.agentBalancePaise, createdAt = now + 1,
                )
                s.copy(
                    collections = listOf(collection) + s.collections,
                    ledger = listOf(reversal, debit) + s.ledger,
                    walletUpdatedAt = now,
                )
            } else {
                s.copy(
                    agentBalancePaise = afterDebit,
                    bbpsBalancePaise = s.bbpsBalancePaise - bill.amountPaise,
                    collections = listOf(collection) + s.collections,
                    ledger = listOf(debit) + s.ledger,
                    walletUpdatedAt = now,
                )
            }
        }
        paidKeys[idempotencyKey] = collection.id
        return Result.success(collection)
    }

    override suspend fun refreshStatus(collectionId: String): Result<BillCollection> {
        network(900, 1500)
        val current = state.value.collections.firstOrNull { it.id == collectionId }
            ?: return Result.failure(IllegalArgumentException("Transaction not found"))
        if (current.status != CollectionStatus.PENDING) return Result.success(current)
        val updated = current.copy(
            status = CollectionStatus.SUCCESS,
            bbpsRef = newBbpsRef(),
            updatedAt = System.currentTimeMillis(),
        )
        mutate { s -> s.copy(collections = s.collections.map { if (it.id == collectionId) updated else it }) }
        return Result.success(updated)
    }

    override suspend fun markReceiptSent(collectionId: String) {
        mutate { s ->
            s.copy(collections = s.collections.map { if (it.id == collectionId) it.copy(receiptSent = true) else it })
        }
    }

    // ---------------------------------------------------------------- Helpers

    private fun newTxnRef(prefix: String): String {
        val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"))
        return prefix + ts + (1000 + random.nextInt(9000))
    }

    private fun newBbpsRef(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789"
        return "CC01" + (1..11).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private companion object {
        const val MAX_MPIN_ATTEMPTS = 5
        const val MPIN_LOCK_MILLIS = 60_000L
        const val BBPS_MIN_PAISE = 10_000_00L
        const val MIN_TOPUP_PAISE = 100_00L
        const val MAX_TOPUP_PAISE = 2_00_000_00L
        val NAMES = listOf(
            "Lakshmi Narayan", "Suresh Hegde", "Manjula Prakash", "Ramesh Shetty", "Kavya Raghunath",
            "Mohammed Irfan", "Anitha Gowda", "Prakash Rao", "Shobha Kumari", "Venkatesh Murthy",
            "Fathima Banu", "Harish Naik", "Deepa Srinivas", "Girish Patil", "Sunitha Reddy",
        )
    }
}
