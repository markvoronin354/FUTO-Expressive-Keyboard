package org.futo.inputmethod.latin.uix.theme.selector

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.sp
import org.futo.inputmethod.latin.uix.settings.RotatingChevronIcon
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.KeyBordersSetting
import org.futo.inputmethod.latin.uix.KeyboardBackground
import org.futo.inputmethod.latin.uix.KeyboardColorScheme
import org.futo.inputmethod.latin.uix.THEME_KEY
import org.futo.inputmethod.latin.uix.actions.BugInfo
import org.futo.inputmethod.latin.uix.actions.BugViewerState
import org.futo.inputmethod.latin.uix.setSetting
import androidx.annotation.StringRes
import org.futo.inputmethod.latin.uix.LocalNavController
import org.futo.inputmethod.latin.uix.settings.BottomSpacer
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.SettingsGroup
import org.futo.inputmethod.latin.uix.settings.SettingsRadius
import org.futo.inputmethod.latin.uix.settings.ShapeBadge
import androidx.compose.material.icons.filled.Check
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.userSettingNavigationItem
import org.futo.inputmethod.latin.uix.settings.userSettingToggleDataStore
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.pages.PanelAnimationDropDown
import org.futo.inputmethod.latin.uix.settings.pages.PanelAnimationSpeedSlider
import org.futo.inputmethod.latin.uix.settings.pages.PowerSavingDropDown
import org.futo.inputmethod.latin.uix.settings.SettingToggleDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.theme.ThemeSeedColorSetting
import org.futo.inputmethod.latin.uix.theme.themeUsesSeedColor
import org.futo.inputmethod.latin.uix.theme.orDefault
import org.futo.inputmethod.latin.uix.theme.presets.ExpressiveDesign
import org.futo.inputmethod.latin.uix.theme.AccentShapeSetting
import org.futo.inputmethod.latin.uix.theme.ExpressiveKeysSetting
import org.futo.inputmethod.latin.uix.theme.ExpressiveShape
import org.futo.inputmethod.latin.uix.theme.ShapeAmount
import org.futo.inputmethod.latin.uix.theme.ShapeAmountSetting
import org.futo.inputmethod.latin.uix.theme.accentShapeOf
import org.futo.inputmethod.latin.uix.theme.expressiveShapeBackground
import org.futo.inputmethod.latin.uix.theme.shapeAmountOf
import org.futo.inputmethod.latin.uix.settings.SettingRadio
import org.futo.inputmethod.latin.uix.settings.SettingItem
import org.futo.inputmethod.latin.uix.settings.DataStoreItem
import org.futo.inputmethod.latin.uix.theme.KeyFont
import org.futo.inputmethod.latin.uix.theme.KeyCornerRoundnessSetting
import org.futo.inputmethod.latin.uix.theme.KeyOpacitySetting
import org.futo.inputmethod.latin.uix.theme.KeyboardPhotos
import org.futo.inputmethod.latin.uix.theme.PhotoBlurSetting
import org.futo.inputmethod.latin.uix.theme.PhotoDimSetting
import org.futo.inputmethod.latin.uix.theme.PhotoFit
import org.futo.inputmethod.latin.uix.theme.PhotoFitSetting
import org.futo.inputmethod.latin.uix.theme.PhotoOffsetYSetting
import org.futo.inputmethod.latin.uix.theme.PhotoVersionSetting
import org.futo.inputmethod.latin.uix.theme.PhotoZoomSetting
import org.futo.inputmethod.latin.uix.theme.KeyFontSetting
import org.futo.inputmethod.latin.uix.theme.KeyFontVersionSetting
import org.futo.inputmethod.latin.uix.theme.KeyFontWeightSetting
import org.futo.inputmethod.latin.uix.theme.KeyFonts
import org.futo.inputmethod.latin.uix.theme.keyFontOf
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import org.futo.inputmethod.latin.uix.settings.SettingSliderForDataStoreItem
import org.futo.inputmethod.latin.uix.theme.AnimationSpeedSetting
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.FlowRow
import org.futo.inputmethod.latin.uix.theme.ZipThemes
import org.futo.inputmethod.latin.uix.theme.ThemeOption
import org.futo.inputmethod.latin.uix.theme.ThemeOptionKeys
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.theme.UixThemeWrapper
import org.futo.inputmethod.latin.uix.theme.defaultThemeOption
import org.futo.inputmethod.latin.uix.theme.getThemeOption
import org.futo.inputmethod.latin.uix.theme.presets.AMOLEDDarkPurple
import org.futo.inputmethod.latin.uix.theme.presets.ClassicMaterialDark
import org.futo.inputmethod.latin.uix.theme.presets.DefaultLightScheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicDarkTheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicLightTheme
import org.futo.inputmethod.latin.uix.theme.presets.DynamicSystemTheme
import org.futo.inputmethod.latin.uix.theme.presets.ExpressiveDesigns
import org.futo.inputmethod.latin.uix.theme.presets.VoiceInputTheme
import org.futo.inputmethod.updates.openURI

