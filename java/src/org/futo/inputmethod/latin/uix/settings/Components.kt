package org.futo.inputmethod.latin.uix.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.LineHeightStyle
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.spring
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.LocalNavController
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.getSettingBlocking
import org.futo.inputmethod.latin.uix.theme.Typography
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import kotlin.math.pow

/**
 * Where a settings page keeps the title of its fixed top bar. A [ScreenTitle] with a back button hands its
 * title to this slot instead of drawing itself, so the bar stays put while the page scrolls.
 */
val LocalPageHeader = compositionLocalOf<MutableState<String?>?> { null }

/** The large Expressive page title with a tonal back button. */
@Composable
fun PageTitleBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalIconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Navigate back"
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.0f)
        )
    }
}

/**
 * Page title (with [showBack]) or section label (without). The page title becomes the page's fixed top bar
 * (see [LocalPageHeader]), or is drawn in place where there is none; a section label is the small
 * primary-colored caption above a group.
 */
@Composable
fun ScreenTitle(title: String, showBack: Boolean = false, navController: NavHostController? = LocalNavController.current ?: rememberNavController()) {
    if(showBack) {
        val header = LocalPageHeader.current
        if(header != null) {
            SideEffect { header.value = title }
        } else {
            PageTitleBar(title) { navController!!.navigateUp() }
        }
    } else {
        val inGroup = LocalSettingsInGroup.current
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.15.sp),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if(inGroup) 16.dp else 32.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)
        )
    }
}

@Composable
fun ScreenTitleWithIcon(title: String, painter: Painter) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ShapeBadge(MaterialTheme.colorScheme.primaryContainer) {
            Icon(painter, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Rounded info card with a badge icon, in the spirit of Expressive's InfoCard. */
@Composable
private fun TipCard(
    text: String,
    icon: ImageVector,
    container: Color,
    onContainer: Color,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(SettingsRadius.Card))
            .background(container)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(onContainer.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = onContainer, modifier = Modifier.size(20.dp))
        }
        Text(
            text,
            style = Typography.Body.RegularMl,
            color = onContainer,
            modifier = Modifier.weight(1.0f)
        )
    }
}

@Composable
@Preview
fun Tip(text: String = "This is an example tip") {
    TipCard(
        text, Icons.Default.Info,
        MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer
    )
}

@Composable
@Preview
fun WarningTip(text: String = "This is an example tip") {
    TipCard(
        text, Icons.Default.Warning,
        MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer
    )
}

@Composable
fun SpacedColumn(gap: Dp, modifier: Modifier = Modifier, horizontalAlignment: Alignment.Horizontal = Alignment.Start, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = horizontalAlignment) {
        content()
    }
}


