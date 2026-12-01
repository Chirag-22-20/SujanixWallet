package com.sujanix.wallet.data.payzark

import com.sujanix.wallet.data.local.LocalAgentExtras
import com.sujanix.wallet.data.local.LocalStore
import com.sujanix.wallet.data.local.PersistedState
import com.sujanix.wallet.data.model.AgentProfile
import com.sujanix.wallet.data.model.AgentType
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
import com.sujanix.wallet.data.model.OtpSession
import com.sujanix.wallet.data.model.RegistrationDraft
import com.sujanix.wallet.data.model.SessionCheck
import com.sujanix.wallet.data.model.WalletCheck
import com.sujanix.wallet.data.model.WalletSnapshot
import com.sujanix.wallet.data.remote.OfflineException
import com.sujanix.wallet.data.remote.PayzarkApi
import com.sujanix.wallet.data.remote.PayzarkException
import com.sujanix.wallet.data.remote.TokenVault
import com.sujanix.wallet.data.remote.array
import com.sujanix.wallet.data.remote.obj
import com.sujanix.wallet.data.remote.paise
import com.sujanix.wallet.data.remote.paiseToRupees
import com.sujanix.wallet.data.remote.str
import com.sujanix.wallet.data.repository.AuthRepository
import com.sujanix.wallet.data.repository.BillRepository
import com.sujanix.wallet.data.repository.WalletRepository
import com.sujanix.wallet.di.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Repositories backed by the Payzark API.
 *
 * What Payzark does not provide yet (see "APIs Still Needed from Backend") is kept on the device:
 * MPIN, collection history, the wallet ledger, and registration fields Payzark has no column for.
 */