@Composable
fun ThemePreview(theme: ThemeOption, isSelected: Boolean = false, overrideName: String? = null, modifier: Modifier = Modifier, showName: Boolean = true, onClick: () -> Unit = { }) {
    if(theme == DynamicSystemTheme) return DynamicThemePreview(isSelected, onClick)

    val context = LocalContext.current
    // The user's theme color changes what Material You themes look like
    val seedColor = useDataStoreValue(ThemeSeedColorSetting)
    val colors = remember(theme, seedColor) { theme.obtainColors(context) }

    return ThemePreview(
        colors = colors,
        name = overrideName ?: stringResource(theme.name),
        loading = false,
        isSelected = isSelected,
        modifier = modifier,
        showName = showName,
        onClick = onClick
    )
}

/** Corner radius of the theme tiles and the add / store tiles next to them. */
private val ThemeTileShape = RoundedCornerShape(SettingsRadius.Card)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThemePreview(colors: KeyboardColorScheme, name: String, loading: Boolean, isSelected: Boolean = false, modifier: Modifier = Modifier, showName: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit = { }) {
    val currColors = MaterialTheme.colorScheme

    val borderWidth = if (isSelected) {
        3.dp
    } else {
        Dp.Hairline
    }

    val borderColor = if (isSelected) {
        currColors.primary
    } else {
        currColors.outlineVariant
    }

    val spacebarColor = colors.keyboardContainer
    val actionColor = colors.primary

    val keyboardShape = ThemeTileShape

    val previewModifier = if(LocalInspectionMode.current) {
        modifier.width(172.dp)
    } else {
        modifier
    }

    // The name sits under the tile, where it has room, instead of fighting the selection badge inside it
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
        modifier = previewModifier
            .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 6.dp)
            .height(128.dp)
            .border(borderWidth, borderColor, keyboardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .clip(keyboardShape),
    ) {
        KeyboardBackground(colors, useThumbnail = true)
        Box(modifier = Modifier.fillMaxSize()) {
            // Stands in for the action bar
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(colors.keyboardSurfaceDim.copy(
                        alpha = if(colors.extended.advancedThemeOptions.thumbnailImage == null) {
                            1.0f
                        } else {
                            0.4f
                        }
                    ))
                    .fillMaxWidth()
                    .height(24.dp)
            )

            // Keyboard contents
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                // Spacebar
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(18.dp)
                        .align(Alignment.BottomCenter),
                    color = spacebarColor,
                    shape = RoundedCornerShape(SettingsRadius.Inner)
                ) { }

                // Enter key
                Surface(
                    modifier = Modifier
                        .width(24.dp)
                        .height(18.dp)
                        .align(Alignment.BottomEnd)
                        .padding(0.dp, 1.dp),
                    color = actionColor,
                    shape = RoundedCornerShape(SettingsRadius.Inner)
                ) { }
            }
        }

        // The border alone is easy to miss on the busier themes
        if(isSelected) {
            Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
                ShapeBadge(currColors.primary, size = 22.dp) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = currColors.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }

    if(showName) {
        Text(
            text = name,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if(isSelected) currColors.primary else currColors.onSurface,
            style = Typography.SmallMl,
            fontWeight = if(isSelected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
        )
    }
    }
}


