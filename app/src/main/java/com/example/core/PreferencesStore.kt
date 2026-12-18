package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.NodexThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nodexDataStore: DataStore<Preferences> by preferencesDataStore(name = "nodex_settings")

data class CustomAiProviderConfig(
    val useCustomProvider: Boolean = false,
    val providerName: String = "OpenAI Compatible",
    val endpoint: String = "https://api.openai.com/v1/chat/completions",
    val apiKey: String = "",
    val model: String = "gpt-4o-mini",
    val temperature: Float = 0.4f,
    val customHeadersJson: String = "{}"
)

data class NodexSettings(
    val dontShowWhatsAppSplash: Boolean = false,
    val hasSeenTutorial: Boolean = false,
    val themeMode: NodexThemeMode = NodexThemeMode.DARK,
    val customTheme: CustomThemeConfig = CustomThemeConfig(),
    val editorFontSizeSp: Float = 13f,
    val tabSize: Int = 4,
    val showLineNumbers: Boolean = true,
    val showMiniMap: Boolean = true,
    val autoIndent: Boolean = true,
    val autoSave: Boolean = true,
    val autoBackup: Boolean = true,
    val wordWrap: Boolean = false,
    val buildNotifications: Boolean = true,
    val vaultPinHash: String = "",
    val aiConfig: CustomAiProviderConfig = CustomAiProviderConfig(),
    val installedExtensions: Set<String> = setOf("ext_kotlin_lang", "ext_markdown_gfm", "ext_git_lens"),
    val bookmarkedPaths: Set<String> = emptySet(),
    val recentFiles: List<String> = emptyList()
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val DONT_SHOW_WA_SPLASH = booleanPreferencesKey("dont_show_wa_splash")
        val HAS_SEEN_TUTORIAL = booleanPreferencesKey("has_seen_tutorial")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CUSTOM_PRIMARY = longPreferencesKey("custom_primary")
        val CUSTOM_SECONDARY = longPreferencesKey("custom_secondary")
        val CUSTOM_BG = longPreferencesKey("custom_bg")
        val CUSTOM_SURFACE = longPreferencesKey("custom_surface")
        val CUSTOM_IS_DARK = booleanPreferencesKey("custom_is_dark")
        val FONT_SIZE = floatPreferencesKey("editor_font_size")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val LINE_NUMBERS = booleanPreferencesKey("line_numbers")
        val MINI_MAP = booleanPreferencesKey("mini_map")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val BUILD_NOTIFS = booleanPreferencesKey("build_notifs")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val USE_CUSTOM_AI = booleanPreferencesKey("use_custom_ai")
        val AI_PROVIDER_NAME = stringPreferencesKey("ai_provider_name")
        val AI_ENDPOINT = stringPreferencesKey("ai_endpoint")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_TEMP = floatPreferencesKey("ai_temp")
        val AI_HEADERS = stringPreferencesKey("ai_headers")
        val EXTENSIONS = stringSetPreferencesKey("installed_extensions")
        val BOOKMARKS = stringSetPreferencesKey("bookmarked_paths")
        val RECENTS = stringPreferencesKey("recent_files_pipe")
    }

    val settingsFlow: Flow<NodexSettings> = context.nodexDataStore.data.map { prefs ->
        val mode = enumValues<NodexThemeMode>().firstOrNull { it.name == prefs[Keys.THEME_MODE] }
            ?: NodexThemeMode.DARK
        val recentRaw = prefs[Keys.RECENTS].orEmpty()
        NodexSettings(
            dontShowWhatsAppSplash = prefs[Keys.DONT_SHOW_WA_SPLASH] ?: false,
            hasSeenTutorial = prefs[Keys.HAS_SEEN_TUTORIAL] ?: false,
            themeMode = mode,
            customTheme = CustomThemeConfig(
                primaryHex = prefs[Keys.CUSTOM_PRIMARY] ?: 0xFF6A9FB5,
                secondaryHex = prefs[Keys.CUSTOM_SECONDARY] ?: 0xFF747BB8,
                backgroundHex = prefs[Keys.CUSTOM_BG] ?: 0xFF141820,
                surfaceHex = prefs[Keys.CUSTOM_SURFACE] ?: 0xFF1B202B,
                isDark = prefs[Keys.CUSTOM_IS_DARK] ?: true
            ),
            editorFontSizeSp = prefs[Keys.FONT_SIZE] ?: 13f,
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            showLineNumbers = prefs[Keys.LINE_NUMBERS] ?: true,
            showMiniMap = prefs[Keys.MINI_MAP] ?: true,
            autoIndent = prefs[Keys.AUTO_INDENT] ?: true,
            autoSave = prefs[Keys.AUTO_SAVE] ?: true,
            autoBackup = prefs[Keys.AUTO_BACKUP] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            buildNotifications = prefs[Keys.BUILD_NOTIFS] ?: true,
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH].orEmpty(),
            aiConfig = CustomAiProviderConfig(
                useCustomProvider = prefs[Keys.USE_CUSTOM_AI] ?: false,
                providerName = prefs[Keys.AI_PROVIDER_NAME] ?: "OpenAI Compatible",
                endpoint = prefs[Keys.AI_ENDPOINT] ?: "https://api.openai.com/v1/chat/completions",
                apiKey = prefs[Keys.AI_API_KEY].orEmpty(),
                model = prefs[Keys.AI_MODEL] ?: "gpt-4o-mini",
                temperature = prefs[Keys.AI_TEMP] ?: 0.4f,
                customHeadersJson = prefs[Keys.AI_HEADERS] ?: "{}"
            ),
            installedExtensions = prefs[Keys.EXTENSIONS]
                ?: setOf("ext_kotlin_lang", "ext_markdown_gfm", "ext_git_lens"),
            bookmarkedPaths = prefs[Keys.BOOKMARKS] ?: emptySet(),
            recentFiles = if (recentRaw.isBlank()) emptyList() else recentRaw.split("|").filter { it.isNotBlank() }
        )
    }

    suspend fun setDontShowWhatsAppSplash(hide: Boolean) {
        context.nodexDataStore.edit { it[Keys.DONT_SHOW_WA_SPLASH] = hide }
    }

    suspend fun setTutorialSeen(seen: Boolean) {
        context.nodexDataStore.edit { it[Keys.HAS_SEEN_TUTORIAL] = seen }
    }

    suspend fun setThemeMode(mode: NodexThemeMode) {
        context.nodexDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun saveCustomTheme(config: CustomThemeConfig) {
        context.nodexDataStore.edit {
            it[Keys.THEME_MODE] = NodexThemeMode.CUSTOM.name
            it[Keys.CUSTOM_PRIMARY] = config.primaryHex
            it[Keys.CUSTOM_SECONDARY] = config.secondaryHex
            it[Keys.CUSTOM_BG] = config.backgroundHex
            it[Keys.CUSTOM_SURFACE] = config.surfaceHex
            it[Keys.CUSTOM_IS_DARK] = config.isDark
        }
    }

    suspend fun updateEditorSettings(
        fontSizeSp: Float? = null,
        tabSize: Int? = null,
        showLineNumbers: Boolean? = null,
        showMiniMap: Boolean? = null,
        autoIndent: Boolean? = null,
        autoSave: Boolean? = null,
        autoBackup: Boolean? = null,
        wordWrap: Boolean? = null,
        buildNotifications: Boolean? = null
    ) {
        context.nodexDataStore.edit { prefs ->
            fontSizeSp?.let { prefs[Keys.FONT_SIZE] = it }
            tabSize?.let { prefs[Keys.TAB_SIZE] = it }
            showLineNumbers?.let { prefs[Keys.LINE_NUMBERS] = it }
            showMiniMap?.let { prefs[Keys.MINI_MAP] = it }
            autoIndent?.let { prefs[Keys.AUTO_INDENT] = it }
            autoSave?.let { prefs[Keys.AUTO_SAVE] = it }
            autoBackup?.let { prefs[Keys.AUTO_BACKUP] = it }
            wordWrap?.let { prefs[Keys.WORD_WRAP] = it }
            buildNotifications?.let { prefs[Keys.BUILD_NOTIFS] = it }
        }
    }

    suspend fun saveVaultPinHash(hash: String) {
        context.nodexDataStore.edit { it[Keys.VAULT_PIN_HASH] = hash }
    }

    suspend fun saveAiProviderConfig(config: CustomAiProviderConfig) {
        context.nodexDataStore.edit {
            it[Keys.USE_CUSTOM_AI] = config.useCustomProvider
            it[Keys.AI_PROVIDER_NAME] = config.providerName
            it[Keys.AI_ENDPOINT] = config.endpoint
            it[Keys.AI_API_KEY] = config.apiKey
            it[Keys.AI_MODEL] = config.model
            it[Keys.AI_TEMP] = config.temperature
            it[Keys.AI_HEADERS] = config.customHeadersJson
        }
    }

    suspend fun toggleExtension(extensionId: String) {
        context.nodexDataStore.edit { prefs ->
            val current = prefs[Keys.EXTENSIONS]
                ?: setOf("ext_kotlin_lang", "ext_markdown_gfm", "ext_git_lens")
            prefs[Keys.EXTENSIONS] = if (extensionId in current) current - extensionId else current + extensionId
        }
    }

    suspend fun toggleBookmark(path: String) {
        context.nodexDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS] ?: emptySet()
            prefs[Keys.BOOKMARKS] = if (path in current) current - path else current + path
        }
    }

    suspend fun recordRecentFile(path: String) {
        context.nodexDataStore.edit { prefs ->
            val existing = prefs[Keys.RECENTS].orEmpty().split("|").filter { it.isNotBlank() && it != path }
            val updated = (listOf(path) + existing).take(15)
            prefs[Keys.RECENTS] = updated.joinToString("|")
        }
    }
}
