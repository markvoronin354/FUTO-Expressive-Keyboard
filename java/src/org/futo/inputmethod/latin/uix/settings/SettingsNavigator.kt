package org.futo.inputmethod.latin.uix.settings

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import org.futo.inputmethod.latin.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable as navComposable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import org.futo.inputmethod.engine.IMESettingsMenu
import org.futo.inputmethod.engine.SettingsByLanguage
import org.futo.inputmethod.latin.toLocale
import org.futo.inputmethod.latin.uix.ErrorDialog
import org.futo.inputmethod.latin.uix.InfoDialog
import org.futo.inputmethod.latin.uix.LocalNavController
import org.futo.inputmethod.latin.uix.SettingsExporter.ExportingMenu
import org.futo.inputmethod.latin.uix.actions.AllActions
import org.futo.inputmethod.latin.uix.settings.pages.ActionEditorScreen
import org.futo.inputmethod.latin.uix.settings.pages.ActionsScreen
import org.futo.inputmethod.latin.uix.settings.pages.AdvancedParametersScreen
import org.futo.inputmethod.latin.uix.settings.pages.AlreadyPaidDialog
import org.futo.inputmethod.latin.uix.settings.pages.BlacklistScreen
import org.futo.inputmethod.latin.uix.settings.pages.BlacklistScreenLite
import org.futo.inputmethod.latin.uix.settings.pages.CreditsScreen
import org.futo.inputmethod.latin.uix.settings.pages.CustomLongPressScreen
import org.futo.inputmethod.latin.uix.settings.pages.CreditsScreenLite
import org.futo.inputmethod.latin.uix.settings.pages.DevEditTextVariationsScreen
import org.futo.inputmethod.latin.uix.settings.pages.DevKeyboardScreen
import org.futo.inputmethod.latin.uix.settings.pages.DevLayoutEdit
import org.futo.inputmethod.latin.uix.settings.pages.DevLayoutEditor
import org.futo.inputmethod.latin.uix.settings.pages.DevLayoutList
import org.futo.inputmethod.latin.uix.settings.pages.DevPaletteScreen
import org.futo.inputmethod.latin.uix.settings.pages.DevThemeImportScreen
import org.futo.inputmethod.latin.uix.settings.pages.DeveloperScreen
import org.futo.inputmethod.latin.uix.settings.pages.HelpMenu
import org.futo.inputmethod.latin.uix.settings.pages.HomeScreen
import org.futo.inputmethod.latin.uix.settings.pages.HomeScreenLite
import org.futo.inputmethod.latin.uix.settings.pages.KASROZMenu
import org.futo.inputmethod.latin.uix.settings.pages.KeyboardAndTypingScreen
import org.futo.inputmethod.latin.uix.settings.pages.KeyboardSettingsMenu
import org.futo.inputmethod.latin.uix.settings.pages.LanguageSettingsLite
import org.futo.inputmethod.latin.uix.settings.pages.LanguagesScreen
import org.futo.inputmethod.latin.uix.settings.pages.LongPressMenu
import org.futo.inputmethod.latin.uix.settings.pages.MiscMenu
import org.futo.inputmethod.latin.uix.settings.pages.KeyPopupSettingMenu
import org.futo.inputmethod.latin.uix.settings.pages.NumberRowSettingMenu
import org.futo.inputmethod.latin.uix.settings.pages.SizeSpacingMenu
import org.futo.inputmethod.latin.uix.settings.pages.PaymentScreen
import org.futo.inputmethod.latin.uix.settings.pages.PaymentThankYouScreen
import org.futo.inputmethod.latin.uix.settings.pages.PredictiveTextMenu
import org.futo.inputmethod.latin.uix.settings.pages.ProjectInfoView
import org.futo.inputmethod.latin.uix.settings.pages.ResizeMenuLite
import org.futo.inputmethod.latin.uix.settings.pages.ResizeScreen
import org.futo.inputmethod.latin.uix.settings.pages.SearchScreen
import org.futo.inputmethod.latin.uix.settings.pages.SelectLanguageScreen
import org.futo.inputmethod.latin.uix.settings.pages.SelectLayoutsScreen
import org.futo.inputmethod.latin.uix.settings.pages.SwipeMenu
import org.futo.inputmethod.latin.uix.settings.pages.TypingSettingsMenu
import org.futo.inputmethod.latin.uix.settings.pages.VoiceInputMenu
import org.futo.inputmethod.latin.uix.settings.pages.addModelManagerNavigation
import org.futo.inputmethod.latin.uix.settings.pages.buggyeditors.BuggyTextEditVariations
import org.futo.inputmethod.latin.uix.settings.pages.pdict.ConfirmDeleteExtraDictFileDialog
import org.futo.inputmethod.latin.uix.settings.pages.pdict.PersonalDictionaryLanguageList
import org.futo.inputmethod.latin.uix.settings.pages.pdict.PersonalDictionaryLanguageListForLocale
import org.futo.inputmethod.latin.uix.settings.pages.pdict.WordPopupDialogF
import org.futo.inputmethod.latin.uix.settings.pages.themes.CustomThemeDialog
import org.futo.inputmethod.latin.uix.settings.pages.themes.CustomThemeScreen
import org.futo.inputmethod.latin.uix.settings.pages.themes.DeleteCustomThemeDialog
import org.futo.inputmethod.latin.uix.settings.pages.themes.ThemeScreen
import org.futo.inputmethod.latin.uix.theme.selector.ThemeAnimationsScreen
import org.futo.inputmethod.latin.uix.theme.selector.ThemeCustomizeMenu
import org.futo.inputmethod.latin.uix.theme.selector.ThemeFontScreen
import org.futo.inputmethod.latin.uix.theme.selector.ThemePhotoScreen
import org.futo.inputmethod.latin.uix.theme.selector.ThemeShapesScreen

