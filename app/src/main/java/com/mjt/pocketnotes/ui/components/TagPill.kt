package com.mjt.pocketnotes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii

@Composable
fun TagPill(
    tag: String,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removable: Boolean = false,
) {
    val colors = LocalAppColors.current
    Row(
        Modifier
            .clip(Radii.pill)
            .background(colors.surface)
            .border(1.dp, colors.outline, Radii.pill)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 10.dp, end = if (removable) 6.dp else 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("#$tag", color = colors.textSecondary, fontSize = 12.sp)
        if (removable && onRemove != null) {
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(16.dp).clip(CircleShape).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Close, "Remove tag", tint = colors.textTertiary, modifier = Modifier.size(11.dp))
            }
        }
    }
}
