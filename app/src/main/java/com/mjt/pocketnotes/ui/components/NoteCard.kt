package com.mjt.pocketnotes.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.data.HomeSection
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.data.NoteLayout
import com.mjt.pocketnotes.ui.theme.AppColors
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii
import com.mjt.pocketnotes.util.Dates

/** Single note presentation used by grid, list and compact layouts. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    layout: NoteLayout,
    section: HomeSection,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    selectionMode: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = if (layout == NoteLayout.Compact) Radii.sm else Radii.md
    val background = when {
        selected -> colors.accentSoft
        layout == NoteLayout.Compact -> colors.background
        else -> colors.surface
    }
    val border = if (selected) colors.accent.copy(alpha = 0.55f) else colors.outline

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongPress,
                onLongClickLabel = "Select note",
            ),
    ) {
        when (layout) {
            NoteLayout.Grid -> GridBody(note, section, colors)
            NoteLayout.List -> ListBody(note, section, colors)
            NoteLayout.Compact -> CompactBody(note, colors)
        }
        if (selectionMode) {
            SelectionDot(selected, Modifier.align(Alignment.TopEnd).padding(10.dp))
        }
    }
}

@Composable
private fun SelectionDot(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val scale by animateFloatAsState(
        if (selected) 1f else 0.85f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "selection dot",
    )
    Box(
        modifier.size(20.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.surfaceRaised)
            .border(1.dp, if (selected) colors.accent else colors.outlineStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(selected, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            Icon(Icons.Default.Check, null, tint = colors.onAccent, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun Meta(note: Note, section: HomeSection, colors: AppColors) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(Dates.relative(note.updatedAt), color = colors.textTertiary, fontSize = 11.sp, maxLines = 1)
        if (section != HomeSection.Pinned && note.pinned) {
            Icon(Icons.Default.PushPin, "Pinned", tint = colors.textTertiary, modifier = Modifier.size(11.dp))
        }
        if (section != HomeSection.Favorites && note.favorite) {
            Icon(Icons.Default.Star, "Favorite", tint = colors.accent, modifier = Modifier.size(11.dp))
        }
    }
}

@Composable
private fun GridBody(note: Note, section: HomeSection, colors: AppColors) {
    Column(Modifier.padding(14.dp).heightIn(min = 112.dp)) {
        Meta(note, section, colors)
        Spacer(Modifier.height(8.dp))
        Text(
            note.title.ifBlank { note.preview.take(40).ifBlank { "Untitled" } },
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            note.preview.ifBlank { "No additional text" },
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ListBody(note: Note, section: HomeSection, colors: AppColors) {
    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                note.title.ifBlank { note.preview.take(40).ifBlank { "Untitled" } },
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.preview.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    note.preview,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Meta(note, section, colors)
        }
        if (note.pinned) {
            Icon(Icons.Default.PushPin, null, tint = colors.textTertiary, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun CompactBody(note: Note, colors: AppColors) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (note.pinned) colors.accent else colors.outlineStrong))
        Spacer(Modifier.width(10.dp))
        Text(
            note.title.ifBlank { note.preview.take(50).ifBlank { "Untitled" } },
            color = colors.textPrimary,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(Dates.relative(note.updatedAt), color = colors.textTertiary, fontSize = 11.sp)
    }
}
