package ai.antigem.ui.settings.appearance

import ai.antigem.ui.settings.*
import ai.antigem.ui.settings.SettingsSection.*
import ai.antigem.ui.settings.home.SettingsHomeIcons
import ai.antigem.ui.settings.home.homeAccents
import androidx.compose.runtime.*

@Composable
internal fun AppearancePage(open: (SettingsSection) -> Unit) {
    val (blue, green, amber, orange, violet) = homeAccents()
    var showBongoCat by remember { mutableStateOf(false) }
    var showAppIconName by remember { mutableStateOf(false) }
    with(SettingsHomeIcons) {
        SettingsRowList(listOf(
            listOf(
                SettingsRowItem(Theme, orange, THEMES.title) { open(THEMES) },
                SettingsRowItem(TextSize, green, TEXT_SIZE.title) { open(TEXT_SIZE) },
                SettingsRowItem(Font, violet, CUSTOM_FONTS.title) { open(CUSTOM_FONTS) },
                SettingsRowItem(Wallpaper, amber, CHAT_WALLPAPER.title) { open(CHAT_WALLPAPER) },
                SettingsRowItem(Glass, blue, GLASS_MOTION.title) { open(GLASS_MOTION) }
            ),
            listOf(
                SettingsRowItem(Paw, amber, PETS.title) { open(PETS) },
                SettingsRowItem(Paw, orange, "Bongo Cat") { showBongoCat = true },
                SettingsRowItem(Theme, violet, "App Icon & Name") { showAppIconName = true }
            )
        ))
    }
    if (showBongoCat) {
        ai.antigem.ui.components.BongoCatSettingsDialog(onDismiss = { showBongoCat = false })
    }
    if (showAppIconName) {
        ai.antigem.ui.components.AppIconNameDialog(onDismiss = { showAppIconName = false })
    }
}

