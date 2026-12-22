package ai.antigem.ui.components

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LauncherIconPreset(
    val aliasClass: String,
    val label: String,
    val subtitle: String,
    val previewDrawable: Int?
) {
    DEFAULT(
        aliasClass = "ai.antigem.DefaultLauncherAlias",
        label = "AntiGem Mod",
        subtitle = "Default icon & name",
        previewDrawable = null
    ),
    BONGO(
        aliasClass = "ai.antigem.BongoLauncherAlias",
        label = "Bongo IDE",
        subtitle = "Bongo Cat icon",
        previewDrawable = ai.antigem.R.drawable.ic_launcher_bongo
    ),
    CYBER(
        aliasClass = "ai.antigem.CyberLauncherAlias",
        label = "Cyber Code",
        subtitle = "Neon </> web dev icon",
        previewDrawable = ai.antigem.R.drawable.ic_launcher_cyber
    ),
    MINIMAL(
        aliasClass = "ai.antigem.MinimalLauncherAlias",
        label = "Studio",
        subtitle = "Minimal dark spark icon",
        previewDrawable = ai.antigem.R.drawable.ic_launcher_minimal
    ),
}

object AppLauncherIconManager {

    fun currentPreset(context: Context): LauncherIconPreset {
        val pm = context.packageManager
        val pkg = context.packageName
        for (preset in LauncherIconPreset.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, preset.aliasClass))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return preset
        }
        return LauncherIconPreset.DEFAULT
    }

    /**
     * Switches the active launcher activity-alias safely: enables the chosen alias first,
     * then disables the other aliases with DONT_KILL_APP so the launcher icon never disappears.
     */
    fun applyPreset(context: Context, target: LauncherIconPreset) {
        val pm = context.packageManager
        val pkg = context.packageName
        pm.setComponentEnabledSetting(
            ComponentName(pkg, target.aliasClass),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        for (preset in LauncherIconPreset.entries) {
            if (preset == target) continue
            pm.setComponentEnabledSetting(
                ComponentName(pkg, preset.aliasClass),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    suspend fun decodeSquareIcon(context: Context, uri: Uri, sizePx: Int = 256): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                } ?: return@runCatching null
                val side = minOf(raw.width, raw.height).coerceAtLeast(1)
                val x = (raw.width - side) / 2
                val y = (raw.height - side) / 2
                val cropped = Bitmap.createBitmap(raw, x, y, side, side)
                if (cropped !== raw) raw.recycle()
                val scaled = Bitmap.createScaledBitmap(cropped, sizePx, sizePx, true)
                if (scaled !== cropped) cropped.recycle()
                scaled
            }.getOrNull()
        }

    fun pinCustomShortcut(context: Context, label: String, iconBitmap: Bitmap?): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val safeLabel = label.trim().ifEmpty { "AntiGem Mod" }
        val launchIntent = Intent(context, ai.antigem.MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val icon = if (iconBitmap != null) {
            IconCompat.createWithAdaptiveBitmap(iconBitmap)
        } else {
            IconCompat.createWithResource(context, ai.antigem.R.mipmap.ic_launcher)
        }
        val info = ShortcutInfoCompat.Builder(context, "custom_mod_${System.currentTimeMillis()}")
            .setShortLabel(safeLabel)
            .setLongLabel(safeLabel)
            .setIcon(icon)
            .setIntent(launchIntent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }
}

@Composable
fun AppIconNameDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(AppLauncherIconManager.currentPreset(context)) }
    var customName by remember { mutableStateOf("AntiGem Mod") }
    var customBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val pickImage = rememberFilePickerLauncher(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = AppLauncherIconManager.decodeSquareIcon(context, uri)
                if (bmp != null) {
                    customBitmap = bmp
                } else {
                    Toast.makeText(context, "Could not load image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("App Icon & Name") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Launcher icon & name preset",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                LauncherIconPreset.entries.forEach { preset ->
                    val isSelected = preset == selected
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                shape = shape
                            )
                            .clickable {
                                if (selected != preset) {
                                    AppLauncherIconManager.applyPreset(context, preset)
                                    selected = preset
                                    Toast.makeText(
                                        context,
                                        "Switched to ${preset.label} (launcher may take a few seconds to refresh)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            if (preset.previewDrawable != null) {
                                Image(
                                    painter = painterResource(preset.previewDrawable),
                                    contentDescription = preset.label,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                AppIconImage(
                                    contentDescription = preset.label,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(preset.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RadioButton(selected = isSelected, onClick = null)
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 4.dp))

                Text(
                    "Custom Home Screen Icon (any image + any name)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = customBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Custom icon",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            AppIconImage(
                                contentDescription = "Default icon",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Custom app name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Pick image") }

                    Button(
                        onClick = {
                            val ok = AppLauncherIconManager.pinCustomShortcut(context, customName, customBitmap)
                            Toast.makeText(
                                context,
                                if (ok) "Home screen icon requested!" else "Launcher does not support pinned shortcuts",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Pin to Home") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
