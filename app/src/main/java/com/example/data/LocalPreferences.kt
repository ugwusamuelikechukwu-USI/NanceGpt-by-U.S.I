package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nanceDataStore by preferencesDataStore(name = "nance_prefs")

class LocalPreferences(private val context: Context) {
    private val keyAutoSpeak = booleanPreferencesKey("voice_auto_speak")
    private val keyCaptions = booleanPreferencesKey("captions_enabled")
    private val keyPrivateAvatarUri = stringPreferencesKey("private_avatar_uri")
    private val keySelectedVoiceName = stringPreferencesKey("selected_voice_name")

    val autoSpeak: Flow<Boolean> = context.nanceDataStore.data.map { it[keyAutoSpeak] ?: false }
    val captionsEnabled: Flow<Boolean> = context.nanceDataStore.data.map { it[keyCaptions] ?: true }
    val privateAvatarUri: Flow<String?> = context.nanceDataStore.data.map { it[keyPrivateAvatarUri] }
    val selectedVoiceName: Flow<String?> = context.nanceDataStore.data.map { it[keySelectedVoiceName] }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.nanceDataStore.edit { it[keyAutoSpeak] = enabled }
    }

    suspend fun setCaptionsEnabled(enabled: Boolean) {
        context.nanceDataStore.edit { it[keyCaptions] = enabled }
    }

    suspend fun setPrivateAvatarUri(uri: String?) {
        context.nanceDataStore.edit { prefs ->
            if (uri == null) prefs.remove(keyPrivateAvatarUri) else prefs[keyPrivateAvatarUri] = uri
        }
    }

    suspend fun setSelectedVoiceName(voiceName: String?) {
        context.nanceDataStore.edit { prefs ->
            if (voiceName == null) prefs.remove(keySelectedVoiceName) else prefs[keySelectedVoiceName] = voiceName
        }
    }
}