@Composable
fun ZipThemePreview(name: ZipThemes.ThemeFileName, isSelected: Boolean, modifier: Modifier, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val context = LocalContext.current

    val loading = remember { mutableStateOf(true) }
    val scheme = remember { mutableStateOf<KeyboardColorScheme>(defaultThemeOption(context).obtainColors(context)) }

    LaunchedEffect(name) {
        loading.value = true
        scheme.value = defaultThemeOption(context).obtainColors(context)
        withContext(Dispatchers.Default) {
            try {
                scheme.value = ZipThemes.loadSchemeThumb(context, name)
            }catch(e: Exception) {
                BugViewerState.pushBug(BugInfo(
                    name = "Unable to load thumbnail for $name",
                    details = e.toString(),
                ))
            }
        }
        loading.value = false
    }

    ThemePreview(
        colors = scheme.value,
        name = scheme.value.extended.advancedThemeOptions.themeName ?: stringResource(R.string.theme_custom_named, name.name),
        loading = loading.value,
        isSelected = isSelected,
        modifier = modifier,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}

// Special case to demonstrate the light and dark mode
@Preview
@Composable
fun DynamicThemePreview(isSelected: Boolean = false, onClick: () -> Unit = { }) {
    Box {
        ThemePreview(
            DynamicLightTheme,
            isSelected = isSelected,
            onClick = onClick,
            overrideName = stringResource(DynamicSystemTheme.name),
            modifier = Modifier.clip(GenericShape { size, _ ->
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width * 0.66f, 0f)
                    lineTo(size.width * 0.33f, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                addPath(path)
            })
        )
        ThemePreview(
            DynamicDarkTheme,
            isSelected = isSelected,
            onClick = onClick,
            showName = false,
            overrideName = stringResource(DynamicSystemTheme.name),
            modifier = Modifier.clip(GenericShape { size, _ ->
                val path = Path().apply {
                    moveTo(size.width * 0.66f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height)
                    lineTo(size.width * 0.33f, size.height)
                    close()
                }
                addPath(path)
            })
        )
    }
}

@Composable
fun AddCustomThemeButton(short: Boolean = false, onClick: () -> Unit = { }) {
    val currColors = MaterialTheme.colorScheme

    val keyboardShape = ThemeTileShape

    Surface(
        modifier = Modifier
            .padding(12.dp)
            .width(172.dp)
            .height(if(short) 64.dp else 128.dp ),
        onClick = { onClick() },
        color = currColors.surfaceVariant,
        shape = keyboardShape
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.theme_settings_add_new_theme),
                modifier = Modifier
                    .size(if(short) 32.dp else 48.dp)
                    .align(Alignment.Center)
            )
        }
    }
}

@Composable
fun VisitThemeStoreButton(short: Boolean = false) {
    val context = LocalContext.current
    val currColors = MaterialTheme.colorScheme

    val keyboardShape = ThemeTileShape

    Surface(
        modifier = Modifier
            .padding(12.dp)
            .width(172.dp)
            .height(if(short) 64.dp else 128.dp ),
        onClick = {
            context.openURI("https://keyboard.futo.tech/themes", true)
        },
        color = currColors.surfaceVariant,
        shape = keyboardShape
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                painterResource(R.drawable.compass),
                contentDescription = stringResource(R.string.theme_settings_visit_theme_store),
                modifier = Modifier
                    .size(if(short) 32.dp else 48.dp)
                    .align(Alignment.Center)
            )
        }
    }
}

