package org.futo.inputmethod.latin.uix.theme.selector

/*
 * "Theme color" on the Themes page: automatic, a preset swatch or any color.
 * Ported from Expressive Keyboard (MIT), the palette section of EK:SettingsAppearance.kt and ColorPickerDialog
 * in EK:SettingsComponents.kt (without the brightness slider: a seed color's brightness has no effect).
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.SettingsRadius
import org.futo.inputmethod.latin.uix.settings.settingsCardColor
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.theme.ThemeColorSwatches
import org.futo.inputmethod.latin.uix.theme.ThemeSeedColorSetting
import org.futo.inputmethod.latin.uix.theme.seedColorScheme
import org.futo.inputmethod.latin.uix.theme.themeUsesSeedColor

private fun hexOf(argb: Int) = String.format("%06X", argb and 0xFFFFFF)

private fun hsl(h: Float, s: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))

/**
 * [onColorPicked] is called after a color is chosen, so the caller can switch to a theme that uses it if
 * [currentTheme] has a fixed palette.
 */
@Composable
fun ThemeColorSection(currentTheme: String, onColorPicked: () -> Unit) {
    val seed = useDataStore(ThemeSeedColorSetting)
    // A fixed-palette theme ignores the color, so nothing is shown as chosen then
    val active = themeUsesSeedColor(currentTheme)
    var picking by rememberSaveable { mutableStateOf(false) }

    fun pick(argb: Int) {
        seed.setValue(argb)
        onColorPicked()
    }

    Column {
        ScreenTitle(stringResource(R.string.theme_color_title))
        Surface(
            color = settingsCardColor(),
            shape = RoundedCornerShape(SettingsRadius.Card),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemeColorSwatches.forEach { argb ->
                        ColorDot(argb, selected = active && seed.value == argb) { pick(argb) }
                    }
                    // A color from the picker that isn't one of the swatches
                    if (seed.value != 0 && seed.value !in ThemeColorSwatches) {
                        ColorDot(seed.value, selected = active) { pick(seed.value) }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Two chips of the same shape: one is selected whenever its option is in effect
                    FilterChip(
                        selected = seed.value == 0,
                        onClick = { seed.setValue(0) },
                        label = { Text(stringResource(R.string.theme_color_automatic)) },
                        shape = CircleShape,
                    )
                    FilterChip(
                        selected = active && seed.value != 0 && seed.value !in ThemeColorSwatches,
                        onClick = { picking = true },
                        label = { Text(stringResource(R.string.theme_color_any)) },
                        shape = CircleShape,
                    )
                }
                Text(
                    stringResource(R.string.theme_color_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (picking) {
        ColorPickerDialog(
            initial = if (seed.value == 0) ThemeColorSwatches.first() else seed.value,
            onDismiss = { picking = false },
            onPick = {
                picking = false
                pick(it)
            }
        )
    }
}

@Composable
private fun ColorDot(argb: Int, selected: Boolean, onClick: () -> Unit) {
    val color = Color(argb)
    val description = stringResource(R.string.theme_color_description, "#" + hexOf(argb))
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = if (color.luminance() > 0.42f) Color.Black else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradientSlider(label: String, value: Float, range: Float, colors: List<Color>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..range,
            track = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(colors))
                )
            },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
private fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { ColorUtils.colorToHSL(initial, it) } }
    var argb by remember { mutableIntStateOf(initial) }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var hex by remember { mutableStateOf(hexOf(initial)) }

    fun fromSliders() {
        argb = ColorUtils.HSLToColor(floatArrayOf(hue.coerceIn(0f, 359.9f), saturation, 0.5f))
        hex = hexOf(argb)
    }

    val preview = seedColorScheme(Color(argb), dark = isSystemInDarkTheme())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.theme_color_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // What the keyboard will get from this color, not the color itself
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        preview.primary, preview.primaryContainer,
                        preview.secondaryContainer, preview.surfaceContainerHighest
                    ).forEach {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(SettingsRadius.Medium))
                                .background(it)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(SettingsRadius.Medium))
                        )
                    }
                }
                GradientSlider(
                    stringResource(R.string.theme_color_hue), hue, 360f,
                    remember { (0..6).map { hsl((it * 60f) % 360f, 1f, 0.5f) } }
                ) {
                    hue = it
                    fromSliders()
                }
                GradientSlider(
                    stringResource(R.string.theme_color_saturation), saturation, 1f,
                    listOf(hsl(hue.coerceIn(0f, 359.9f), 0f, 0.5f), hsl(hue.coerceIn(0f, 359.9f), 1f, 0.5f))
                ) {
                    saturation = it
                    fromSliders()
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { text ->
                        val clean = text.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        hex = clean
                        if (clean.length == 6) {
                            argb = (0xFF000000 or clean.toLong(16)).toInt()
                            val typed = FloatArray(3)
                            ColorUtils.colorToHSL(argb, typed)
                            hue = typed[0]
                            saturation = typed[1]
                        }
                    },
                    prefix = { Text("#") },
                    label = { Text(stringResource(R.string.theme_color_hex)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.theme_color_brightness_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = { onPick(argb) }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