@Composable
fun SettingItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    disabled: Boolean = false,
    subcontent: (@Composable () -> Unit)? = null,
    compact: Boolean = false,
    onSubmenuNavigate: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val textColor = when(LocalContentColor.current) {
        MaterialTheme.colorScheme.onPrimary,
        MaterialTheme.colorScheme.onSecondary,
        MaterialTheme.colorScheme.onTertiary -> LocalContentColor.current

        else -> MaterialTheme.colorScheme.onSurface
    }

    val subTextColor = when(textColor) {
        MaterialTheme.colorScheme.onPrimary,
        MaterialTheme.colorScheme.onSecondary,
        MaterialTheme.colorScheme.onTertiary -> textColor.copy(alpha = 0.78f)

        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Drawn on a colored accent surface (the content color is an "on accent" one): no card around it
    val onAccentSurface = LocalContentColor.current.let {
        it == MaterialTheme.colorScheme.onPrimary ||
                it == MaterialTheme.colorScheme.onSecondary ||
                it == MaterialTheme.colorScheme.onTertiary
    }

    // The whole card is clickable, except when there is a separate submenu button: then the left part
    // navigates and the right part (the content) does its own thing.
    val cardClick: (() -> Unit)? = when {
        onSubmenuNavigate != null -> null
        onClick != null -> onClick
        else -> null
    }

    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(0.dp, if(compact) { 52.dp } else { 64.dp })
                .height(intrinsicSize = IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier
                    .weight(1.0f)
                    .fillMaxHeight()
                    .let {
                        if(onSubmenuNavigate != null) {
                            it.clickable(enabled = !disabled, onClick = { onSubmenuNavigate() })
                        } else it
                    }
                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier.width(48.dp).alpha(if (disabled) 0.5f else 1.0f),
                        contentAlignment = Alignment.Center
                    ) {
                        icon()
                    }
                    Spacer(Modifier.width(16.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (disabled) 0.5f else 1.0f)
                ) {
                    SpacedColumn(2.dp) {
                        Text(
                            title,
                            // Center the glyphs in their 24 sp line box, so a single-line title doesn't ride high
                            style = Typography.Body.MediumMl.copy(
                                lineHeightStyle = LineHeightStyle(
                                    LineHeightStyle.Alignment.Center,
                                    LineHeightStyle.Trim.None
                                )
                            ),
                            color = textColor,
                            modifier = Modifier.heightIn(min = 24.dp)
                        )

                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = Typography.SmallMl,
                                color = subTextColor
                            )
                        } else if (subcontent != null) {
                            subcontent()
                        }
                    }
                }
            }

            if(onSubmenuNavigate != null) {
                VerticalDivider(
                    Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            Row(
                Modifier
                    .let {
                        if(onSubmenuNavigate != null && onClick != null) {
                            it.clickable(enabled = !disabled, onClick = { onClick() })
                        } else {
                            it
                        }
                    }
                    .fillMaxHeight()
                    .padding(start = if(onSubmenuNavigate != null) 16.dp else 0.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    content()
                }
            }
        }
    }

    if(onAccentSurface) {
        Box(
            modifier.let {
                if(cardClick != null) it.clickable(enabled = !disabled, onClick = { cardClick() }) else it
            }
        ) { body() }
    } else {
        SettingsCard(modifier = modifier, onClick = cardClick, enabled = !disabled) { body() }
    }
}

/** A confirm / reject click where the OS has them, otherwise an ordinary keyboard tap. */
private fun View.toggleHaptic(turnedOn: Boolean) {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 30) {
            if (turnedOn) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
    )
}

/** The light tick used when a slider crosses to a new value. */
private fun View.sliderHaptic() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        else HapticFeedbackConstants.CLOCK_TICK
    )
}

@Composable
fun SettingToggleRaw(
    title: String,
    enabled: Boolean,
    setValue: (Boolean) -> Unit,
    subtitle: String? = null,
    disabled: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onSubmenuNavigate: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val view = LocalView.current
    SettingItem(
        title = title,
        subtitle = subtitle,
        onClick = {
            if (!disabled) {
                view.toggleHaptic(!enabled)
                setValue(!enabled)
            }
        },
        icon = icon,
        modifier = Modifier.let {
            if(onSubmenuNavigate == null) {
                it.clearAndSetSemantics {
                    this.text = AnnotatedString("$title. ${subtitle ?: ""}")
                    this.role = Role.Switch
                    this.toggleableState = ToggleableState(enabled)
                }
            } else {
                it
            }
        },
        onSubmenuNavigate = onSubmenuNavigate,
        compact = compact
    ) {
        Switch(
            checked = enabled,
            onCheckedChange = {
                if (!disabled) {
                    view.toggleHaptic(!enabled)
                    setValue(!enabled)
                }
            },
            enabled = !disabled,
            thumbContent = if (enabled) {
                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
            } else null
        )
    }
}

@Composable
fun SettingToggleDataStoreItem(
    title: String,
    dataStoreItem: DataStoreItem<Boolean>,
    subtitle: String? = null,
    disabledSubtitle: String? = null,
    disabled: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onSubmenuNavigate: (() -> Unit)? = null,
) {
    val (enabled, setValue) = dataStoreItem

    val subtitleValue = if (!enabled && disabledSubtitle != null) {
        disabledSubtitle
    } else {
        subtitle
    }

    SettingToggleRaw(title, enabled, { setValue(it) }, subtitleValue, disabled, icon, onSubmenuNavigate)
}

@Composable
fun SettingToggleDataStore(
    title: String,
    setting: SettingsKey<Boolean>,
    subtitle: String? = null,
    disabledSubtitle: String? = null,
    disabled: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onSubmenuNavigate: (() -> Unit)? = null,
) {
    key(setting) {
        SettingToggleDataStoreItem(
            title,
            useDataStore(setting.key, setting.default),
            subtitle,
            disabledSubtitle,
            disabled,
            icon,
            onSubmenuNavigate
        )
    }
}

