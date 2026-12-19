package com.readfilestech.read_files_tech.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.readfilestech.read_files_tech.R
import com.readfilestech.read_files_tech.data.browse.FileEntry
import com.readfilestech.read_files_tech.ui.AppSnackbarHost
import com.readfilestech.read_files_tech.ui.explorer.ExplorerScreen
import com.readfilestech.read_files_tech.ui.explorer.PickMode
import com.readfilestech.read_files_tech.ui.navigation.Feature
import com.readfilestech.read_files_tech.ui.navigation.FileRouter
import com.readfilestech.read_files_tech.ui.navigation.FileTarget
import com.readfilestech.read_files_tech.ui.navigation.Routes
import com.readfilestech.read_files_tech.ui.theme.Damier

/**
 * The home (`HomeScreen` of the 2.15.3): the recent files and what to reach first, the tools, the
 * explorer. The explorer tab IS the explorer screen, with these tabs as its bottom bar.
 *
 * @param pickedFiles what the picker handed back ("Open a file"), until [onPickedFilesUsed].
 * @param pickedFolder what the folder chooser handed back to the explorer tab (copy / move to).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    pickedFiles: List<String>?,
    onPickedFilesUsed: () -> Unit,
    pickedFolder: String?,
    onPickedFolderUsed: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(HomeTab.HOME) }
    var query by rememberSaveable { mutableStateOf<String?>(null) }

    fun open(path: String) = viewModel.open(path) { entry: FileEntry ->
        when (val target = FileRouter.targetFor(entry)) {
            is FileTarget.Internal -> {
                onNavigate(target.route)
                true
            }
            FileTarget.External -> viewModel.launching.view(context, entry, chooser = false)
        }
    }

    LaunchedEffect(pickedFiles) {
        pickedFiles?.firstOrNull()?.let {
            onPickedFilesUsed()
            open(it)
        }
    }
    LifecycleResumeEffect(Unit) {
        viewModel.reload()
        onPauseOrDispose { }
    }
    // Back from a tab or a search goes to the home first; the explorer's own (selection, history) win.
    BackHandler(enabled = tab != HomeTab.HOME || query != null) {
        if (query != null) query = null else tab = HomeTab.HOME
    }

    val navigationBar: @Composable () -> Unit = { HomeNavigationBar(tab) { tab = it } }
    val openTitle = stringResource(R.string.home_open_file)
    if (tab == HomeTab.EXPLORER) {
        ExplorerScreen(
            pickedFolder = pickedFolder,
            onPickedFolderUsed = onPickedFolderUsed,
            onOpenTrash = { onNavigate(Routes.TRASH) },
            onOpenSearch = { onNavigate(Routes.SEARCH) },
            onChooseFolder = { onNavigate(Routes.explorer(it, pick = PickMode.FOLDER)) },
            onFolderChosen = {},
            onFilesChosen = {},
            onNavigate = onNavigate,
            onLeave = { tab = HomeTab.HOME },
            navigationBar = navigationBar,
        )
        return
    }

    Scaffold(
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            val searching = query
            if (searching != null) {
                SearchTopBar(searching, onQuery = { query = it }, onClose = { query = null })
            } else {
                HomeTopBar(
                    canSearch = tab == HomeTab.HOME && state.recents.isNotEmpty(),
                    onSearch = { query = "" },
                    onNavigate = onNavigate,
                )
            }
        },
        bottomBar = navigationBar,
        floatingActionButton = {
            if (query == null) {
                // The content form, not `text =` / `icon =`: that one left the button without a name for
                // TalkBack (Notes Tech 3.1.0) — seen again here, its text absent from the accessibility tree.
                // On the checkerboard's blue, white on it 6.0:1, as Notes Tech's "New note".
                ExtendedFloatingActionButton(
                    onClick = { onNavigate(Routes.picker(PickMode.FILE, FileRouter.VIEWABLE, openTitle)) },
                    containerColor = Damier.Blue,
                    contentColor = Damier.OnBlue,
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                    Spacer(Modifier.size(12.dp))
                    Text(openTitle)
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val searching = query
            when {
                searching != null -> RecentSearch(state, searching, onOpen = ::open)
                tab == HomeTab.HOME -> HomeContent(
                    state = state,
                    onOpen = ::open,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onShare = { viewModel.launching.share(context, listOf(it)) },
                    onRemove = viewModel::remove,
                    onNavigate = onNavigate,
                )
                else -> ToolsGrid(onNavigate)
            }
        }
    }
}

@Composable
private fun HomeNavigationBar(tab: HomeTab, onTab: (HomeTab) -> Unit) {
    NavigationBar {
        HomeTab.entries.forEach { each ->
            val (label, icon) = when (each) {
                HomeTab.HOME -> R.string.home_tab_home to Icons.Filled.Home
                HomeTab.TOOLS -> R.string.home_tab_tools to Icons.Outlined.Build
                HomeTab.EXPLORER -> R.string.explorer_title to Icons.Filled.Folder
            }
            NavigationBarItem(
                selected = tab == each,
                onClick = { onTab(each) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

/**
 * The home's bar, as the other apps': the app's icon and the name, the search of the recent files, and ⋮ for the
 * settings and About. The theme, which the 2.15.x chose from here, is in the settings' "Appearance".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(canSearch: Boolean, onSearch: () -> Unit, onNavigate: (String) -> Unit) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The app's icon (the checkered Files Tech mark until 3.0.2), on the home only, as in SMS Tech, Notes
                // Tech and App Manager Tech: decorative — the name beside it says it, and TalkBack would read "Read
                // Files Tech" twice. 28 dp, which the folder and its eye need; a 168 px picture (28 dp x 6) in
                // `nodpi`, not the 512 px splash logo: Compose shrinks without mipmaps, and a large picture comes out
                // jagged. No clip, the picture carries its own rounded corners.
                Image(
                    painter = painterResource(R.drawable.ic_app_logo),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.app_name),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
        },
        actions = {
            if (canSearch) {
                IconButton(onClick = onSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.home_search))
                }
            }
            HomeMenu(onNavigate)
        },
    )
}

/** ⋮: the settings and About. Named "More options", what it opens — not one of its entries. */
@Composable
private fun HomeMenu(onNavigate: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.feature_settings)) },
                leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                onClick = {
                    open = false
                    onNavigate(Routes.feature(Feature.SETTINGS))
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.feature_about)) },
                leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                onClick = {
                    open = false
                    onNavigate(Routes.feature(Feature.ABOUT))
                },
            )
        }
    }
}

/** Searching the recent files by name (`_FileSearchDelegate` of the 2.15.x), favourites included. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
        title = {
            TextField(
                value = query,
                onValueChange = onQuery,
                placeholder = { Text(stringResource(R.string.home_search_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
                modifier = Modifier.focusRequester(focus),
            )
        },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun RecentSearch(state: HomeUiState, query: String, onOpen: (String) -> Unit) {
    val found = state.recents.filter { it.name.contains(query, ignoreCase = true) }
    if (found.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
            Text(stringResource(R.string.home_no_result), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(found, key = { it.path }) { file -> RecentRow(file, onOpen = { onOpen(file.path) }, menu = null) }
    }
}
