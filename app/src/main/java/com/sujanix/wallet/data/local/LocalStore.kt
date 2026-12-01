package com.sujanix.wallet.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sujanix.wallet.data.model.AgentProfile
import com.sujanix.wallet.data.model.BillCollection
import com.sujanix.wallet.data.model.LedgerEntry
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "sujanix_agent")

@Serializable
data class PersistedState(
    /** Agent record as it exists on the PaySprint side. */
    val agent: AgentProfile? = null,
    /** Whether this device is signed in as [agent]. */
    val deviceBound: Boolean = false,
    val mpinHash: String? = null,
    val mpinSalt: String? = null,
    val failedMpinAttempts: Int = 0,
    val mpinLockedUntil: Long = 0,
    val biometricEnabled: Boolean = false,
    val agentBalancePaise: Long = 0,
    val bbpsBalancePaise: Long = 0,
    val collections: List<BillCollection> = emptyList(),
    val ledger: List<LedgerEntry> = emptyList(),
    val walletUpdatedAt: Long = 0,
    /** Keystore-encrypted Payzark access token. */
    val tokenEnc: String? = null,
    /** Registration fields Payzark has no place for yet, keyed by mobile number. */
    val extras: Map<String, LocalAgentExtras> = emptyMap(),
)

@Serializable
data class LocalAgentExtras(
    val email: String? = null,
    val dob: String = "",
    val division: String = "",
    val agentType: com.sujanix.wallet.data.model.AgentType = com.sujanix.wallet.data.model.AgentType.FIELD_COLLECTOR,
    val aadhaarLast4: String = "",
    val pan: String = "",
)

/** Single JSON document persisted in DataStore. */
class LocalStore(private val context: Context) {
    private val key = stringPreferencesKey("state_v1")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun load(): PersistedState {
        val raw = context.dataStore.data.first()[key] ?: return PersistedState()
        return runCatching { json.decodeFromString(PersistedState.serializer(), raw) }
            .getOrDefault(PersistedState())
    }

    suspend fun save(state: PersistedState) {
        val raw = json.encodeToString(PersistedState.serializer(), state)
        context.dataStore.edit { it[key] = raw }
    }
}