// Utility function for quick error messages
fun NavHostController.navigateToError(title: String, body: String) {
    this.navigate(Route.Error(title, body))
}

fun NavHostController.navigateToInfo(title: String, body: String) {
    this.navigate(Route.Info(title, body))
}


object Route {
    @Serializable data class Error(val title: String, val body: String)
    @Serializable data class Info(val title: String, val body: String)
    @Serializable data class AddLayout(val lang: String)
    @Serializable data class PersonalDictList(val lang: String?)
    @Serializable data class PersonalDictWord(val lang: String?, val word: String?)
    @Serializable data class PersonalDictDelete(val dict: String)
    @Serializable data class DevLayoutEdit(val i: Int)
    @Serializable data class CustomTheme(val uri: String)
    @Serializable data class DeleteTheme(val name: String)
    @Serializable data class ThirdPartyInfo(val idx: Int)
}


val SettingsMenus = listOf(
    HomeScreenLite,
    LanguageSettingsLite,
    KeyboardSettingsMenu,
    NumberRowSettingMenu,
    KeyPopupSettingMenu,
    SizeSpacingMenu,
    TypingSettingsMenu,
    ResizeMenuLite,
    LongPressMenu,
    SwipeMenu,
    PredictiveTextMenu,
    BlacklistScreenLite,
    VoiceInputMenu,
    ActionsScreen,
    HelpMenu,
    MiscMenu,
    CreditsScreenLite,
    ThemeCustomizeMenu,
    IMESettingsMenu
) + AllActions.mapNotNull { it.settingsMenu } + SettingsByLanguage.values


// Improves the semantics so that we don't have to deal with NavBackStackEntry when we don't need it
@JvmInline
value class NavGraphBuilderWrapper(val parent: NavGraphBuilder)
internal inline fun <reified T : Any> NavGraphBuilderWrapper.dialog(noinline content: @Composable (T) -> Unit) =
    parent.dialog<T> { content(it.toRoute()) }
internal inline fun <reified T : Any> NavGraphBuilderWrapper.composable(noinline content: @Composable (T) -> Unit) =
    parent.navComposable<T> {
        val route = it.toRoute<T>()
        PageSurface { content(route) }
    }

/**
 * Every page paints its own background so pages don't show through each other while sliding, and keeps
 * its title bar above the scrolling content.
 */
@Composable
internal fun PageSurface(content: @Composable () -> Unit) {
    val navController = LocalNavController.current
    // Saved with the page: a lazy list restored at a scrolled position doesn't compose its title again
    val title = rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        title.value?.let {
            PageTitleBar(it) { navController?.navigateUp() }
        }
        Box(Modifier.weight(1.0f).fillMaxWidth()) {
            CompositionLocalProvider(LocalPageHeader provides title) {
                content()
            }
        }
    }
}

private fun NavGraphBuilder.composable(route: String, content: @Composable () -> Unit) {
    navComposable(route) { PageSurface(content) }
}

private val PageSpring = spring<IntOffset>(dampingRatio = 0.85f, stiffness = 380f)

// Predictive back: the page follows the finger, so these use tweens (progress is scrubbed by the gesture)
// rather than springs. The library default for the gesture is a zoom-out, which we don't want.
private val BackEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val BackSlide = tween<IntOffset>(durationMillis = 350, easing = BackEasing)