@Composable
fun SettingToggleSharedPrefs(
    title: String,
    key: String,
    default: Boolean,
    subtitle: String? = null,
    disabledSubtitle: String? = null,
    disabled: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onSubmenuNavigate: (() -> Unit)? = null,
) {
    key(key) {
        SettingToggleDataStoreItem(
            title, useSharedPrefsBool(key, default), subtitle, disabledSubtitle, disabled, icon, onSubmenuNavigate
        )
    }
}

@Composable
fun<T> SettingRadio(
    title: String,
    options: List<T>,
    optionNames: List<String>,
    setting: DataStoreItem<T>,
    modifier: Modifier = Modifier,
    hints: List<@Composable () -> Unit>? = null,
    subcontent: List<@Composable () -> Unit>? = null,
) {
    ScreenTitle(title, showBack = false)
    OptionalSettingsGroup {
        options.zip(optionNames).forEachIndexed { i, it ->
            SettingItem(title = it.second, onClick = { setting.setValue(it.first) }, icon = {
                RadioButton(selected = setting.value == it.first, onClick = null)
            }, modifier = modifier.clearAndSetSemantics {
                this.text = AnnotatedString(it.second)
                this.role = Role.RadioButton
                this.selected = setting.value == it.first
            }, subcontent = subcontent?.getOrNull(i)) {
                hints?.getOrNull(i)?.invoke()
            }
        }
    }
}

@Composable
fun<T: Number> SettingSliderForDataStoreItem(
    title: String,
    item: DataStoreItem<T>,
    default: T,
    range: ClosedFloatingPointRange<Float>,
    transform: (Float) -> T,
    indicator: (T) -> String = { it.toString() },
    hardRange: ClosedFloatingPointRange<Float> = range,
    power: Float = 1.0f,
    subtitle: String? = null,
    steps: Int = 0,
) {
    val context = LocalContext.current
    val view = LocalView.current

    val (value, setValue) = item
    var virtualValue by remember { mutableFloatStateOf(value.toFloat().let {
        if(it == Float.POSITIVE_INFINITY || it == Float.NEGATIVE_INFINITY) {
            it
        } else {
            it.pow(1.0f / power)
        }
    }) }
    var isTextFieldVisible by remember { mutableStateOf(false) }
    var hasTextFieldFocusedYet by remember { mutableStateOf(false) }
    var textFieldValue by remember(value) {
        val s = value.toString()
        mutableStateOf(TextFieldValue(
            s,
            selection = TextRange(0, s.length)
        ))
    }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isTextFieldVisible) {
        if(isTextFieldVisible) focusRequester.requestFocus()
    }

    SettingsCard {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
            Row(verticalAlignment = CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    title,
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.0f).heightIn(min = 24.dp)
                )
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
            if (isTextFieldVisible) {
                val apply = {
                    if(isTextFieldVisible) {
                        val number = textFieldValue.text.trim().toFloatOrNull()
                        val newValue = if (number != null) {
                            transform(number.coerceIn(hardRange))
                        } else {
                            default
                        }

                        setValue(newValue)
                        virtualValue = newValue.toFloat().pow(1.0f / power)

                        isTextFieldVisible = false
                        textFieldValue = TextFieldValue()
                    }
                }

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { textFieldValue = it },
                    modifier = Modifier
                        .width(72.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            if (it.isFocused) hasTextFieldFocusedYet = true
                            else if (!it.isFocused && hasTextFieldFocusedYet) apply()
                        },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            apply()
                        }
                    ),
                    singleLine = true,
                    textStyle = Typography.SmallMl.copy(color = MaterialTheme.colorScheme.onPrimaryContainer),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer)
                )
            } else {
                Text(
                    text = indicator(value),
                    modifier = Modifier
                        .clickable {
                            hasTextFieldFocusedYet = false
                            isTextFieldVisible = true
                        },
                    style = Typography.SmallMl,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
                }
            }
            if(subtitle != null) {
                Text(
                    subtitle,
                    style = Typography.SmallMl,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Slider(
                value = virtualValue,
                onValueChange = {
                    val newValue = transform(it.pow(power))
                    // Tick only when the stored value actually changes, not on every pixel of drag
                    if (newValue != value) view.sliderHaptic()
                    virtualValue = it
                    setValue(newValue)
                },
                valueRange = range.start.pow(1.0f / power) .. range.endInclusive.pow(1.0f / power),
                enabled = !isTextFieldVisible,
                modifier = Modifier.fillMaxWidth(),
                steps = steps
            )
        }
    }
}



