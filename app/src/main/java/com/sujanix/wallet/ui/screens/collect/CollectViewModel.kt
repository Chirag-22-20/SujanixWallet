package com.sujanix.wallet.ui.screens.collect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sujanix.wallet.data.mock.MockPaySprintBackend
import com.sujanix.wallet.data.model.Bill
import com.sujanix.wallet.data.model.BillCollection
import com.sujanix.wallet.data.model.Biller
import com.sujanix.wallet.data.model.WalletCheck
import com.sujanix.wallet.data.repository.BillRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

data class RecentConsumer(val billerId: String, val consumerId: String, val name: String)

/** Shared by the collect-bill screens (scoped to the collect nav graph). */
class CollectViewModel(
    private val bills: BillRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {

    val billers: List<Biller> = bills.billers

    var billerId by mutableStateOf(saved.get<String>("billerId") ?: billers.first().id)
        private set
    var consumerId by mutableStateOf(saved.get<String>("consumerId") ?: "")
        private set
    var fetching by mutableStateOf(false)
        private set
    var fetchError by mutableStateOf<String?>(null)
        private set
    var fetchInfo by mutableStateOf<String?>(null)
        private set
    var bill by mutableStateOf<Bill?>(null)
        private set

    var walletCheck by mutableStateOf<WalletCheck?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var cashConfirmed by mutableStateOf(false)

    /** 0 = validating wallets, 1 = debiting, 2 = awaiting BBPS, 3 = done. */
    var payStage by mutableIntStateOf(-1)
        private set
    var payResult by mutableStateOf<BillCollection?>(null)
        private set
    var payError by mutableStateOf<String?>(null)
        private set

    private var idempotencyKey = UUID.randomUUID().toString()
    private var checkJob: Job? = null

    val biller: Biller get() = billers.first { it.id == billerId }

    val recentConsumers: List<RecentConsumer>
        get() = bills.collections.value
            .distinctBy { it.consumerId }
            .take(4)
            .mapNotNull { c ->
                val b = billers.firstOrNull { it.name == c.billerName } ?: return@mapNotNull null
                RecentConsumer(b.id, c.consumerId, c.consumerName)
            }

    fun selectBiller(id: String) {
        billerId = id
        saved["billerId"] = id
        fetchError = null
        fetchInfo = null
    }

    fun onConsumerId(value: String) {
        consumerId = value.filter(Char::isDigit).take(biller.maxLength)
        saved["consumerId"] = consumerId
        fetchError = null
        fetchInfo = null
    }

    fun onScanned(raw: String): Boolean {
        val runs = Regex("\\d+").findAll(raw).map { it.value }.toList()
        val match = runs.filter { it.length in biller.minLength..biller.maxLength }.maxByOrNull { it.length }
        return if (match != null) {
            onConsumerId(match)
            true
        } else {
            false
        }
    }

    fun fetch(onFetched: () -> Unit) {
        if (fetching) return
        if (consumerId.length < biller.minLength) {
            fetchError = "${biller.consumerIdLabel} must be ${biller.minLength}–${biller.maxLength} digits"
            return
        }
        fetching = true
        fetchError = null
        fetchInfo = null
        viewModelScope.launch {
            bills.fetchBill(billerId, consumerId)
                .onSuccess {
                    bill = it
                    walletCheck = null
                    cashConfirmed = false
                    idempotencyKey = UUID.randomUUID().toString()
                    onFetched()
                }
                .onFailure {
                    if (it is MockPaySprintBackend.NoDuesException) fetchInfo = it.message else fetchError = it.message
                }
            fetching = false
        }
    }

    fun fetchRecent(r: RecentConsumer, onFetched: () -> Unit) {
        selectBiller(r.billerId)
        onConsumerId(r.consumerId)
        fetch(onFetched)
    }

    fun runWalletCheck() {
        val b = bill ?: return
        checkJob?.cancel()
        checking = true
        checkJob = viewModelScope.launch {
            walletCheck = bills.validateWallets(b.amountPaise)
            checking = false
        }
    }

    val canPay: Boolean
        get() = bill != null && bill?.existingPayment == null && walletCheck?.passed == true && cashConfirmed && !checking

    fun startPayment() {
        payStage = -1
        payResult = null
        payError = null
    }

    fun pay() {
        val b = bill ?: return
        if (payStage >= 0 && payError == null) return
        payError = null
        viewModelScope.launch {
            payStage = 0
            val check = bills.validateWallets(b.amountPaise)
            walletCheck = check
            if (!check.passed) {
                payError = if (!check.agentOk) "Your agent wallet balance is too low for this bill." else "The Sujanix BBPS wallet is low. Payment blocked."
                return@launch
            }
            payStage = 1
            delay(700)
            payStage = 2
            bills.payBill(b, idempotencyKey)
                .onSuccess {
                    payStage = 3
                    delay(450)
                    payResult = it
                }
                .onFailure { payError = it.message ?: "Payment could not be completed" }
        }
    }
}
