package com.mikhaildezprofi.opentune.data
/**
 * Inactive until the owner registers an app and supplies approved credentials.
 * Never embed the SoundCloud Client Secret in the Android package.
 */
object SoundCloudConnector {
    const val isConfigured: Boolean = false
    const val setupMessage: String =
        "SoundCloud подключается после регистрации приложения и настройки OAuth 2.1 PKCE."
}