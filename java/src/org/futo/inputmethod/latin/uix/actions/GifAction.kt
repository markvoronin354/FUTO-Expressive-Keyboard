package org.futo.inputmethod.latin.uix.actions

/*
 * GIF panel: categories, search, endless grid; tap a GIF to send it (or its link if the app can't take GIFs).
 * Ported from Expressive Keyboard (MIT), GifPanel in EK:Panels.kt and commitGif in EK:KeyboardService.kt.
 */

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionHeaderSearch
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.KeyboardManagerForAction
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.actions.clipboard.CLIPBOARD_AUTHORITY
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardPasteRequest
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardProviderState
import org.futo.inputmethod.latin.uix.gif.GifCatalog
import org.futo.inputmethod.latin.uix.gif.GifGiphyKey
import org.futo.inputmethod.latin.uix.gif.GifImageLoader
import org.futo.inputmethod.latin.uix.gif.GifKlipyKey
import org.futo.inputmethod.latin.uix.gif.GifResult
import org.futo.inputmethod.latin.uix.settings.SettingTextField
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.UserSetting
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.userSettingDecorationOnly
import java.io.File
import java.net.URL

/** Types a GIF into the app: as an image when the field takes GIFs, as a link otherwise. */
private fun sendGif(manager: KeyboardManagerForAction, gif: GifResult) {
    val context = manager.getContext()
    val base = manager.getLatinIMEForDebug().getBaseInputConnection()
    fun sendLink() {
        base?.let {
            it.finishComposingText()
            it.commitText("${gif.fullGifUrl} ", 1)
        }
    }

    if (!manager.appSupportsImageInsertion("image/gif", true)) {
        sendLink()
        Toast.makeText(context, R.string.gif_sent_link, Toast.LENGTH_SHORT).show()
        return
    }

    manager.getLifecycleScope().launch {
        val uri = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "gifs").apply { mkdirs() }
                // Don't keep downloads forever
                dir.listFiles()?.forEach {
                    if (System.currentTimeMillis() - it.lastModified() > 24L * 60L * 60L * 1000L) it.delete()
                }
                val file = File(dir, "gif_${gif.id.filter { c -> c.isLetterOrDigit() }}.gif")
                if (!file.exists() || file.length() == 0L) {
                    URL(gif.fullGifUrl).openStream().use { input -> file.outputStream().use { input.copyTo(it) } }
                }
                val request = ClipboardProviderState.addRequest(
                    ClipboardPasteRequest(file, "image/gif", System.currentTimeMillis() + 5L * 60L * 1000L)
                )
                "content://${CLIPBOARD_AUTHORITY}/clip/$request".toUri()
            }.getOrNull()
        }
        if (uri == null || !manager.typeUri(uri, listOf("image/gif"), true)) sendLink()
    }
}

@Composable
private fun GifContents(manager: KeyboardManagerForAction, searchText: androidx.compose.runtime.MutableState<String>) {
    val context = LocalContext.current
    val scheme = LocalKeyboardScheme.current
    val loader = remember { GifImageLoader.get(context) }
    val klipyKey = useDataStoreValue(GifKlipyKey)
    val giphyKey = useDataStoreValue(GifGiphyKey)
    val online = GifCatalog.online(klipyKey, giphyKey)

    // A typed search beats the category; empty search means the selected category
    val search = searchText.value.trim()
    var cat by remember { mutableIntStateOf(0) }
    val gifs = remember { mutableStateListOf<GifResult>() }
    var next by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val (title, catQuery) = GifCatalog.categories[cat]
    val query = search.ifEmpty { catQuery }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    suspend fun load(reset: Boolean) {
        if (loading) return
        loading = true
        val page = GifCatalog.fetch(title, query, if (reset) null else next, klipyKey, giphyKey)
        if (reset) gifs.clear()
        gifs.addAll(page.items.filter { n -> gifs.none { it.id == n.id } })
        next = page.next
        error = page.error
        loading = false
    }

    LaunchedEffect(query, klipyKey, giphyKey) {
        next = null
        loading = false
        if (search.isNotEmpty()) kotlinx.coroutines.delay(400L) // let the user finish typing
        load(true)
        grid.scrollToItem(0)
    }

    // Scrolled close to the end: next page
    val nearEnd by remember { derivedStateOf { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= gifs.size - 8 } == true } }
    LaunchedEffect(nearEnd, next) {
        if (nearEnd && next != null && !loading) load(false)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GifCatalog.categories.forEachIndexed { i, (label, _) ->
                val selected = i == cat && search.isEmpty()
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(if (selected) scheme.primary else scheme.keyboardContainer)
                        .clickable {
                            cat = i
                            searchText.value = "" // a category resets the search
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        label,
                        color = if (selected) scheme.onPrimary else scheme.onKeyboardContainer,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (!online) {
            Text(
                stringResource(R.string.gif_built_in_hint),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        Box(Modifier.weight(1.0f).fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 110.dp),
                state = grid,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(gifs, key = { it.id }) { gif ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(96.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(scheme.keyboardContainer)
                            .clickable { sendGif(manager, gif) }
                    ) {
                        AsyncImage(
                            model = gif.previewUrl,
                            imageLoader = loader,
                            contentDescription = gif.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                if (loading) item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    }
                }
            }
            if (!loading && gifs.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (error != null) stringResource(R.string.gif_load_failed, error.orEmpty()) else stringResource(R.string.gif_nothing_found),
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (error != null) {
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { scope.launch { load(true) } }) { Text(stringResource(R.string.gif_retry)) }
                    }
                }
            }
        }
    }
}

private val GifSettingsMenu = UserSettingsMenu(
    title = R.string.action_gif_title,
    navPath = "gif", registerNavPath = true,
    settings = listOf(
        userSettingDecorationOnly { Tip(stringResource(R.string.gif_settings_privacy)) },
        UserSetting(name = R.string.gif_settings_klipy_key, subtitle = R.string.gif_settings_klipy_key_subtitle) {
            SettingTextField(
                title = stringResource(R.string.gif_settings_klipy_key),
                placeholder = stringResource(R.string.gif_settings_klipy_key_subtitle),
                field = GifKlipyKey
            )
        },
        UserSetting(name = R.string.gif_settings_giphy_key, subtitle = R.string.gif_settings_giphy_key_subtitle) {
            SettingTextField(
                title = stringResource(R.string.gif_settings_giphy_key),
                placeholder = stringResource(R.string.gif_settings_giphy_key_subtitle),
                field = GifGiphyKey
            )
        },
    )
)

val GifAction = Action(
    icon = R.drawable.gif_icon,
    name = R.string.action_gif_title,
    simplePressImpl = null,
    canShowKeyboard = true,
    settingsMenu = GifSettingsMenu,
    windowImpl = { manager, _ ->
        val searching = mutableStateOf(false)
        val searchText = mutableStateOf("")
        object : ActionWindow() {
            @Composable
            override fun windowName(): String = stringResource(R.string.action_gif_title)

            @Composable
            override fun WindowTitleBar(rowScope: RowScope) = with(rowScope) {
                if (searching.value) {
                    ActionHeaderSearch(
                        searchText, Modifier.weight(1.0f),
                        placeholder = stringResource(R.string.gif_search_hint)
                    )
                    return
                }
                Text(windowName(), modifier = Modifier.align(Alignment.CenterVertically))
                Spacer(modifier = Modifier.weight(1.0f))
                IconButton(onClick = { searching.value = true }) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.gif_search))
                }
            }

            @Composable
            override fun WindowContents(keyboardShown: Boolean) {
                GifContents(manager, searchText)
            }
        }
    },
)
