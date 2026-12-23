package com.example.retailflow.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "retailflow_session")

data class RetailerSession(
    val retailerId: String,
    val ownerEmail: String,
    val businessName: String
)

class SessionStore(private val context: Context) {
    private val keyRetailerId = stringPreferencesKey("retailer_id")
    private val keyOwnerEmail = stringPreferencesKey("owner_email")
    private val keyBusinessName = stringPreferencesKey("business_name")

    val sessionFlow: Flow<RetailerSession?> = context.sessionDataStore.data.map { prefs ->
        val retailerId = prefs[keyRetailerId] ?: return@map null
        val email = prefs[keyOwnerEmail] ?: return@map null
        val businessName = prefs[keyBusinessName].orEmpty()
        RetailerSession(retailerId = retailerId, ownerEmail = email, businessName = businessName)
    }

    suspend fun getActiveRetailerId(): String? = sessionFlow.first()?.retailerId

    suspend fun saveSession(session: RetailerSession) {
        context.sessionDataStore.edit { prefs ->
            prefs[keyRetailerId] = session.retailerId
            prefs[keyOwnerEmail] = session.ownerEmail
            prefs[keyBusinessName] = session.businessName
        }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyRetailerId)
            prefs.remove(keyOwnerEmail)
            prefs.remove(keyBusinessName)
        }
    }
}