/** A section heading that folds the tiles below it away. */
@Composable
private fun CollapsibleThemeHeading(title: String, expanded: Boolean, onToggle: () -> Unit) {
    val state = stringResource(
        if(expanded) R.string.setting_section_expanded else R.string.setting_section_collapsed
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .semantics {
                role = Role.Button
                stateDescription = state
            }
            .padding(start = 32.dp, end = 24.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.15.sp),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1.0f).padding(vertical = 8.dp)
        )
        RotatingChevronIcon(expanded, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ThemePicker(
    onDeleteCustomTheme: (String) -> Unit,
    onCustomTheme: () -> Unit,
    // Theme color and the customization pages need the settings app: the keyboard's theme panel has no
    // dialogs, text fields or navigation
    inSettingsApp: Boolean = false,
) {
    val context = LocalContext.current

    val currentTheme = useDataStore(THEME_KEY.key, "").value.trimEnd('_')

    val isInspecting = LocalInspectionMode.current
    val availableThemeOptions = remember {
        ThemeOptionKeys.mapNotNull { key ->
            getThemeOption(context, key)?.let { Pair(key, it) }
        }.filter {
            it.second.available(context)
        }.filter {
            when (isInspecting) {
                true -> !it.second.dynamic
                else -> true
            }
        }.filter { (_, option) ->
            // Design presets get their own section
            option !in ExpressiveDesigns
        }
    }
    val designOptions = remember { ExpressiveDesigns.filter { it.available(context) } }

    val originalDirection = LocalLayoutDirection.current

    val customThemes = remember(ZipThemes.updateCount.intValue) {
        ZipThemes.listCustom(context)
    }

    val assetThemes = remember { ZipThemes.listAssets(context) }

    val lifecycle = LocalLifecycleOwner.current
    var customExpanded by rememberSaveable { mutableStateOf(false) }
    var builtInExpanded by rememberSaveable { mutableStateOf(false) }
    Column {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            LazyVerticalGrid(
                modifier = Modifier.fillMaxWidth(),
                columns = GridCells.Adaptive(minSize = 172.dp),
                horizontalArrangement = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                    Arrangement.End
                } else {
                    Arrangement.Start
                }
            ) {
                if (inSettingsApp) item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                    CompositionLocalProvider(LocalLayoutDirection provides originalDirection) {
                        ThemeColorSection(
                            currentTheme = getThemeOption(context, currentTheme).orDefault(context).key,
                            onColorPicked = {
                                val effective = getThemeOption(context, currentTheme).orDefault(context).key
                                if (!themeUsesSeedColor(effective)) {
                                    lifecycle.lifecycleScope.launch {
                                        context.setSetting(THEME_KEY, ExpressiveDesign.key)
                                    }
                                }
                            }
                        )
                    }
                }

                item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                    ScreenTitle(stringResource(R.string.theme_settings_designs))
                }

                items(designOptions.size) {
                    val themeOption = designOptions[it]

                    ThemePreview(themeOption, isSelected = themeOption.key == currentTheme) {
                        lifecycle.lifecycleScope.launch {
                            context.setSetting(THEME_KEY, themeOption.key)
                        }
                    }
                }

                item(span = { GridItemSpan(maxCurrentLineSpan) }) { }

                item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                    CollapsibleThemeHeading(
                        stringResource(R.string.theme_settings_custom_themes),
                        customExpanded
                    ) { customExpanded = !customExpanded }
                }

                if(customExpanded) {
                    items(customThemes.size) {
                        val name = customThemes[it]
                        ZipThemePreview(name, isSelected = currentTheme == name.toSetting(), modifier = Modifier, onLongClick = {
                            onDeleteCustomTheme(name.name)
                        }) {
                            lifecycle.lifecycleScope.launch {
                                context.setSetting(THEME_KEY, name.toSetting())
                            }
                        }
                    }

                    item {
                        AddCustomThemeButton(customThemes.isEmpty()) {
                            onCustomTheme()
                        }
                    }

                    item {
                        VisitThemeStoreButton(customThemes.isEmpty())
                    }
                }

                item(span = { GridItemSpan(maxCurrentLineSpan) }) { }
                item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                    CollapsibleThemeHeading(
                        stringResource(R.string.theme_settings_default_themes),
                        builtInExpanded
                    ) { builtInExpanded = !builtInExpanded }
                }

                if(builtInExpanded) {
                    items(assetThemes) { name ->
                        ZipThemePreview(name, isSelected = currentTheme == name.toSetting(), modifier = Modifier, onLongClick = {}) {
                            lifecycle.lifecycleScope.launch {
                                context.setSetting(THEME_KEY, name.toSetting())
                            }
                        }
                    }

                    items(availableThemeOptions.size) {
                        val themeOption = availableThemeOptions[it].second

                        ThemePreview(themeOption, isSelected = themeOption.key == currentTheme) {
                            lifecycle.lifecycleScope.launch {
                                context.setSetting(THEME_KEY, themeOption.key)
                            }
                        }
                    }
                }


                item(span = { GridItemSpan(maxCurrentLineSpan) }) { }

                item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                    CompositionLocalProvider(LocalLayoutDirection provides originalDirection) {
                        // Custom and built-in theme files decide their own key look
                        val hasKeyToggles = ZipThemes.ThemeFileName.fromSetting(currentTheme) == null
                        if(hasKeyToggles || inSettingsApp) {
                            ScreenTitle(stringResource(R.string.theme_settings_customize))
                        }
                        if(hasKeyToggles) {
                            SettingsGroup {
                                SettingToggleDataStore(
                                    title = stringResource(R.string.theme_settings_expressive_keys),
                                    subtitle = stringResource(R.string.theme_settings_expressive_keys_subtitle),
                                    setting = ExpressiveKeysSetting
                                )
                                SettingToggleDataStore(
                                    title = stringResource(R.string.theme_settings_key_borders),
                                    setting = KeyBordersSetting
                                )
                            }
                        }
                        if(inSettingsApp && !isInspecting) {
                            val navController = LocalNavController.current
                            SettingsGroup {
                                NavigationItem(
                                    title = stringResource(R.string.theme_settings_shapes),
                                    subtitle = stringResource(R.string.theme_settings_shapes_summary),
                                    style = NavigationItemStyle.HomePrimary,
                                    icon = painterResource(R.drawable.circle),
                                    navigate = { navController?.navigate("themeShapes") }
                                )
                                NavigationItem(
                                    title = stringResource(R.string.theme_settings_photo),
                                    subtitle = stringResource(R.string.theme_settings_photo_summary),
                                    style = NavigationItemStyle.HomeSecondary,
                                    icon = painterResource(R.drawable.image),
                                    navigate = { navController?.navigate("themePhoto") }
                                )
                                NavigationItem(
                                    title = stringResource(R.string.theme_settings_font),
                                    subtitle = stringResource(R.string.theme_settings_font_summary),
                                    style = NavigationItemStyle.HomeTertiary,
                                    icon = painterResource(R.drawable.edit_text),
                                    navigate = { navController?.navigate("themeFont") }
                                )
                                NavigationItem(
                                    title = stringResource(R.string.theme_settings_animations),
                                    subtitle = stringResource(R.string.theme_settings_animations_summary),
                                    style = NavigationItemStyle.HomePrimary,
                                    icon = painterResource(R.drawable.swipe_icon),
                                    navigate = { navController?.navigate("themeAnimations") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Not shown as a page of its own: it makes the theme options show up in settings search. */
val ThemeCustomizeMenu = UserSettingsMenu(
    title = R.string.theme_settings_customize,
    // Search opens this path when a result's heading is tapped, so it must be a real page
    navPath = "themes", registerNavPath = false,
    settings = listOf(
        // Lives at the top of the Themes page
        userSettingNavigationItem(
            title = R.string.theme_color_title,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "themes",
            icon = R.drawable.circle
        ),
        userSettingNavigationItem(
            title = R.string.theme_settings_shapes,
            subtitle = R.string.theme_settings_shapes_summary,
            style = NavigationItemStyle.HomePrimary,
            navigateTo = "themeShapes",
            icon = R.drawable.circle
        ),
        userSettingNavigationItem(
            title = R.string.theme_settings_photo,
            subtitle = R.string.theme_settings_photo_summary,
            style = NavigationItemStyle.HomeSecondary,
            navigateTo = "themePhoto",
            icon = R.drawable.image
        ),
        userSettingNavigationItem(
            title = R.string.theme_settings_font,
            subtitle = R.string.theme_settings_font_summary,
            style = NavigationItemStyle.HomeTertiary,
            navigateTo = "themeFont",
            icon = R.drawable.edit_text
        ),
        userSettingNavigationItem(
            title = R.string.theme_settings_animations,
            subtitle = R.string.theme_settings_animations_summary,
            style = NavigationItemStyle.HomePrimary,
            navigateTo = "themeAnimations",
            icon = R.drawable.swipe_icon
        ),
        userSettingToggleDataStore(
            title = R.string.theme_settings_expressive_keys,
            subtitle = R.string.theme_settings_expressive_keys_subtitle,
            setting = ExpressiveKeysSetting
        ),
        userSettingToggleDataStore(
            title = R.string.theme_settings_key_borders,
            setting = KeyBordersSetting
        ),
        // On the Animations page
        UserSetting(name = R.string.panel_animation_setting) { PanelAnimationDropDown() },
        UserSetting(name = R.string.panel_animation_speed_setting) { PanelAnimationSpeedSlider() },
        UserSetting(name = R.string.power_saving_setting) { PowerSavingDropDown() },
    )
)

@Composable
private fun ThemeSubPage(@StringRes title: Int, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenTitle(stringResource(title), showBack = true)
        ScrollableList(Modifier.weight(1.0f)) {
            content()
            BottomSpacer()
        }
    }
}

@Composable fun ThemeShapesScreen() = ThemeSubPage(R.string.theme_settings_shapes) { ShapeSettings() }
@Composable fun ThemePhotoScreen() = ThemeSubPage(R.string.theme_settings_photo) { PhotoSettings() }
@Composable fun ThemeFontScreen() = ThemeSubPage(R.string.theme_settings_font) { FontSettings() }
@Composable fun ThemeAnimationsScreen() = ThemeSubPage(R.string.theme_settings_animations) { AnimationSettings() }

/** A photo behind the keys (any theme), with dim, blur, fit, zoom, position and key opacity. */
@Composable
private fun PhotoSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = useDataStore(PhotoVersionSetting)
    val opacity = useDataStore(KeyOpacitySetting)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) { KeyboardPhotos.import(context, uri) }
            if (ok) {
                // First photo: make keys a little see-through so it shows
                if (version.value == 0L && opacity.value >= 0.999f) opacity.setValue(0.75f)
                version.setValue(System.currentTimeMillis())
            } else {
                Toast.makeText(context, R.string.theme_settings_photo_invalid, Toast.LENGTH_LONG).show()
            }
        }
    }

    val hasPhoto = version.value != 0L
    SettingItem(
        title = stringResource(if (hasPhoto) R.string.theme_settings_photo_change else R.string.theme_settings_photo_choose),
        onClick = { picker.launch("image/*") }
    ) { }
    if (!hasPhoto) return

    SettingItem(
        title = stringResource(R.string.theme_settings_photo_remove),
        onClick = {
            KeyboardPhotos.remove(context)
            version.setValue(0L)
        }
    ) { }
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_photo_dim),
        item = useDataStore(PhotoDimSetting),
        default = PhotoDimSetting.default,
        range = 0f..0.9f,
        transform = { (it * 100f).roundToInt() / 100f },
        indicator = { "${(it * 100).roundToInt()}%" },
    )
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_photo_blur),
        item = useDataStore(PhotoBlurSetting),
        default = PhotoBlurSetting.default,
        range = 0f..24f,
        transform = { it.roundToInt().toFloat() },
        indicator = { "${it.roundToInt()}" },
    )
    SettingRadio(
        title = stringResource(R.string.theme_settings_photo_fit),
        options = PhotoFit.entries.map { it.name },
        optionNames = PhotoFit.entries.map { stringResource(it.title) },
        setting = useDataStore(PhotoFitSetting),
    )
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_photo_zoom),
        item = useDataStore(PhotoZoomSetting),
        default = PhotoZoomSetting.default,
        range = 1f..3f,
        transform = { (it * 10f).roundToInt() / 10f },
        indicator = { "${it}×" },
    )
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_photo_offset),
        item = useDataStore(PhotoOffsetYSetting),
        default = PhotoOffsetYSetting.default,
        range = -1f..1f,
        transform = { (it * 20f).roundToInt() / 20f },
        indicator = { "${(it * 100).roundToInt()}%" },
    )
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_key_opacity),
        item = opacity,
        default = KeyOpacitySetting.default,
        range = 0.1f..1f,
        transform = { (it * 20f).roundToInt() / 20f },
        indicator = { "${(it * 100).roundToInt()}%" },
    )
}

