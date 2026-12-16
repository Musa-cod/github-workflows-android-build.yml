package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.R
import com.example.data.local.NoteWithDetails
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
  fun noteRepository(): com.example.data.repository.NoteRepository
}

class InkVaultWidget : GlanceAppWidget() {

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val entryPoint =
      EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
    val recentNotes = runCatching { entryPoint.noteRepository().getRecentNotesForWidget(4) }
      .getOrDefault(emptyList())

    provideContent {
      GlanceTheme {
        WidgetContent(context = context, notes = recentNotes)
      }
    }
  }

  @Composable
  private fun WidgetContent(context: Context, notes: List<NoteWithDetails>) {
    val newNoteIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_CREATE_NOTE, true)
      }

    Column(
      modifier =
        GlanceModifier
          .fillMaxSize()
          .background(GlanceTheme.colors.surface)
          .padding(14.dp),
    ) {
      Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = context.getString(R.string.app_name),
          style =
            TextStyle(
              color = GlanceTheme.colors.primary,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            ),
          modifier = GlanceModifier.defaultWeight(),
        )
        Text(
          text = "+ ${context.getString(R.string.new_note)}",
          style =
            TextStyle(
              color = GlanceTheme.colors.primary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            ),
          modifier = GlanceModifier.clickable(actionStartActivity(newNoteIntent)).padding(4.dp),
        )
      }

      Spacer(modifier = GlanceModifier.height(8.dp))

      if (notes.isEmpty()) {
        Text(
          text = context.getString(R.string.empty_notes_title),
          style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
        )
      } else {
        notes.forEach { item ->
          val openIntent =
            Intent(context, MainActivity::class.java).apply {
              flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
              putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, item.note.id)
            }
          val displayTitle = item.note.title.ifBlank { context.getString(R.string.untitled_note) }
          val prefix = if (item.note.isPinned) "📌 " else ""
          val preview =
            if (item.note.isLocked) context.getString(R.string.locked_note_preview)
            else item.note.contentMarkdown.lineSequence().firstOrNull().orEmpty().take(55)

          Column(
            modifier =
              GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(openIntent))
                .padding(vertical = 4.dp),
          ) {
            Text(
              text = "$prefix$displayTitle",
              style =
                TextStyle(
                  color = GlanceTheme.colors.onSurface,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                ),
              maxLines = 1,
            )
            if (preview.isNotBlank()) {
              Text(
                text = preview,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}

class InkVaultWidgetReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = InkVaultWidget()
}

@Singleton
class WidgetUpdater @Inject constructor() {
  suspend fun refreshWidgets(context: Context) {
    runCatching {
      val manager = GlanceAppWidgetManager(context)
      val ids = manager.getGlanceIds(InkVaultWidget::class.java)
      val widget = InkVaultWidget()
      ids.forEach { widget.update(context, it) }
    }
  }
}
