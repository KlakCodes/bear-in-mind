package com.example.bearinmind.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.bearinmind.BuildConfig
import com.example.bearinmind.Graph
import com.example.bearinmind.R
import com.example.bearinmind.data.AppSettings
import com.example.bearinmind.data.ColourSource
import com.example.bearinmind.data.Profile
import com.example.bearinmind.data.ThemeMode
import com.example.bearinmind.data.useDarkTheme
import com.example.bearinmind.ui.theme.BearShapes
import com.example.bearinmind.ui.theme.bearColorScheme
import com.example.bearinmind.ui.theme.supportsDynamicColor
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(profile: Profile?, onSignOut: () -> Unit) {
    val repo = Graph.settingsRepository
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var confirmSignOut by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.displayMedium) }
        item { AccountCard(profile) }

        item { SectionHeading("Colours") }
        item {
            ColourCards(
                // Without wallpaper colour support the app always uses the bear palette, so show that as chosen
                selected = if (supportsDynamicColor) settings.colourSource else ColourSource.Bear,
                darkTheme = settings.useDarkTheme(isSystemInDarkTheme()),
                onSelect = { scope.launch { repo.setColourSource(it) } },
            )
        }

        item { SectionHeading("Appearance") }
        item { ThemeModeButtons(selected = settings.themeMode, onSelect = { scope.launch { repo.setThemeMode(it) } }) }

        item { SectionHeading("More") }
        item {
            SettingsRow(
                icon = Icons.Filled.Notifications,
                title = "Notifications",
                subtitle = "Sound, vibration and banners",
                onClick = {
                    context.startActivity(
                        Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                },
            )
        }
        item {
            SettingsRow(
                icon = Icons.Filled.Info,
                title = "About Bear In Mind",
                subtitle = "Version ${BuildConfig.VERSION_NAME}",
                onClick = null,
            )
        }
        item {
            TextButton(
                onClick = { confirmSignOut = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Sign out", style = MaterialTheme.typography.titleLarge)
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("This phone will stop getting reminders until you sign in again.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountCard(profile: Profile?) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BearShapes.Card)
            .background(colors.secondaryContainer)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .background(colors.secondary.copy(alpha = 0.25f), MaterialShapes.Sunny.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_bear), contentDescription = null, modifier = Modifier.size(32.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                profile?.name ?: "…",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSecondaryContainer,
            )
            Text(
                if (profile != null) "Signed in with Google · code ${profile.friendCode}" else "Signed in with Google",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun ColourCards(selected: ColourSource, darkTheme: Boolean, onSelect: (ColourSource) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    // Each card previews its own palette in the current light/dark mode
    val bearSwatches = bearColorScheme(dynamic = false, dark = darkTheme, context = context).swatches()
    val wallpaperSwatches = if (supportsDynamicColor) {
        bearColorScheme(dynamic = true, dark = darkTheme, context = context).swatches()
    } else {
        List(3) { colors.outlineVariant }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ColourCard(
            label = "Bear In Mind",
            description = "Honey and brown, from the icon",
            swatches = bearSwatches,
            selected = selected == ColourSource.Bear,
            enabled = true,
            onClick = { onSelect(ColourSource.Bear) },
            modifier = Modifier.weight(1f),
        )
        ColourCard(
            label = "Wallpaper",
            description = if (supportsDynamicColor) "Material You colours from your wallpaper" else "Needs Android 12 or newer",
            swatches = wallpaperSwatches,
            selected = selected == ColourSource.Wallpaper,
            enabled = supportsDynamicColor,
            onClick = { onSelect(ColourSource.Wallpaper) },
            modifier = Modifier.weight(1f),
        )
    }
}

private fun ColorScheme.swatches() = listOf(primary, secondary, tertiary)

@Composable
private fun ColourCard(
    label: String,
    description: String,
    swatches: List<Color>,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(BearShapes.Card)
            .background(if (selected) colors.secondaryContainer else colors.surfaceContainerLow)
            .then(if (selected) Modifier.border(2.dp, colors.primary, BearShapes.Card) else Modifier)
            // The whole card is the touch target; role + selected make TalkBack read it as a radio option
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .alpha(if (enabled) 1f else 0.38f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                swatches.forEach { swatch ->
                    Box(Modifier.size(28.dp).background(swatch, CircleShape))
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.titleLarge,
                color = if (selected) colors.onSecondaryContainer else colors.onSurface,
            )
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(24.dp)
                    .background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeModeButtons(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val modes = ThemeMode.entries
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        modes.forEachIndexed { index, mode ->
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = { onSelect(mode) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(mode.name, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BearShapes.Row)
            .background(colors.surfaceContainerLow)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(colors.surfaceContainerHigh, BearShapes.Squircle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}