/** Key font (built-in, pixel or the user's own file) and letter weight. */
@Composable
private fun FontSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val font = useDataStore(KeyFontSetting)
    val version = useDataStore(KeyFontVersionSetting)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) { KeyFonts.importCustom(context, uri) }
            if (ok) {
                version.setValue(System.currentTimeMillis())
                font.setValue(KeyFont.Custom.name)
            } else {
                Toast.makeText(context, R.string.theme_settings_font_invalid, Toast.LENGTH_LONG).show()
            }
        }
    }
    val pickFont = { picker.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream")) }

    // Choosing "My font file" without an imported file opens the picker instead
    val fontChoice = DataStoreItem(font.value) { newValue: String ->
        if (newValue == KeyFont.Custom.name && !KeyFonts.customFontFile(context).exists()) {
            pickFont()
        } else {
            font.setValue(newValue)
        }
    }

    SettingRadio(
        title = stringResource(R.string.theme_settings_font),
        options = KeyFont.entries.map { it.name },
        optionNames = KeyFont.entries.map { stringResource(it.title) },
        setting = fontChoice,
    )
    if (keyFontOf(font.value) == KeyFont.Custom) {
        SettingItem(title = stringResource(R.string.theme_settings_font_choose_file), onClick = { pickFont() }) { }
    }

    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_font_weight),
        item = useDataStore(KeyFontWeightSetting),
        default = KeyFontWeightSetting.default,
        range = 0f..900f,
        transform = { ((it / 100f).roundToInt() * 100).let { w -> if (w < 100) 0 else w } },
        indicator = { if (it == 0) context.getString(R.string.theme_settings_font_weight_theme) else it.toString() },
        steps = 8,
    )
}

