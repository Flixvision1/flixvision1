package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AppThemeOption
import com.example.model.DefaultStreamServers
import com.example.model.FavoriteSortOption
import com.example.model.ProfileColorOption
import com.example.model.UserPreferences
import com.example.model.UserProfile
import com.example.network.NetworkModule
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.flixDataStore: DataStore<Preferences> by preferencesDataStore(name = "flix_vision_prefs")

@JsonClass(generateAdapter = true)
data class StoredProfileDto(
    val id: String,
    val name: String,
    val colorKey: String = ProfileColorOption.GREEN.key,
    val createdAt: Long = 0L
) {
    fun toDomain(): UserProfile = UserProfile(
        id = id,
        name = name.ifBlank { "Flix Vision" },
        colorKey = colorKey,
        createdAt = createdAt
    )
}

class PreferencesStore(context: Context) {

    private val dataStore = context.applicationContext.flixDataStore
    private val profileListType = Types.newParameterizedType(List::class.java, StoredProfileDto::class.java)
    private val profileListAdapter by lazy {
        NetworkModule.moshi.adapter<List<StoredProfileDto>>(profileListType)
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val APP_THEME = stringPreferencesKey("app_theme")
        val IMMERSIVE_MODE = booleanPreferencesKey("immersive_mode")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val PROFILES_JSON = stringPreferencesKey("profiles_json")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_COLOR = stringPreferencesKey("profile_color")
        val DEFAULT_SERVER_ID = stringPreferencesKey("default_server_id")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val GLOBAL_SEARCH = booleanPreferencesKey("global_search")
        val FAVORITE_SORT = stringPreferencesKey("favorite_sort")
    }

    private fun parseProfiles(json: String?, fallbackName: String, fallbackColorKey: String): List<UserProfile> {
        val parsed = if (!json.isNullOrBlank()) {
            runCatching { profileListAdapter.fromJson(json) }.getOrNull()
        } else null
        val list = parsed.orEmpty()
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
            .map { it.toDomain() }
        return list.ifEmpty {
            listOf(
                UserProfile(
                    id = "default_profile",
                    name = fallbackName.ifBlank { "Flix Vision" },
                    colorKey = fallbackColorKey,
                    createdAt = 0L
                )
            )
        }
    }

