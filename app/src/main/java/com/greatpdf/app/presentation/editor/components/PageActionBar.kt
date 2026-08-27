package com.greatpdf.app.presentation.editor.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PageActionBar(
    onAddPage: () -> Unit,
    onRotate: () -> Unit,
    onAnnotate: () -> Unit,
    onFilter: () -> Unit,
    onDelete: () -> Unit,
    onOpenTools: () -> Unit,
    isPageSelected: Boolean,
    selectedCount: Int = 0,
    modifier: Modifier = Modifier
) {
    BottomAppBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = onAddPage) {
                Icon(Icons.Default.Add, contentDescription = "Add Page")
            }
            IconButton(onClick = onRotate) {
                Icon(
                    imageVector = Icons.Default.Rotate90DegreesCw,
                    contentDescription = if (selectedCount > 0) "Rotate Selected ($selectedCount)" else "Rotate All Pages",
                    tint = if (isPageSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onAnnotate,
                enabled = selectedCount == 1
            ) {
                Icon(
                    imageVector = Icons.Default.Draw,
                    contentDescription = "Annotate & Highlight",
                    tint = if (selectedCount == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
            IconButton(
                onClick = onFilter,
                enabled = isPageSelected
            ) {
                Icon(
                    Icons.Default.ColorLens,
                    contentDescription = "Filter Page(s)",
                    tint = if (isPageSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = isPageSelected
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = if (selectedCount > 1) "Delete Selected ($selectedCount)" else "Delete Page",
                    tint = if (isPageSelected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
            IconButton(onClick = onOpenTools) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "PDF Tools",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