/** Key press and popup speed, the transition between panels, and power saving. */
@Composable
private fun AnimationSettings() {
    KeyAnimationSpeedSlider()

    ScreenTitle(stringResource(R.string.settings_section_transitions))
    SettingsGroup {
        PanelAnimationDropDown()
        PanelAnimationSpeedSlider()
    }

    ScreenTitle(stringResource(R.string.settings_section_battery))
    SettingsGroup {
        PowerSavingDropDown()
    }
}

/** Key press and popup speed. Shown on Theme > Animations and on the key popup page. */
@Composable
fun KeyAnimationSpeedSlider() {
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_animation_speed),
        item = useDataStore(AnimationSpeedSetting),
        default = AnimationSpeedSetting.default,
        range = 0.5f..2.0f,
        transform = { (it * 10f).roundToInt() / 10f },
        indicator = { "${it}×" },
    )
}

/** Key corner roundness, on top of whatever the theme asks for. Shown on the Keyboard settings. */
@Composable
fun KeyCornersSlider() {
    SettingSliderForDataStoreItem(
        title = stringResource(R.string.theme_settings_key_corners),
        item = useDataStore(KeyCornerRoundnessSetting),
        default = KeyCornerRoundnessSetting.default,
        range = 0f..200f,
        transform = { ((it / 10f).roundToInt() * 10) },
        indicator = { "$it%" },
        subtitle = stringResource(R.string.theme_settings_key_corners_subtitle),
    )
}

