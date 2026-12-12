package org.futo.inputmethod.latin.uix.settings

/*
 * Material 3 Expressive building blocks for the settings app: grouped cards with a small corner radius
 * between rows and a large one on the outside, corners that swell while pressed, shape badges for icons.
 * Ported from Expressive Keyboard (MIT), EK:SettingsComponents.kt (GroupItem, SettingsSection, IconBadge,
 * InfoCard, CategoryTile).
 *
 * Keyboard themes only define a handful of surface colors, so card colors are derived from those rather
 * than from the M3 container roles (which would fall back to unrelated defaults).
 */

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.futo.inputmethod.latin.uix.theme.accentShapeOrNull
import org.futo.inputmethod.latin.uix.theme.expressiveShapeBackground

/** The corner radii used across the settings app. Use one of these rather than a new number. */
object SettingsRadius {
    /** Rows inside a group, and the small keys in previews. */
    val Inner = 4.dp
    /** Swatches and other small selectable things. */
    val Small = 12.dp
    /** Buttons and options sitting inside a card. */
    val Medium = 16.dp
    /** Cards, groups of rows, tiles. */
    val Card = 24.dp
    /** Text fields, large buttons, dialogs, and the corner of a pressed card. */
    val Large = 28.dp
    /** Big pill surfaces. */
    val Sheet = 48.dp
}

/** True while composing inside a [SettingsGroup]; rows then use the small inner corner radius. */
val LocalSettingsInGroup = compositionLocalOf { false }

/** Color of a settings row: between the page surface and the theme's strongest surface. */
@Composable
fun settingsCardColor(): Color {
    val cs = MaterialTheme.colorScheme
    return lerp(cs.surface, cs.surfaceContainerHighest, 0.5f)
}

/** Corner radius that can be animated without recomposing: the radius is read when the layer is drawn. */
fun Modifier.roundedLayer(radius: () -> Dp): Modifier = graphicsLayer {
    shape = RoundedCornerShape(radius())
    clip = true
}

/** A run of rows: large rounded corners on the outside, 2 dp between rows, small corners inside. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalSettingsInGroup provides true) {
        Column(
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(SettingsRadius.Card)),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

/** A [SettingsGroup] unless we are already inside one (groups don't nest). */
@Composable
fun OptionalSettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    if (LocalSettingsInGroup.current) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    } else {
        SettingsGroup(content = content)
    }
}

/**
 * One row of settings. Press makes the corners swell (M3 Expressive shape morph). Outside of a
 * [SettingsGroup] the row is a standalone rounded card.
 */
@Composable
fun SettingsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    color: Color = settingsCardColor(),
    content: @Composable () -> Unit,
) {
    val inGroup = LocalSettingsInGroup.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // A lone card matches the outer corners of a group; rows inside a group are nearly square
    val rest = if (inGroup) SettingsRadius.Inner else SettingsRadius.Card
    val corner = animateDpAsState(
        if (pressed && onClick != null) SettingsRadius.Large else rest,
        spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "settingsCorner"
    )
    Box(
        modifier
            .then(if (inGroup) Modifier else Modifier.padding(horizontal = 16.dp, vertical = 1.dp))
            .fillMaxWidth()
            .roundedLayer { corner.value }
            .background(color)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    onClick = onClick
                ) else Modifier
            )
    ) { content() }
}

/**
 * Icon badge: the user's accent shape (or a circle when shapes are off) filled with [container].
 * [content] is drawn centered on top.
 */
@Composable
fun ShapeBadge(
    container: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    rotation: Float = 0f,
    content: @Composable () -> Unit,
) {
    val shape = accentShapeOrNull()
    val rot by animateFloatAsState(rotation, spring(dampingRatio = 0.5f, stiffness = 300f), label = "badgeRot")
    Box(
        modifier
            .size(size)
            .then(
                if (shape != null) Modifier.expressiveShapeBackground(shape, container) { rot }
                else Modifier.clip(CircleShape).background(container)
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}