class PayzarkBackend(
    private val store: LocalStore,
    private val scope: CoroutineScope,
    private val session: SessionManager,
    baseUrl: String,
    debugLogging: Boolean,
) : AuthRepository, WalletRepository, BillRepository {

    private val mutex = Mutex()
    private val random = SecureRandom()
    private val state = MutableStateFlow(PersistedState())
    private val paidKeys = mutableMapOf<String, String>() // idempotency key -> collection id

    @Volatile private var token: String? = null

    private val api = PayzarkApi(
        baseUrl = baseUrl,
        tokenProvider = { token },
        agentIdProvider = { state.value.agent?.virtualId },
        debugLogging = debugLogging,
    )

    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready

    init {
        scope.launch {
            val loaded = store.load()
            token = loaded.tokenEnc?.let(TokenVault::decrypt)
            // BBPS wallet balance is unknown until the first refresh (-1 = not checked yet).
            state.value = loaded.copy(bbpsBalancePaise = -1)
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

    /** Runs a call and turns API errors into user-facing failures. */
    private suspend fun <T> call(authed: Boolean = false, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: PayzarkException) {
        if (authed && e.isTokenExpired) onTokenExpired()
        Result.failure(Exception(friendly(e)))
    } catch (e: OfflineException) {
        Result.failure(e)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun onTokenExpired() {
        token = null
        mutate { it.copy(tokenEnc = null) }
        session.lock() // back to the MPIN screen, which then asks for an OTP
    }

    private fun friendly(e: PayzarkException): String = when {
        e.message.equals("AGENT ALREADY EXIST", true) ->
            "This mobile number is already registered. Use \"I already have an account\" to sign in."
        e.message.equals("AGENT NOT A REGISTERED USER", true) -> "No agent account is registered with this mobile number."
        e.message.startsWith("Token expired", true) -> "Your session expired. Log in again."
        e.missing.isNotEmpty() -> "Missing details: ${e.missing.joinToString()}"
        e.httpCode >= 500 -> "Payzark server error. Please try again in a moment."
        else -> e.message.replaceFirstChar { it.uppercase() }
    }

    // ================================================================== Auth

    override val agent: StateFlow<AgentProfile?> = derive { if (it.deviceBound) it.agent else null }
    override val hasMpin: StateFlow<Boolean> = derive { it.mpinHash != null }
    override val biometricEnabled: StateFlow<Boolean> = derive { it.biometricEnabled }

    override suspend fun sendOtp(mobile: String, purpose: OtpPurpose): Result<OtpSession> = call {
        val res = when (purpose) {
            OtpPurpose.REGISTER -> api.smsSend(mobile)
            OtpPurpose.LOGIN -> api.agentLogin(mobile)
        }
        OtpSession(mobile, demoOtp = res.str("OTP"))
    }

    override suspend fun resendOtp(mobile: String, purpose: OtpPurpose): Result<OtpSession> = call {
        val res = when (purpose) {
            OtpPurpose.REGISTER -> api.smsResend(mobile)
            OtpPurpose.LOGIN -> api.agentLogin(mobile)
        }
        OtpSession(mobile, demoOtp = res.str("OTP"))
    }

    override suspend fun verifyOtp(mobile: String, otp: String, purpose: OtpPurpose): Result<Unit> = call {
        when (purpose) {
            OtpPurpose.REGISTER -> {
                api.smsVerify(mobile, otp)
                Unit
            }
            OtpPurpose.LOGIN -> {
                val res = api.verifyLogin(mobile, otp)
                startSession(res)
                loadProfile()
                Unit
            }
        }
    }

    override suspend fun registerAgent(draft: RegistrationDraft): Result<AgentProfile> = call {
        val name = draft.fullName.trim().replace(Regex("\\s+"), " ")
        val first = name.substringBefore(' ')
        val last = name.substringAfter(' ', missingDelimiterValue = "").ifBlank { first }
        val address = splitAddress(draft.address, draft.division)

        // PAN check first so a bad PAN never creates an agent.
        val pan = api.verifyPan(draft.pan, name)
        if (pan.str("valid")?.toBooleanStrictOrNull() == false) {
            throw PayzarkException(400, "PAN ${draft.pan} could not be verified")
        }

        api.register(
            buildJsonObject {
                put("firstname", first.take(60))
                put("lastname", last.take(50))
                put("mobile_number", draft.mobile)
                put("add1", address.add1)
                put("add2", address.add2)
                put("city", address.city)
                put("state", address.state)
                put("pincode", address.pincode)
                put("level", if (draft.agentType == AgentType.RETAIL_OUTLET) "retailer" else "field_collector")
                put("type", "main")
                put("kind", "prepaid")
            },
        )

        // The new agent still has to log in to get a token. The test server returns the OTP in
        // the response; production will need the second OTP (see backend doc).
        val login = api.agentLogin(draft.mobile)
        val loginOtp = login.str("OTP")
            ?: throw PayzarkException(400, "Account created. Sign in with \"I already have an account\" to finish.")
        startSession(api.verifyLogin(draft.mobile, loginOtp))

        mutate {
            it.copy(
                extras = it.extras + (draft.mobile to LocalAgentExtras(
                    email = draft.email.trim().ifEmpty { null },
                    dob = draft.dob,
                    division = draft.division,
                    agentType = draft.agentType,
                    aadhaarLast4 = draft.aadhaar.takeLast(4),
                    pan = draft.pan,
                )),
                collections = emptyList(),
                ledger = emptyList(),
            )
        }
        submitKyc(draft)
        loadProfile()
        state.value.agent ?: throw PayzarkException(500, "Profile not available")
    }

    /** KYC records are best-effort: the agent exists either way, and Profile lists what was saved. */
    private suspend fun submitKyc(draft: RegistrationDraft) {
        val docRef = { type: String, side: String -> "pending-upload://$type/$side/${draft.mobile}" }
        runCatching {
            api.addKyc(buildJsonObject {
                put("kyc_type", "PAN"); put("kyc_number", draft.pan)
                put("kyc_front", docRef("PAN", "front")); put("kyc_back", docRef("PAN", "back"))
            })
        }
        runCatching {
            api.addKyc(buildJsonObject {
                put("kyc_type", "AADHAAR"); put("kyc_number", draft.aadhaar)
                put("kyc_front", draft.aadhaarDocUri?.let { docRef("AADHAAR", "front") } ?: docRef("AADHAAR", "front"))
                put("kyc_back", docRef("AADHAAR", "back"))
                put("ref_id", if (draft.hasSelfie) "selfie-captured" else "no-selfie")
            })
        }
    }

    private suspend fun startSession(verifyLoginResponse: JsonObject) {
        val accessToken = verifyLoginResponse.str("access_token")
            ?: throw PayzarkException(500, "Login response had no token")
        token = accessToken
        val agentJson = verifyLoginResponse.obj("agent")
        mutate { s ->
            val profile = agentJson?.let { mapAgent(it, null, emptyList(), s) } ?: s.agent
            s.copy(tokenEnc = TokenVault.encrypt(accessToken), agent = profile, deviceBound = profile != null)
        }
    }

    /** GET /agent/me → profile, wallet balance, UPI id and virtual account. */
    private suspend fun loadProfile() {
        val me = api.me()
        val agentJson = me.obj("agent") ?: return
        val wallet = me.obj("wallet")
        mutate { s ->
            s.copy(
                agent = mapAgent(agentJson, wallet, me.array("instruments"), s),
                deviceBound = true,
                agentBalancePaise = wallet?.paise("balance") ?: s.agentBalancePaise,
                walletUpdatedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun mapAgent(a: JsonObject, wallet: JsonObject?, instruments: List<JsonObject>, s: PersistedState): AgentProfile {
        val mobile = a.str("mobile_number").orEmpty()
        val extras = s.extras[mobile]
        val previous = s.agent?.takeIf { it.mobile == mobile }
        val instrument = instruments.firstOrNull()
        val level = a.str("level")
        return AgentProfile(
            fullName = listOfNotNull(a.str("f_name"), a.str("l_name")).joinToString(" ").trim(),
            mobile = mobile,
            email = extras?.email,
            dob = extras?.dob.orEmpty(),
            agentType = when {
                extras != null -> extras.agentType
                level.equals("retailer", true) -> AgentType.RETAIL_OUTLET
                else -> AgentType.FIELD_COLLECTOR
            },
            aadhaarLast4 = extras?.aadhaarLast4.orEmpty(),
            pan = extras?.pan.orEmpty(),
            division = extras?.division?.ifBlank { null } ?: a.str("city").orEmpty(),
            address = listOfNotNull(a.str("add1"), a.str("add2"), a.str("city"), a.str("state"), a.str("pincode"))
                .filter { it.isNotBlank() }.joinToString(", "),
            virtualId = a.str("agent_id").orEmpty(),
            registeredAt = parseServerTime(a.str("created_at")) ?: previous?.registeredAt ?: System.currentTimeMillis(),
            kycStatus = when (a.str("agent_status")?.uppercase()) {
                "VERIFIED" -> KycStatus.VERIFIED
                "REJECTED" -> KycStatus.REJECTED
                else -> KycStatus.SUBMITTED
            },
            walletId = wallet?.str("wallet_id") ?: previous?.walletId,
            upiId = instrument?.str("inst_upi") ?: previous?.upiId,
            virtualAccountNo = instrument?.str("inst_acc_no") ?: previous?.virtualAccountNo,
        )
    }

    override suspend fun setMpin(mpin: String): Result<Unit> {
        val salt = UUID.randomUUID().toString()
        mutate { it.copy(mpinSalt = salt, mpinHash = hash(salt, mpin), failedMpinAttempts = 0, mpinLockedUntil = 0) }
        return Result.success(Unit)
    }

    override suspend fun verifyMpin(mpin: String): MpinResult {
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
        token = null
        paidKeys.clear()
        mutate {
            it.copy(
                deviceBound = false, tokenEnc = null, mpinHash = null, mpinSalt = null,
                biometricEnabled = false, failedMpinAttempts = 0, mpinLockedUntil = 0,
                // History is device-only until Payzark has a transactions API.
                collections = emptyList(), ledger = emptyList(), agentBalancePaise = 0,
            )
        }
    }

    override suspend fun ensureSession(): SessionCheck {
        val current = token
        val expiry = current?.let(TokenVault::jwtExpiryMillis)
        if (current != null && expiry != null && expiry > System.currentTimeMillis() + 60_000) {
            scope.launch { call(authed = true) { loadProfile() } }
            return SessionCheck.Valid
        }
        val mobile = state.value.agent?.mobile ?: return SessionCheck.Failed("Sign in again")
        return try {
            val res = api.agentLogin(mobile)
            SessionCheck.NeedsOtp(OtpSession(mobile, demoOtp = res.str("OTP")))
        } catch (e: OfflineException) {
            SessionCheck.Valid // let the agent see cached data offline; API calls will say they're offline
        } catch (e: PayzarkException) {
            SessionCheck.Failed(friendly(e))
        }
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    // ================================================================== Wallet

    override val wallet: StateFlow<WalletSnapshot> = derive {
        WalletSnapshot(
            agentBalancePaise = it.agentBalancePaise,
            bbpsWalletActive = it.agent != null,
            bbpsWalletHealthy = it.bbpsBalancePaise < 0 || it.bbpsBalancePaise >= BBPS_MIN_PAISE,
            updatedAt = it.walletUpdatedAt,
        )
    }
    override val ledger: StateFlow<List<LedgerEntry>> = derive { it.ledger }

    override suspend fun refresh(): Result<WalletSnapshot> = call(authed = true) {
        val (agentPaise, bbpsPaise) = fetchBalances()
        mutate {
            it.copy(
                agentBalancePaise = agentPaise,
                bbpsBalancePaise = bbpsPaise ?: it.bbpsBalancePaise,
                walletUpdatedAt = System.currentTimeMillis(),
            )
        }
        wallet.value
    }

    /** Agent wallet (/agent/checkbal) and Sujanix BBPS wallet (/pay2india02/check_bal) in parallel. */
    private suspend fun fetchBalances(): Pair<Long, Long?> = coroutineScope {
        val agentBal = async { api.checkBalance().paise("BALANCE") ?: 0L }
        val bbpsBal = async { runCatching { api.bbpsBalance().paise("balance") }.getOrNull() }
        agentBal.await() to bbpsBal.await()
    }

    override suspend fun addFunds(amountPaise: Long, source: FundingSource): Result<LedgerEntry> = call(authed = true) {
        if (amountPaise < MIN_TOPUP_PAISE) throw PayzarkException(400, "Minimum top-up is ₹100")
        if (amountPaise > MAX_TOPUP_PAISE) throw PayzarkException(400, "Maximum top-up is ₹2,00,000")
        // /agent/addbal is Payzark's test top-up. Master-wallet allocation and UPI funding need new APIs.
        val res = api.addBalance(paiseToRupees(amountPaise))
        val closing = res.paise("closing_balance") ?: (state.value.agentBalancePaise + amountPaise)
        val now = System.currentTimeMillis()
        val entry = LedgerEntry(
            id = UUID.randomUUID().toString(),
            ref = newRef("TOP"),
            type = LedgerType.CREDIT,
            title = "Wallet top-up",
            subtitle = source.title,
            amountPaise = amountPaise,
            balanceAfterPaise = closing,
            createdAt = now,
        )
        mutate { it.copy(agentBalancePaise = closing, ledger = listOf(entry) + it.ledger, walletUpdatedAt = now) }
        entry
    }

    // ================================================================== Bills

    /** Biller ids are placeholders until Payzark publishes its BBPS biller codes. */
    override val billers: List<Biller> = listOf(
        Biller("CESC", "Chamundeshwari Electricity Supply Corp.", "CESC Mysuru", "Karnataka", "Account ID", "e.g. 4512300871", 7, 12),
        Biller("BESCOM", "Bangalore Electricity Supply Co.", "BESCOM", "Karnataka", "Account ID / RR No.", "e.g. 9842016733", 7, 12),
        Biller("MESCOM", "Mangalore Electricity Supply Co.", "MESCOM", "Karnataka", "Account ID", "e.g. 2210045619", 7, 12),
        Biller("HESCOM", "Hubli Electricity Supply Co.", "HESCOM", "Karnataka", "Account ID", "e.g. 7300188425", 7, 12),
        Biller("GESCOM", "Gulbarga Electricity Supply Co.", "GESCOM", "Karnataka", "Account ID", "e.g. 6631027740", 7, 12),
    )

    override val collections: StateFlow<List<BillCollection>> = derive { it.collections }

    override suspend fun fetchBill(billerId: String, consumerId: String): Result<Bill> = call {
        val biller = billers.firstOrNull { it.id == billerId } ?: throw PayzarkException(400, "Select an electricity board")
        val id = consumerId.trim()
        if (id.length !in biller.minLength..biller.maxLength) {
            throw PayzarkException(400, "${biller.consumerIdLabel} must be ${biller.minLength}–${biller.maxLength} digits")
        }
        val r = api.fetchBill(biller.id, id)
        val amount = r.paise("bill_amount") ?: throw PayzarkException(502, "Bill amount missing in response")
        if (amount <= 0) throw NoDuesException("No outstanding dues for this consumer.")
        val zone = ZoneId.systemDefault()
        val due = r.str("due_date")?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
            ?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: System.currentTimeMillis()
        val billNumber = r.str("bill_number").orEmpty()
        val existing = state.value.collections.firstOrNull { c ->
            c.status != CollectionStatus.FAILED && c.consumerId == id &&
                (c.billerId == null || c.billerId == biller.id) &&
                ((billNumber.isNotEmpty() && c.billNumber == billNumber) || (c.dueDate == due && c.amountPaise == amount))
        }
        Bill(
            billerId = biller.id,
            billerName = biller.name,
            consumerId = id,
            consumerName = r.str("customer_name") ?: "Consumer",
            billNumber = billNumber,
            billDate = null,
            dueDate = due,
            billPeriod = null,
            unitsConsumed = null,
            amountPaise = amount,
            fetchRef = null,
            existingPayment = existing,
        )
    }

    override suspend fun validateWallets(amountPaise: Long): WalletCheck {
        val balances = call(authed = true) { fetchBalances() }.getOrNull()
        if (balances != null) {
            mutate {
                it.copy(
                    agentBalancePaise = balances.first,
                    bbpsBalancePaise = balances.second ?: it.bbpsBalancePaise,
                    walletUpdatedAt = System.currentTimeMillis(),
                )
            }
        }
        val s = state.value
        return WalletCheck(
            agentBalancePaise = s.agentBalancePaise,
            requiredPaise = amountPaise,
            agentOk = s.agentBalancePaise >= amountPaise,
            bbpsOk = s.bbpsBalancePaise < 0 || s.bbpsBalancePaise >= amountPaise,
        )
    }

    override suspend fun payBill(bill: Bill, idempotencyKey: String): Result<BillCollection> {
        paidKeys[idempotencyKey]?.let { id ->
            state.value.collections.firstOrNull { it.id == id }?.let { return Result.success(it) }
        }
        val agent = state.value.agent ?: return Result.failure(IllegalStateException("Session expired"))
        state.value.collections
            .firstOrNull { it.status != CollectionStatus.FAILED && it.consumerId == bill.consumerId && it.billNumber == bill.billNumber && bill.billNumber.isNotEmpty() }
            ?.let { return Result.failure(IllegalStateException("This bill is already paid (${it.txnRef}).")) }

        val check = validateWallets(bill.amountPaise)
        if (!check.agentOk) return Result.failure(IllegalStateException("Insufficient agent wallet balance"))
        if (!check.bbpsOk) return Result.failure(IllegalStateException("Sujanix BBPS wallet is low. Contact operations."))

        val clientRef = newRef("SJX")
        val now = System.currentTimeMillis()
        val base = BillCollection(
            id = UUID.randomUUID().toString(),
            txnRef = clientRef,
            bbpsRef = null,
            consumerName = bill.consumerName,
            consumerId = bill.consumerId,
            billerName = bill.billerName,
            billNumber = bill.billNumber,
            amountPaise = bill.amountPaise,
            status = CollectionStatus.PENDING,
            createdAt = now,
            updatedAt = now,
            agentVirtualId = agent.virtualId,
            billerId = bill.billerId,
            dueDate = bill.dueDate,
        )

        val collection = try {
            val r = api.payBill(buildJsonObject {
                put("amount", paiseToRupees(bill.amountPaise).toPlainString())
                put("bill_number", bill.billNumber)
                // Not read by Payzark yet; sent so the backend can add the agent debit + idempotency.
                put("biller_id", bill.billerId)
                put("consumer_number", bill.consumerId)
                put("agent_id", agent.virtualId)
                put("client_ref", clientRef)
            })
            base.copy(
                status = mapStatus(r.str("txn_status") ?: r.str("status")),
                bbpsRef = r.str("txn_id"),
                utr = r.str("utr"),
                bankRefNo = r.str("bank_ref_no"),
                updatedAt = parseServerTime(r.str("timestamp")) ?: now,
            )
        } catch (e: PayzarkException) {
            base.copy(status = CollectionStatus.FAILED, failureReason = friendly(e))
        } catch (e: OfflineException) {
            return Result.failure(e)
        }

        val balanceAfter = runCatching { api.checkBalance().paise("BALANCE") }.getOrNull() ?: state.value.agentBalancePaise
        mutate { s ->
            val ledger = if (collection.status == CollectionStatus.FAILED) {
                s.ledger
            } else {
                listOf(
                    LedgerEntry(
                        id = UUID.randomUUID().toString(), ref = collection.txnRef, type = LedgerType.DEBIT,
                        title = "Bill payment · ${bill.consumerName}", subtitle = "CAN ${bill.consumerId}",
                        amountPaise = bill.amountPaise, balanceAfterPaise = balanceAfter, createdAt = now,
                    ),
                ) + s.ledger
            }
            s.copy(
                collections = listOf(collection) + s.collections,
                ledger = ledger,
                agentBalancePaise = balanceAfter,
                walletUpdatedAt = System.currentTimeMillis(),
            )
        }
        paidKeys[idempotencyKey] = collection.id
        return Result.success(collection)
    }

    override suspend fun refreshStatus(collectionId: String): Result<BillCollection> = call {
        val current = state.value.collections.firstOrNull { it.id == collectionId }
            ?: throw PayzarkException(404, "Transaction not found")
        if (current.status != CollectionStatus.PENDING) return@call current
        val r = api.checkStatus(current.bbpsRef ?: current.txnRef)
        val updated = current.copy(
            status = mapStatus(r.str("txn_status") ?: r.str("status")),
            bbpsRef = current.bbpsRef ?: r.str("txn_id"),
            utr = r.str("utr") ?: current.utr,
            bankRefNo = r.str("bank_ref_no") ?: current.bankRefNo,
            updatedAt = System.currentTimeMillis(),
        )
        mutate { s -> s.copy(collections = s.collections.map { if (it.id == collectionId) updated else it }) }
        updated
    }

    override suspend fun markReceiptSent(collectionId: String) {
        mutate { s -> s.copy(collections = s.collections.map { if (it.id == collectionId) it.copy(receiptSent = true) else it }) }
    }

    // ================================================================== Helpers

    private fun mapStatus(raw: String?): CollectionStatus = when (raw?.uppercase()) {
        "SUCCESS", "SUCCESSFUL", "PAID" -> CollectionStatus.SUCCESS
        "FAILURE", "FAILED", "REJECTED" -> CollectionStatus.FAILED
        else -> CollectionStatus.PENDING
    }

    private fun newRef(prefix: String): String =
        prefix + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss")) + (1000 + random.nextInt(9000))

    private fun parseServerTime(value: String?): Long? = value?.let {
        runCatching {
            LocalDateTime.parse(it.take(19), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
    }

    private data class Address(val add1: String, val add2: String, val city: String, val state: String, val pincode: String)

    /**
     * The app collects one address line; Payzark wants add1/add2/city/state/pincode.
     * City comes from the service division ("Mysuru – North" → "Mysuru"); all divisions are in Karnataka.
     */
    private fun splitAddress(address: String, division: String): Address {
        val pin = Regex("\\b[1-9][0-9]{5}\\b").findAll(address).lastOrNull()?.value.orEmpty()
        val rest = address.replace(pin, "").trim().trimEnd(',', ' ')
        val parts = rest.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val city = division.substringBefore('–').substringBefore('-').trim().ifEmpty { "Mysuru" }
        // Keep short leading parts together ("42, 3rd Cross") so add1 reads like a street line.
        var split = 1
        while (split < parts.size - 1 && parts.take(split).joinToString(", ").length < 12) split++
        val (a1, a2) = when {
            parts.size >= 2 -> parts.take(split).joinToString(", ") to parts.drop(split).joinToString(", ")
            rest.length > 60 -> rest.take(60) to rest.drop(60)
            else -> rest to division
        }
        return Address(a1.take(60), a2.ifBlank { division }.take(60), city.take(30), "Karnataka", pin)
    }

    private companion object {
        const val MAX_MPIN_ATTEMPTS = 5
        const val MPIN_LOCK_MILLIS = 60_000L
        const val BBPS_MIN_PAISE = 10_000_00L
        const val MIN_TOPUP_PAISE = 100_00L
        const val MAX_TOPUP_PAISE = 2_00_000_00L
    }
}