@Composable
fun SettingsNavigator(
    navController: NavHostController = rememberNavController()
) {
    val nav = navController
    CompositionLocalProvider(LocalNavController provides navController) {
      Column(Modifier.fillMaxSize()) {
       Box(Modifier.weight(1.0f).fillMaxWidth()) {
        NavHost(
            navController = navController,
            startDestination = "home",
            // Springy page transitions, as in Expressive's settings app
            // The new page slides over the old one, which drifts away slightly (parallax)
            enterTransition = { slideInHorizontally(PageSpring) { it } },
            exitTransition = { slideOutHorizontally(PageSpring) { -it / 4 } },
            popEnterTransition = { slideInHorizontally(PageSpring) { -it / 4 } },
            popExitTransition = { slideOutHorizontally(PageSpring) { it } },
            predictivePopEnterTransition = { slideInHorizontally(BackSlide) { -it / 4 } },
            predictivePopExitTransition = { slideOutHorizontally(BackSlide) { it } }
        ) {
            with(NavGraphBuilderWrapper(this)) {
                composable<Route.AddLayout> { SelectLayoutsScreen(nav, it.lang.toLocale()) }

                parent.navComposable<Route.PersonalDictList> {
                    val route = it.toRoute<Route.PersonalDictList>()
                    PageSurface {
                        PersonalDictionaryLanguageListForLocale(nav, it, route.lang?.toLocale())
                    }
                }
                dialog<Route.PersonalDictWord> { WordPopupDialogF(it.word, it.lang?.toLocale()) }
                dialog<Route.PersonalDictDelete> { ConfirmDeleteExtraDictFileDialog(it.dict) }

                composable<Route.DevLayoutEdit> { DevLayoutEdit(nav, it.i) }

                composable<Route.CustomTheme> { CustomThemeScreen(it.uri, nav) }
                dialog<Route.DeleteTheme> { DeleteCustomThemeDialog(it.name, nav) }

                composable<Route.ThirdPartyInfo> { ProjectInfoView(it.idx, nav) }

                dialog<Route.Error> { ErrorDialog(it.title, it.body, nav) }
                dialog<Route.Info> { InfoDialog(it.title, it.body, nav) }
            }
            composable("home") { HomeScreen(navController) }
            composable("search") { SearchScreen(navController) }
            composable("languages") { LanguagesScreen(navController) }
            composable("addLanguage") { SelectLanguageScreen(navController) }
            composable("pdict") {
                PersonalDictionaryLanguageList()
            }
            composable("advancedparams") { AdvancedParametersScreen(navController) }
            composable("actionEdit") { ActionEditorScreen(navController) }
            SettingsMenus.forEach { menu ->
                if(menu.registerNavPath) composable(menu.navPath) { UserSettingsMenuScreen(menu) }
            }
            composable("keyboardAndTyping") { KeyboardAndTypingScreen(navController) }
            composable("resize") { ResizeScreen(navController) }
            composable("themes") { ThemeScreen(navController) }
            composable("customLongPress") { CustomLongPressScreen(navController) }
            composable("themeShapes") { ThemeShapesScreen() }
            composable("themePhoto") { ThemePhotoScreen() }
            composable("themeFont") { ThemeFontScreen() }
            composable("themeAnimations") { ThemeAnimationsScreen() }
            composable("developer") { DeveloperScreen(navController) }
            composable("devtextedit") { DevEditTextVariationsScreen(navController) }
            composable("devbuggytextedit") { BuggyTextEditVariations(navController) }
            composable("devlayouts") { DevLayoutList(navController) }
            composable("devlayouteditor") { DevLayoutEditor(navController) }
            composable("devtheme") { DevThemeImportScreen(navController) }
            composable("dynamicpalette") { DevPaletteScreen(navController) }
            composable("devkeyboard") { DevKeyboardScreen(navController) }
            composable("blacklist") { BlacklistScreen(navController) }
            composable("payment") { PaymentScreen(navController) { navController.navigateUp() } }
            composable("paid") { PaymentThankYouScreen { navController.navigateUp() } }
            composable("credits") { CreditsScreen(navController) }
            composable("exportingcfg") { ExportingMenu(navController) }
            composable("kasroz") { KASROZMenu() }
            dialog("update") {
                UpdateDialog(navController = navController)
            }
            dialog("alreadyPaid") {
                AlreadyPaidDialog(navController = navController)
            }
            dialog("customThemeDialog") {
                CustomThemeDialog(navController = navController)
            }
            addModelManagerNavigation(navController)
        }

       }

        TryTypingField(navController)
      }
    }
}

/** Pages that use the keyboard themselves (or already have their own way to try it). */
private val NoTryTypingRoutes = setOf("home", "search", "resize", "devkeyboard", "devtextedit", "devbuggytextedit")

/**
 * A typing field pinned to the bottom of every settings page. Tap it and the keyboard opens *under* the
 * page, which keeps scrolling: adjust a setting and watch the keyboard change live, without closing the
 * keyboard each time. Modeled on the test field of Expressive Keyboard's settings.
 */
@Composable
private fun TryTypingField(navController: NavHostController) {
    val route = navController.currentBackStackEntryAsState().value?.destination?.route

    // Dialogs and unknown routes: stay out of the way
    if (route == null || route in NoTryTypingRoutes) return

    var text by rememberSaveable { mutableStateOf("") }
    TextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(stringResource(R.string.settings_try_typing_here)) },
        leadingIcon = {
            Icon(painterResource(R.drawable.keyboard), contentDescription = null)
        },
        maxLines = 3,
        shape = RoundedCornerShape(SettingsRadius.Large),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
            focusedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    )
}