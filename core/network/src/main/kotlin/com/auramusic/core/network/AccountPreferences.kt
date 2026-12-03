package com.auramusic.core.network

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auramusic.core.model.ConnectedAccountsState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.accountDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_account_preferences"
)

/**
 * Persists YouTube Music cookie/account metadata and Spotify OAuth PKCE tokens
 * using Jetpack DataStore Preferences.
 */
@Singleton
class AccountPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val YTM_COOKIE = stringPreferencesKey("ytm_cookie")
        val YTM_ACCOUNT_NAME = stringPreferencesKey("ytm_account_name")
        val YTM_ACCOUNT_PHOTO_URL = stringPreferencesKey("ytm_account_photo_url")

        val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val SPOTIFY_TOKEN_EXPIRES_AT = longPreferencesKey("spotify_token_expires_at")
        val SPOTIFY_DISPLAY_NAME = stringPreferencesKey("spotify_display_name")
        val SPOTIFY_PKCE_VERIFIER = stringPreferencesKey("spotify_pkce_verifier")
        val SPOTIFY_CLIENT_ID = stringPreferencesKey("spotify_client_id")
    }

    private val dataStore: DataStore<Preferences>
        get() = context.accountDataStore

    val accountsState: Flow<ConnectedAccountsState> = dataStore.data.map { prefs ->
        val ytmCookie = prefs[Keys.YTM_COOKIE]?.takeIf { it.isNotBlank() }
        val ytmName = prefs[Keys.YTM_ACCOUNT_NAME]?.takeIf { it.isNotBlank() }
        val ytmPhoto = prefs[Keys.YTM_ACCOUNT_PHOTO_URL]?.takeIf { it.isNotBlank() }
        val spotifyToken = prefs[Keys.SPOTIFY_ACCESS_TOKEN]?.takeIf { it.isNotBlank() }
        val spotifyName = prefs[Keys.SPOTIFY_DISPLAY_NAME]?.takeIf { it.isNotBlank() }

        ConnectedAccountsState(
            youtubeMusicConnected = ytmCookie != null,
            youtubeMusicAccountName = ytmName,
            youtubeMusicAccountPhotoUrl = ytmPhoto,
            youtubeMusicCookiePresent = ytmCookie != null,
            spotifyConnected = spotifyToken != null,
            spotifyDisplayName = spotifyName,
            spotifyAccessToken = spotifyToken
        )
    }

    suspend fun getYtmCookie(): String? =
        dataStore.data.first()[Keys.YTM_COOKIE]?.takeIf { it.isNotBlank() }

    suspend fun setYtmAccount(cookie: String?, accountName: String?) {
        dataStore.edit { prefs ->
            if (cookie.isNullOrBlank()) {
                prefs.remove(Keys.YTM_COOKIE)
            } else {
                prefs[Keys.YTM_COOKIE] = cookie.trim()
            }
            if (accountName.isNullOrBlank()) {
                prefs.remove(Keys.YTM_ACCOUNT_NAME)
            } else {
                prefs[Keys.YTM_ACCOUNT_NAME] = accountName.trim()
            }
        }
    }

    suspend fun clearYtmAccount() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.YTM_COOKIE)
            prefs.remove(Keys.YTM_ACCOUNT_NAME)
        }
    }

    suspend fun getSpotifyAccessToken(): String? =
        dataStore.data.first()[Keys.SPOTIFY_ACCESS_TOKEN]?.takeIf { it.isNotBlank() }

    suspend fun getSpotifyRefreshToken(): String? =
        dataStore.data.first()[Keys.SPOTIFY_REFRESH_TOKEN]?.takeIf { it.isNotBlank() }

    suspend fun getSpotifyTokenExpiresAt(): Long =
        dataStore.data.first()[Keys.SPOTIFY_TOKEN_EXPIRES_AT] ?: 0L

    suspend fun getSpotifyClientId(): String? =
        dataStore.data.first()[Keys.SPOTIFY_CLIENT_ID]?.takeIf { it.isNotBlank() }

    suspend fun setSpotifyTokens(
        accessToken: String,
        refreshToken: String?,
        expiresInSeconds: Long,
        displayName: String? = null,
        clientId: String? = null
    ) {
        val expiresAt = System.currentTimeMillis() + (expiresInSeconds * 1000L) - 30_000L
        dataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_ACCESS_TOKEN] = accessToken
            if (!refreshToken.isNullOrBlank()) {
                prefs[Keys.SPOTIFY_REFRESH_TOKEN] = refreshToken
            }
            prefs[Keys.SPOTIFY_TOKEN_EXPIRES_AT] = expiresAt
            if (!displayName.isNullOrBlank()) {
                prefs[Keys.SPOTIFY_DISPLAY_NAME] = displayName
            }
            if (!clientId.isNullOrBlank()) {
                prefs[Keys.SPOTIFY_CLIENT_ID] = clientId
            }
        }
    }

    suspend fun clearSpotifyAccount() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            prefs.remove(Keys.SPOTIFY_REFRESH_TOKEN)
            prefs.remove(Keys.SPOTIFY_TOKEN_EXPIRES_AT)
            prefs.remove(Keys.SPOTIFY_DISPLAY_NAME)
            prefs.remove(Keys.SPOTIFY_PKCE_VERIFIER)
        }
    }

    suspend fun savePkceVerifier(verifier: String, clientId: String? = null) {
        dataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_PKCE_VERIFIER] = verifier
            if (!clientId.isNullOrBlank()) {
                prefs[Keys.SPOTIFY_CLIENT_ID] = clientId
            }
        }
    }

    suspend fun consumePkceVerifier(): String? {
        val verifier = dataStore.data.first()[Keys.SPOTIFY_PKCE_VERIFIER]
        dataStore.edit { prefs ->
            prefs.remove(Keys.SPOTIFY_PKCE_VERIFIER)
        }
        return verifier?.takeIf { it.isNotBlank() }
    }
}