    private fun encodeProfiles(profiles: List<UserProfile>): String =
        profileListAdapter.toJson(
            profiles.map { StoredProfileDto(it.id, it.name, it.colorKey, it.createdAt) }
        )

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val legacyName = prefs[Keys.PROFILE_NAME]?.takeIf { it.isNotBlank() } ?: "Flix Vision"
        val legacyColorKey = prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
        val profiles = parseProfiles(prefs[Keys.PROFILES_JSON], legacyName, legacyColorKey)
        val requestedId = prefs[Keys.ACTIVE_PROFILE_ID]
        val active = profiles.firstOrNull { it.id == requestedId } ?: profiles.first()

        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            appTheme = AppThemeOption.fromKey(prefs[Keys.APP_THEME]),
            immersiveMode = prefs[Keys.IMMERSIVE_MODE] ?: false,
            activeProfileId = active.id,
            profiles = profiles,
            profileName = active.name,
            profileColor = active.colorOption,
            defaultServerId = prefs[Keys.DEFAULT_SERVER_ID] ?: DefaultStreamServers.servers.first().id,
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            globalSearchEnabled = prefs[Keys.GLOBAL_SEARCH] ?: false,
            favoriteSortOption = FavoriteSortOption.fromKey(prefs[Keys.FAVORITE_SORT])
        )
    }.distinctUntilChanged()

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setAppTheme(theme: AppThemeOption) {
        dataStore.edit { it[Keys.APP_THEME] = theme.key }
    }

    suspend fun setImmersiveMode(enabled: Boolean) {
        dataStore.edit { it[Keys.IMMERSIVE_MODE] = enabled }
    }

    suspend fun setProfileName(name: String) {
        val cleaned = name.trim().take(24).ifEmpty { "Flix Vision" }
        dataStore.edit { prefs ->
            val currentList = parseProfiles(
                prefs[Keys.PROFILES_JSON],
                prefs[Keys.PROFILE_NAME] ?: "Flix Vision",
                prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
            )
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: currentList.first().id
            val updated = currentList.map { profile ->
                if (profile.id == activeId) profile.copy(name = cleaned) else profile
            }
            prefs[Keys.PROFILES_JSON] = encodeProfiles(updated)
            prefs[Keys.ACTIVE_PROFILE_ID] = activeId
            prefs[Keys.PROFILE_NAME] = cleaned
        }
    }

    suspend fun setProfileColor(color: ProfileColorOption) {
        dataStore.edit { prefs ->
            val currentList = parseProfiles(
                prefs[Keys.PROFILES_JSON],
                prefs[Keys.PROFILE_NAME] ?: "Flix Vision",
                prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
            )
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: currentList.first().id
            val updated = currentList.map { profile ->
                if (profile.id == activeId) profile.copy(colorKey = color.key) else profile
            }
            prefs[Keys.PROFILES_JSON] = encodeProfiles(updated)
            prefs[Keys.ACTIVE_PROFILE_ID] = activeId
            prefs[Keys.PROFILE_COLOR] = color.key
        }
    }

    suspend fun updateProfile(profileId: String, name: String, color: ProfileColorOption) {
        val cleaned = name.trim().take(24).ifEmpty { "Flix Vision" }
        dataStore.edit { prefs ->
            val currentList = parseProfiles(
                prefs[Keys.PROFILES_JSON],
                prefs[Keys.PROFILE_NAME] ?: "Flix Vision",
                prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
            )
            val updated = currentList.map { profile ->
                if (profile.id == profileId) profile.copy(name = cleaned, colorKey = color.key) else profile
            }
            val activeId = prefs[Keys.ACTIVE_PROFILE_ID] ?: updated.first().id
            prefs[Keys.PROFILES_JSON] = encodeProfiles(updated)
            if (activeId == profileId) {
                prefs[Keys.PROFILE_NAME] = cleaned
                prefs[Keys.PROFILE_COLOR] = color.key
            }
        }
    }

    suspend fun addProfile(name: String, color: ProfileColorOption): UserProfile {
        val cleaned = name.trim().take(24).ifEmpty { "Profile" }
        val newProfile = UserProfile(
            id = "profile_${UUID.randomUUID().toString().take(8)}",
            name = cleaned,
            colorKey = color.key,
            createdAt = System.currentTimeMillis()
        )
        dataStore.edit { prefs ->
            val currentList = parseProfiles(
                prefs[Keys.PROFILES_JSON],
                prefs[Keys.PROFILE_NAME] ?: "Flix Vision",
                prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
            )
            val updated = currentList + newProfile
            prefs[Keys.PROFILES_JSON] = encodeProfiles(updated)
            prefs[Keys.ACTIVE_PROFILE_ID] = newProfile.id
            prefs[Keys.PROFILE_NAME] = newProfile.name
            prefs[Keys.PROFILE_COLOR] = newProfile.colorKey
        }
        return newProfile
    }

    suspend fun switchProfile(profileId: String) {
        dataStore.edit { prefs ->
            val currentList = parseProfiles(
                prefs[Keys.PROFILES_JSON],
                prefs[Keys.PROFILE_NAME] ?: "Flix Vision",
                prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
            )
            val target = currentList.firstOrNull { it.id == profileId } ?: return@edit
            prefs[Keys.ACTIVE_PROFILE_ID] = target.id
            prefs[Keys.PROFILE_NAME] = target.name
            prefs[Keys.PROFILE_COLOR] = target.colorKey
        }
    }

    suspend fun deleteProfile(profileId: String): Boolean {
        var deleted = false
        dataStore.edit { prefs ->
            val currentList = parseProfiles(
                prefs[Keys.PROFILES_JSON],
                prefs[Keys.PROFILE_NAME] ?: "Flix Vision",
                prefs[Keys.PROFILE_COLOR] ?: ProfileColorOption.GREEN.key
            )
            if (currentList.size <= 1) return@edit
            val remaining = currentList.filterNot { it.id == profileId }
            if (remaining.size == currentList.size) return@edit
            deleted = true
            val currentActive = prefs[Keys.ACTIVE_PROFILE_ID]
            val nextActive = remaining.firstOrNull { it.id == currentActive } ?: remaining.first()
            prefs[Keys.PROFILES_JSON] = encodeProfiles(remaining)
            prefs[Keys.ACTIVE_PROFILE_ID] = nextActive.id
            prefs[Keys.PROFILE_NAME] = nextActive.name
            prefs[Keys.PROFILE_COLOR] = nextActive.colorKey
        }
        return deleted
    }

    suspend fun setDefaultServerId(serverId: String) {
        dataStore.edit { it[Keys.DEFAULT_SERVER_ID] = serverId }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setGlobalSearchEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GLOBAL_SEARCH] = enabled }
    }

    suspend fun setFavoriteSortOption(option: FavoriteSortOption) {
        dataStore.edit { it[Keys.FAVORITE_SORT] = option.key }
    }

    suspend fun restoreAll(preferences: UserPreferences) {
        val safeProfiles = preferences.profiles.ifEmpty {
            listOf(
                UserProfile(
                    id = "default_profile",
                    name = preferences.profileName.ifBlank { "Flix Vision" },
                    colorKey = preferences.profileColor.key
                )
            )
        }
        val active = safeProfiles.firstOrNull { it.id == preferences.activeProfileId } ?: safeProfiles.first()
        dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = preferences.language.code
            prefs[Keys.APP_THEME] = preferences.appTheme.key
            prefs[Keys.IMMERSIVE_MODE] = preferences.immersiveMode
            prefs[Keys.PROFILES_JSON] = encodeProfiles(safeProfiles)
            prefs[Keys.ACTIVE_PROFILE_ID] = active.id
            prefs[Keys.PROFILE_NAME] = active.name
            prefs[Keys.PROFILE_COLOR] = active.colorKey
            prefs[Keys.DEFAULT_SERVER_ID] = preferences.defaultServerId
            prefs[Keys.AUTO_PLAY_NEXT] = preferences.autoPlayNextEpisode
            prefs[Keys.GLOBAL_SEARCH] = preferences.globalSearchEnabled
            prefs[Keys.FAVORITE_SORT] = preferences.favoriteSortOption.key
        }
    }
}