/** "Shapes": how many Material 3 Expressive shapes to use, and which shape accents use. */
@Composable
private fun ShapeSettings() {
    val amount = useDataStore(ShapeAmountSetting)
    val accent = useDataStore(AccentShapeSetting)

    SettingRadio(
        title = stringResource(R.string.theme_settings_shapes),
        options = ShapeAmount.entries.map { it.name },
        optionNames = ShapeAmount.entries.map { stringResource(it.title) },
        setting = amount,
    )

    if(shapeAmountOf(amount.value) != ShapeAmount.None) {
        ScreenTitle(stringResource(R.string.theme_settings_accent_shape), showBack = false)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExpressiveShape.entries.forEach { shape ->
                val selected = accentShapeOf(accent.value) == shape
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(SettingsRadius.Small))
                        .clickable { accent.setValue(shape.name) }
                        .padding(4.dp)
                        .expressiveShapeBackground(
                            shape,
                            if(selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
                        )
                )
            }
        }
    }
}


@Preview
@Composable
private fun ThemePickerPreview() {
    Column {
        UixThemeWrapper(VoiceInputTheme.obtainColors(LocalContext.current)) {
            Surface(
                color = MaterialTheme.colorScheme.background
            ) {
                ThemePicker({},{})
            }
        }
        UixThemeWrapper(ClassicMaterialDark.obtainColors(LocalContext.current)) {
            Surface(
                color = MaterialTheme.colorScheme.background
            ) {
                ThemePicker({},{})
            }
        }
        UixThemeWrapper(AMOLEDDarkPurple.obtainColors(LocalContext.current)) {
            Surface(
                color = MaterialTheme.colorScheme.background
            ) {
                ThemePicker({},{})
            }
        }
    }
}