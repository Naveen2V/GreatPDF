package com.greatpdf.app.presentation.editor.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greatpdf.app.domain.model.ImageFilterType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    currentFilter: ImageFilterType,
    onFilterSelected: (ImageFilterType) -> Unit,
    onDismissRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    
    val filterOptions = listOf(
        ImageFilterType.ORIGINAL to "Original",
        ImageFilterType.AUTO_ENHANCE to "Auto-Enhance",
        ImageFilterType.GRAYSCALE to "Grayscale",
        ImageFilterType.BLACK_AND_WHITE to "Black & White"
    )

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Apply Filter",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            filterOptions.forEach { (type, name) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onFilterSelected(type)
                            onDismissRequest()
                        }
                        .padding(vertical = 12.dp)
                ) {
                    RadioButton(
                        selected = currentFilter == type,
                        onClick = null // Handled by Row click
                    )
                    Text(
                        text = name,
                        modifier = Modifier.padding(start = 16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}
