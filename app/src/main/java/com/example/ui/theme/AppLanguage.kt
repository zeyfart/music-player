package com.example.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

/**
 * Supported world languages. English is the default startup language;
 * users in any region can switch immediately inside the app.
 */
enum class AppLanguageOption(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val flagEmoji: String,
    val isRtl: Boolean = false
) {
    ENGLISH("en", "English", "English", "🇺🇸"),
    TURKISH("tr", "Türkçe", "Turkish", "🇹🇷"),
    SPANISH("es", "Español", "Spanish", "🇪🇸"),
    GERMAN("de", "Deutsch", "German", "🇩🇪"),
    FRENCH("fr", "Français", "French", "🇫🇷"),
    ITALIAN("it", "Italiano", "Italian", "🇮🇹"),
    PORTUGUESE("pt", "Português", "Portuguese", "🇧🇷"),
    RUSSIAN("ru", "Русский", "Russian", "🇷🇺"),
    ARABIC("ar", "العربية", "Arabic", "🇸🇦", isRtl = true),
    CHINESE("zh", "中文 (简体)", "Chinese", "🇨🇳"),
    JAPANESE("ja", "日本語", "Japanese", "🇯🇵"),
    KOREAN("ko", "한국어", "Korean", "🇰🇷"),
    HINDI("hi", "हिन्दी", "Hindi", "🇮🇳"),
    INDONESIAN("id", "Bahasa Indonesia", "Indonesian", "🇮🇩"),
    DUTCH("nl", "Nederlands", "Dutch", "🇳🇱"),
    POLISH("pl", "Polski", "Polish", "🇵🇱"),
    UKRAINIAN("uk", "Українська", "Ukrainian", "🇺🇦"),
    AZERBAIJANI("az", "Azərbaycan dili", "Azerbaijani", "🇦🇿");

    companion object {
        fun fromCode(raw: String?): AppLanguageOption =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: ENGLISH
    }
}

val LocalAppLanguageOption = staticCompositionLocalOf { AppLanguageOption.ENGLISH }

private class LocalizedActivityContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

@Composable
fun ProvideAppLocale(
    languageOption: AppLanguageOption,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val localizedPair = remember(baseContext, languageOption) {
        val locale = Locale.forLanguageTag(languageOption.code)
        Locale.setDefault(locale)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val configContext = baseContext.createConfigurationContext(config)
        val wrapped = LocalizedActivityContextWrapper(baseContext, configContext.resources)
        wrapped to config
    }
    val layoutDirection = remember(languageOption) {
        if (languageOption.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    CompositionLocalProvider(
        LocalContext provides localizedPair.first,
        LocalConfiguration provides localizedPair.second,
        LocalLayoutDirection provides layoutDirection,
        LocalAppLanguageOption provides languageOption,
        content = content
    )
}
