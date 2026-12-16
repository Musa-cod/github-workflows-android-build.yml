package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.ui.screens.ArchiveAndTrashScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotebooksScreen
import com.example.ui.screens.NotesListScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object RouteNotes
@Serializable data object RouteNotebooks
@Serializable data object RouteSearch
@Serializable data object RouteFavorites
@Serializable data object RouteArchive
@Serializable data object RouteSettings
@Serializable data class RouteEditor(val noteId: Long, val voiceDictate: Boolean = false)

private data class TopLevelDestination(
  val route: Any,
  val labelRes: Int,
  val icon: ImageVector,
)

@Composable
fun InkVaultShell(
  preferences: UserPreferences,
  pendingOpenNoteId: Long?,
  pendingCreateNote: Boolean,
  onConsumeDeepLink: () -> Unit,
  onLockVaultNow: (() -> Unit)?,
) {
  val navController = rememberNavController()
  val scope = rememberCoroutineScope()
  val homeViewModel: HomeViewModel = hiltViewModel()

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDest = navBackStackEntry?.destination

  val isEditorScreen = currentDest?.hasRoute<RouteEditor>() == true

  LaunchedEffect(pendingOpenNoteId, pendingCreateNote) {
    if (pendingOpenNoteId != null && pendingOpenNoteId > 0L) {
      navController.navigate(RouteEditor(pendingOpenNoteId))
      onConsumeDeepLink()
    } else if (pendingCreateNote) {
      val newId = homeViewModel.createQuickNote()
      navController.navigate(RouteEditor(newId))
      onConsumeDeepLink()
    }
  }

  val topDestinations =
    listOf(
      TopLevelDestination(RouteNotes, R.string.nav_notes, Icons.AutoMirrored.Filled.Notes),
      TopLevelDestination(RouteNotebooks, R.string.nav_notebooks, Icons.Filled.Folder),
      TopLevelDestination(RouteSearch, R.string.nav_search, Icons.Filled.Search),
      TopLevelDestination(RouteFavorites, R.string.nav_favorites, Icons.Filled.Favorite),
      TopLevelDestination(RouteArchive, R.string.nav_archive, Icons.Filled.Archive),
      TopLevelDestination(RouteSettings, R.string.nav_settings, Icons.Filled.Settings),
    )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (!useNavigationRail && !isEditorScreen) {
          NavigationBar {
            topDestinations.forEach { dest ->
              val selected = currentDest?.hasRoute(dest.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(dest.route) {
                    popUpTo(RouteNotes) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = { Icon(dest.icon, contentDescription = stringResource(dest.labelRes)) },
                label = {
                  Text(
                    text = stringResource(dest.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavigationRail && !isEditorScreen) {
          NavigationRail {
            topDestinations.forEach { dest ->
              val selected = currentDest?.hasRoute(dest.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(dest.route) {
                    popUpTo(RouteNotes) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = { Icon(dest.icon, contentDescription = stringResource(dest.labelRes)) },
                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = RouteNotes,
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable<RouteNotes> {
            val notes by homeViewModel.activeNotes.collectAsStateWithLifecycle()
            val notebooks by homeViewModel.notebooks.collectAsStateWithLifecycle()
            val tags by homeViewModel.tags.collectAsStateWithLifecycle()
            val selectedNotebookId by homeViewModel.selectedNotebookId.collectAsStateWithLifecycle()
            val selectedTagId by homeViewModel.selectedTagId.collectAsStateWithLifecycle()
            val sortOrder by homeViewModel.sortOrder.collectAsStateWithLifecycle()

            NotesListScreen(
              notes = notes,
              notebooks = notebooks,
              tags = tags,
              selectedNotebookId = selectedNotebookId,
              selectedTagId = selectedTagId,
              sortOrder = sortOrder,
              onSelectNotebook = homeViewModel::selectNotebookFilter,
              onSelectTag = homeViewModel::selectTagFilter,
              onSortOrderChanged = homeViewModel::setSortOrder,
              onCreateNote = {
                scope.launch {
                  val newId = homeViewModel.createQuickNote()
                  navController.navigate(RouteEditor(newId))
                }
              },
              onVoiceNoteDictate = {
                scope.launch {
                  val newId = homeViewModel.createQuickNote()
                  navController.navigate(RouteEditor(newId, voiceDictate = true))
                }
              },
              onOpenNote = { id -> navController.navigate(RouteEditor(id)) },
              onTogglePin = homeViewModel::togglePin,
              onToggleFavorite = homeViewModel::toggleFavorite,
              onArchiveNote = { id -> homeViewModel.archiveNote(id, true) },
              onTrashNote = homeViewModel::moveToTrash,
              onReorderNotes = homeViewModel::reorderNotes,
              onLockVaultNow = onLockVaultNow,
            )
          }

          composable<RouteNotebooks> {
            val notebooks by homeViewModel.notebooks.collectAsStateWithLifecycle()
            val tags by homeViewModel.tags.collectAsStateWithLifecycle()
            NotebooksScreen(
              notebooks = notebooks,
              tags = tags,
              onCreateNotebook = homeViewModel::createNotebook,
              onRenameNotebook = homeViewModel::renameNotebook,
              onDeleteNotebook = homeViewModel::deleteNotebook,
              onOpenNotebookNotes = { nbId ->
                homeViewModel.selectNotebookFilter(nbId)
                navController.navigate(RouteNotes) {
                  popUpTo(RouteNotes) { inclusive = true }
                }
              },
              onOpenTagNotes = { tagId ->
                homeViewModel.selectTagFilter(tagId)
                navController.navigate(RouteNotes) {
                  popUpTo(RouteNotes) { inclusive = true }
                }
              },
            )
          }

          composable<RouteSearch> {
            val searchViewModel: SearchViewModel = hiltViewModel()
            val filter by searchViewModel.filter.collectAsStateWithLifecycle()
            val datePreset by searchViewModel.datePreset.collectAsStateWithLifecycle()
            val results by searchViewModel.results.collectAsStateWithLifecycle()
            val notebooks by searchViewModel.notebooks.collectAsStateWithLifecycle()
            val tags by searchViewModel.tags.collectAsStateWithLifecycle()

            SearchScreen(
              filter = filter,
              datePreset = datePreset,
              results = results,
              notebooks = notebooks,
              tags = tags,
              onQueryChange = searchViewModel::setQuery,
              onSelectNotebook = searchViewModel::setNotebook,
              onSelectTag = searchViewModel::setTag,
              onSelectAttachmentType = searchViewModel::setAttachmentType,
              onSelectDatePreset = searchViewModel::setDatePreset,
              onToggleIncludeArchived = searchViewModel::setIncludeArchived,
              onOpenNote = { id -> navController.navigate(RouteEditor(id)) },
            )
          }

          composable<RouteFavorites> {
            val favorites by homeViewModel.favoriteNotes.collectAsStateWithLifecycle()
            FavoritesScreen(
              notes = favorites,
              onOpenNote = { id -> navController.navigate(RouteEditor(id)) },
              onTogglePin = homeViewModel::togglePin,
              onToggleFavorite = homeViewModel::toggleFavorite,
              onArchiveNote = { id -> homeViewModel.archiveNote(id, true) },
              onTrashNote = homeViewModel::moveToTrash,
            )
          }

          composable<RouteArchive> {
            val archived by homeViewModel.archivedNotes.collectAsStateWithLifecycle()
            val deleted by homeViewModel.deletedNotes.collectAsStateWithLifecycle()
            ArchiveAndTrashScreen(
              archivedNotes = archived,
              deletedNotes = deleted,
              onOpenNote = { id -> navController.navigate(RouteEditor(id)) },
              onUnarchiveNote = { id -> homeViewModel.archiveNote(id, false) },
              onTrashNote = homeViewModel::moveToTrash,
              onRestoreFromTrash = homeViewModel::restoreFromTrash,
              onPermanentDelete = homeViewModel::permanentlyDelete,
            )
          }

          composable<RouteSettings> {
            SettingsScreen()
          }

          composable<RouteEditor> { backStackEntry ->
            val args = backStackEntry.toRoute<RouteEditor>()
            NoteEditorScreen(
              noteId = args.noteId,
              startWithVoiceDictation = args.voiceDictate,
              preferences = preferences,
              onNavigateBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}
