package com.touchtune.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 会话偏好存储接口 */
interface PreferenceStore {
    val currentUserId: Flow<Long?>
    val isLoggedIn: Flow<Boolean>
    suspend fun setCurrentUser(userId: Long)
    suspend fun clearCurrentUser()
}

/** DataStore 实现 */
@Singleton
class PreferenceStoreImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : PreferenceStore {

    companion object {
        private val KEY_CURRENT_USER_ID = longPreferencesKey("current_user_id")
    }

    override val currentUserId: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[KEY_CURRENT_USER_ID]
    }

    override val isLoggedIn: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_CURRENT_USER_ID] != null
    }

    override suspend fun setCurrentUser(userId: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_CURRENT_USER_ID] = userId
        }
    }

    override suspend fun clearCurrentUser() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_CURRENT_USER_ID)
        }
    }
}
