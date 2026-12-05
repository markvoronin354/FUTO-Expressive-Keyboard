package org.futo.inputmethod.latin.uix.settings.pages.themes

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.findActivity
import org.futo.inputmethod.latin.uix.settings.IMPORT_RESOURCE_FILE_REQUEST
import org.futo.inputmethod.latin.uix.settings.Route
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.theme.ZipThemes
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.theme.selector.ThemePicker
import org.futo.inputmethod.latin.uix.theme.selector.ZipThemePreview
import org.futo.inputmethod.latin.uix.urlEncode


@Composable
fun DeleteCustomThemeDialog(name: String, navController: NavHostController) {
    val context = LocalContext.current
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        icon = {
        },
        title = {
            Text(stringResource(R.string.theme_settings_custom_theme_delete_title), style = Typography.Body.MediumMl, color = MaterialTheme.colorScheme.onPrimaryContainer)
        },
        text = {
            ZipThemePreview(ZipThemes.custom(name), true, Modifier, null) { }
        },
        onDismissRequest = {
            navController.navigateUp()
        },
        confirmButton = {
            OutlinedButton(onClick = {
                ZipThemes.delete(context, ZipThemes.custom(name))
                navController.navigateUp()
            }) {
                Text(stringResource(R.string.theme_settings_custom_theme_delete_confirm), color = MaterialTheme.colorScheme.primary, style = Typography.Body.Medium)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                navController.navigateUp()
            }) {
                Text(stringResource(R.string.theme_settings_custom_theme_delete_cancel), color = MaterialTheme.colorScheme.primary, style = Typography.Body.Medium)
            }
        }
    )
}

@Composable
fun CustomThemeDialog(navController: NavHostController = rememberNavController()) {
    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? ->
            uri ?: return@rememberLauncherForActivityResult
            navController.navigateUp()
            navController.navigate(Route.CustomTheme(uri.toString()))
        }
    )

    val context = LocalContext.current
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        icon = {
        },
        title = {
            Text(stringResource(R.string.theme_settings_add_new_theme), style = Typography.Body.MediumMl, color = MaterialTheme.colorScheme.onPrimaryContainer)
        },
        text = {
            Text(stringResource(R.string.theme_settings_add_new_theme_question))
        },
        onDismissRequest = {
            navController.navigateUp()
        },
        confirmButton = {
            OutlinedButton(onClick = {
                pickLauncher.launch("image/*")
                //navController.navigateUp()
            }) {
                Text(stringResource(R.string.theme_customizer_select_background_image_button), color = MaterialTheme.colorScheme.primary, style = Typography.Body.Medium)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/zip"
                }
                findActivity(context)!!.startActivityForResult(intent, IMPORT_RESOURCE_FILE_REQUEST)

                navController.navigateUp()
            }) {
                Text(stringResource(R.string.theme_customizer_load_custom_theme_file), color = MaterialTheme.colorScheme.primary, style = Typography.Body.Medium)
            }
        }
    )
}

@Preview
@Composable
fun ThemeScreen(navController: NavHostController = rememberNavController()) {
    // To see a theme on the keyboard, use the typing field pinned under every settings page
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTitle(stringResource(R.string.theme_settings_title), showBack = true, navController)
        ThemePicker(
            onDeleteCustomTheme = { navController.navigate(Route.DeleteTheme(it)) },
            onCustomTheme = { navController.navigate("customThemeDialog") },
            showThemeColor = true,
        )
    }
}