@Composable
fun<T: Number> SettingSlider(
    title: String,
    setting: SettingsKey<T>,
    range: ClosedFloatingPointRange<Float>,
    transform: (Float) -> T,
    indicator: (T) -> String = { it.toString() },
    hardRange: ClosedFloatingPointRange<Float> = range,
    power: Float = 1.0f,
    subtitle: String? = null,
    steps: Int = 0
) {
    SettingSliderForDataStoreItem(
        title = title,
        item = useDataStore(setting, blocking = true),
        default = setting.default,
        range = range,
        transform = transform,
        indicator = indicator,
        hardRange = hardRange,
        power = power,
        subtitle = subtitle,
        steps = steps
    )
}

@Composable
fun SettingSliderSharedPrefsInt(
    title: String,
    key: String,
    default: Int,
    range: ClosedFloatingPointRange<Float>,
    transform: (Float) -> Int,
    indicator: (Int) -> String = { it.toString() },
    hardRange: ClosedFloatingPointRange<Float> = range,
    power: Float = 1.0f,
    subtitle: String? = null,
    steps: Int = 0
) {
    SettingSliderForDataStoreItem(
        title = title,
        item = useSharedPrefsInt(key, default),
        default = default,
        range = range,
        transform = transform,
        indicator = indicator,
        hardRange = hardRange,
        power = power,
        subtitle = subtitle,
        steps = steps
    )
}

@Composable
fun ScrollableList(modifier: Modifier = Modifier, spacing: Dp = 0.dp, horizontalAlignment: Alignment.Horizontal = Alignment.Start, content: @Composable () -> Unit) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = horizontalAlignment
    ) {
        content()
    }
}

@Composable
fun SettingListLazy(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
    ) {
        content()
    }
}


enum class NavigationItemStyle {
    HomePrimary,
    HomeSecondary,
    HomeTertiary,
    MiscNoArrow,
    Misc,
    ExternalLink,
    Mail
}

