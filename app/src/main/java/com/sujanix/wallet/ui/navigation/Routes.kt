package com.sujanix.wallet.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object Welcome

@Serializable data object RegisterGraph
@Serializable data object RegisterDetails
@Serializable data object RegisterKyc
@Serializable data object RegisterOtp

@Serializable data object ExistingAccount
@Serializable data object WalletReady
@Serializable data class SetMpin(val reset: Boolean = false)
@Serializable data object Login
@Serializable data object ForgotMpin
@Serializable data object ReAuth

@Serializable data object Main

@Serializable data object CollectGraph
@Serializable data object CollectEnter
@Serializable data object CollectBill
@Serializable data object CollectProcessing

@Serializable data class Receipt(val collectionId: String, val fresh: Boolean = false)
@Serializable data class AddFunds(val suggestPaise: Long = 0)
@Serializable data object Statement
