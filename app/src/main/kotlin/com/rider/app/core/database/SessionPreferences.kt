package com.rider.app.core.database

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.riderSessionDataStore by preferencesDataStore(name = "rider_session_prefs")

data class PersistedSession(
  val userId: String = "",
  val activeGroupId: String = "",
  val lastDestination: String = "DASHBOARD",
)

class SessionPreferences(private val context: Context) {
  private val keyUserId = stringPreferencesKey("signed_in_user_id")
  private val keyActiveGroupId = stringPreferencesKey("active_group_id")
  private val keyLastDestination = stringPreferencesKey("last_nav_destination")

  val sessionFlow: Flow<PersistedSession> = context.riderSessionDataStore.data.map { prefs ->
    PersistedSession(
      userId = prefs[keyUserId].orEmpty(),
      activeGroupId = prefs[keyActiveGroupId].orEmpty(),
      lastDestination = prefs[keyLastDestination] ?: "DASHBOARD",
    )
  }

  suspend fun getSessionOnce(): PersistedSession = sessionFlow.first()

  suspend fun saveSignedInUser(userId: String) {
    context.riderSessionDataStore.edit { it[keyUserId] = userId }
  }

  suspend fun saveActiveGroup(groupId: String) {
    context.riderSessionDataStore.edit { it[keyActiveGroupId] = groupId }
  }

  suspend fun saveLastDestination(destName: String) {
    context.riderSessionDataStore.edit { it[keyLastDestination] = destName }
  }

  suspend fun clearSession() {
    context.riderSessionDataStore.edit {
      it.remove(keyUserId)
      it.remove(keyActiveGroupId)
      it.remove(keyLastDestination)
    }
  }
}