@Composable
fun NavigationItem(title: String, style: NavigationItemStyle, navigate: () -> Unit, icon: Painter? = null, subtitle: String? = null, compact: Boolean = false) {
    // No icon: pass no slot at all, so SettingItem doesn't reserve blank space for it
    val iconSlot: (@Composable () -> Unit)? = icon?.let { painter ->
        {
            run {
                val circleColor = when(style) {
                    NavigationItemStyle.HomePrimary -> MaterialTheme.colorScheme.primaryContainer
                    NavigationItemStyle.HomeSecondary -> MaterialTheme.colorScheme.secondaryContainer
                    NavigationItemStyle.HomeTertiary -> MaterialTheme.colorScheme.tertiaryContainer

                    NavigationItemStyle.MiscNoArrow,
                    NavigationItemStyle.Misc,
                    NavigationItemStyle.ExternalLink,
                    NavigationItemStyle.Mail -> Color.Transparent
                }

                val iconColor = when(style) {
                    NavigationItemStyle.HomePrimary -> MaterialTheme.colorScheme.onPrimaryContainer
                    NavigationItemStyle.HomeSecondary -> MaterialTheme.colorScheme.onSecondaryContainer
                    NavigationItemStyle.HomeTertiary -> MaterialTheme.colorScheme.onTertiaryContainer

                    NavigationItemStyle.MiscNoArrow,
                    NavigationItemStyle.Mail,
                    NavigationItemStyle.ExternalLink,
                    NavigationItemStyle.Misc -> LocalContentColor.current.copy(alpha = 0.75f)
                }

                // Home tiles: the icon sits on the user's accent shape (a circle when shapes are off)
                if(circleColor == Color.Transparent) {
                    Icon(painter, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
                } else {
                    ShapeBadge(circleColor, size = 46.dp) {
                        Icon(painter, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }

    SettingItem(
        title = title,
        subtitle = subtitle,
        onClick = navigate,
        compact = compact,
        icon = iconSlot
    ) {
        when(style) {
            NavigationItemStyle.Misc -> Icon(Icons.Default.ArrowForward, contentDescription = null)
            NavigationItemStyle.Mail -> Icon(Icons.Default.Send, contentDescription = null)
            NavigationItemStyle.ExternalLink -> Icon(painterResource(R.drawable.external_link), contentDescription = null)
            else -> {}
        }
    }
}

@Composable
fun SettingTextField(title: String, placeholder: String, field: SettingsKey<String>) {
    val context = LocalContext.current

    val personalDict = useDataStore(field)
    val textFieldValue = remember { mutableStateOf(context.getSettingBlocking(
        field.key, field.default)) }

    LaunchedEffect(textFieldValue.value) {
        personalDict.setValue(textFieldValue.value)
    }

    ScreenTitle(title)

    TextField(
        value = textFieldValue.value,
        onValueChange = {
            textFieldValue.value = it
        },
        placeholder = { Text(placeholder) },
        shape = RoundedCornerShape(SettingsRadius.Large),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp, 4.dp),
    )
}

/*
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun<T> DropDownPicker(
    label: String,
    options: List<T>,
    selection: T?,
    onSet: (T) -> Unit,
    getDisplayName: (T) -> String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            expanded = !expanded
        },
        modifier = modifier
    ) {
        TextField(
            readOnly = true,
            value = selection?.let(getDisplayName) ?: "None",
            onValueChange = { },
            label = if (label.isNotBlank()) {
                { Text(label) }
            } else {
                null
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded
                )
            },
            colors = ExposedDropdownMenuDefaults.textFieldColors(
                focusedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                focusedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                focusedIndicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                focusedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.menuAnchor()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {
            options.forEach { selectionOption ->
                DropdownMenuItem(
                    text = {
                        Text(getDisplayName(selectionOption))
                    },
                    onClick = {
                        onSet(selectionOption)
                        expanded = false
                    }
                )
            }
        }
    }
}*/

@Composable
fun CollapsibleSection(title: String, modifier: Modifier = Modifier, section: @Composable ColumnScope.() -> Unit) {
    val resources = LocalResources.current
    var expanded by remember { mutableStateOf(false) }

    Column {
        SettingsCard(onClick = { expanded = !expanded }) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(16.dp).semantics {
                    stateDescription = resources.getString(
                        if(expanded)
                            R.string.setting_section_expanded
                        else
                            R.string.setting_section_collapsed
                    )
                    role = Role.DropdownList
                },
                verticalAlignment = CenterVertically
            ) {
                Text(
                    text = title,
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.0f)
                )

                Spacer(Modifier.width(16.dp))

                RotatingChevronIcon(expanded, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AnimatedVisibility(expanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column {
                section()
            }
        }
    }
}


private val DropDownShape = RoundedCornerShape(SettingsRadius.Medium)
@Composable
fun<T> DropDownPicker(
    options: List<T>,
    selection: T?,
    onSet: (T) -> Unit,
    getDisplayName: (T) -> String,
    scrollableOptions: Boolean = false,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    var expanded by remember { mutableStateOf(false) }

    SpacedColumn(4.dp, modifier = modifier.semantics {
        role = Role.DropdownList
    }) {
        Row(
            Modifier.fillMaxWidth().background(
                MaterialTheme.colorScheme.surfaceContainerHighest, DropDownShape
            ).border(
                if(expanded) { 2.dp } else { 1.dp },
                MaterialTheme.colorScheme.outline,
                DropDownShape
            ).heightIn(min = 44.dp).clip(DropDownShape).clickable {
                expanded = !expanded
            }.padding(16.dp).semantics {
                stateDescription = resources.getString(
                    if(expanded)
                        R.string.setting_section_expanded
                    else
                        R.string.setting_section_collapsed
                )
                role = Role.DropdownList
            }
        ) {
            if(selection != null) {
                Text(
                    text = getDisplayName(selection),
                    style = Typography.Body.Regular,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.0f)
                )
            } else {
                Spacer(Modifier.weight(1.0f))
            }

            RotatingChevronIcon(expanded, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        AnimatedVisibility(expanded, enter = fadeIn(), exit = fadeOut()) {
            val scrollState = rememberScrollState()
            Column(Modifier.let {
                if(scrollableOptions) {
                    it.verticalScroll(scrollState)
                } else {
                    it
                }
            }) {
                Spacer(Modifier.height(9.dp))
                Column(
                    Modifier.fillMaxWidth().background(
                        MaterialTheme.colorScheme.surfaceContainerHighest, DropDownShape
                    ).border(
                        1.dp,
                        MaterialTheme.colorScheme.outline,
                        DropDownShape
                    ).clip(DropDownShape)
                ) {
                    options.forEach {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).background(
                                if(selection == it) {
                                    LocalKeyboardScheme.current.onSurfaceTransparent
                                } else {
                                    Color.Transparent
                                }
                            ).clickable {
                                onSet(it)
                                expanded = false
                            }.padding(16.dp).semantics {
                                selected = selection == it
                                role = Role.DropdownList
                            }
                        ) {
                            Text(
                                getDisplayName(it),
                                style = Typography.Body.Regular,
                                color = if(selection == it) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun<T> DropDownPickerSettingItem(
    label: String,
    options: List<T>,
    selection: T?,
    onSet: (T) -> Unit,
    getDisplayName: (T) -> String,
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
) {
    val resources = LocalResources.current
    var expanded by remember { mutableStateOf(false) }
    val expandedDesc = resources.getString(
        if(expanded) R.string.setting_section_expanded else R.string.setting_section_collapsed
    )

    // Same row layout as the other settings: the label on the left, the current value and a chevron on
    // the right, and the choices unfolding underneath inside the same card.
    SettingsCard(
        modifier = modifier.semantics {
            role = Role.DropdownList
            stateDescription = expandedDesc
        },
        onClick = { expanded = !expanded }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = CenterVertically
            ) {
                if(icon != null) {
                    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { icon() }
                    Spacer(Modifier.width(16.dp))
                }

                Text(
                    label,
                    style = Typography.Body.MediumMl,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1.0f)
                )

                Spacer(Modifier.width(12.dp))

                if(selection != null) {
                    Text(
                        getDisplayName(selection),
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        modifier = Modifier.widthIn(max = 160.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }

                RotatingChevronIcon(expanded, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // A touch bouncier than the default spring, like the card press
            val unfold = spring<IntSize>(dampingRatio = 0.75f, stiffness = 450f)
            AnimatedVisibility(
                expanded,
                enter = expandVertically(unfold) + fadeIn(),
                exit = shrinkVertically(unfold) + fadeOut()
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                ) {
                    options.forEach { option ->
                        val isSelected = selection == option
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(SettingsRadius.Medium))
                                .background(if(isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable {
                                    onSet(option)
                                    expanded = false
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .semantics {
                                    selected = isSelected
                                    role = Role.DropdownList
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                getDisplayName(option),
                                style = Typography.Body.RegularMl,
                                color = if(isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RotatingChevronIcon(isExpanded: Boolean, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) -180f else 0f
    )

    Icon(
        painter = painterResource(R.drawable.chevron_down),
        contentDescription = null,
        modifier = modifier.rotate(rotation),
        tint = tint
    )
}

@Composable
fun PrimarySettingToggleDataStoreItem(
    title: String,
    dataStoreItem: DataStoreItem<Boolean>,
) {
    val (enabled, setValue) = dataStoreItem

    Box(Modifier.padding(24.dp)) {
        Surface(
            shape = RoundedCornerShape(SettingsRadius.Sheet),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.clearAndSetSemantics {
                this.text = AnnotatedString(title)
                this.role = Role.Switch
                this.toggleableState = ToggleableState(enabled)
            },
            onClick = {
                setValue(!enabled)
            }
        ) {
            Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = Typography.Heading.RegularMl,
                    modifier = Modifier.heightIn(min = 24.dp)
                )
                Spacer(Modifier.weight(1.0f))

                Switch(checked = enabled, onCheckedChange = null)
            }
        }
    }
}

@Preview
@Composable
fun PreviewPrimarySetting() {
    PrimarySettingToggleDataStoreItem(
        "Enable",
        dataStoreItem = DataStoreItem(false, { error("") })
    )
}