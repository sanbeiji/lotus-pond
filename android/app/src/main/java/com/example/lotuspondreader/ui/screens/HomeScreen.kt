package com.example.lotuspondreader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.lotuspondreader.theme.MyApplicationTheme
import com.example.lotuspondreader.viewmodel.StoryUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    plot: String,
    onPlotChange: (String) -> Unit,
    skillLevel: String,
    onSkillLevelChange: (String) -> Unit,
    length: String,
    onLengthChange: (String) -> Unit,
    requiredTerms: String,
    onRequiredTermsChange: (String) -> Unit,
    uiState: StoryUiState,
    onGenerate: () -> Unit,
    selectedModel: String = "gemini-flash-lite-latest",
    onClearForm: () -> Unit = {},
    onResetError: () -> Unit = {},
    isGeneratingPrompt: Boolean = false,
    onSelectGenre: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val skillLevelOptions = listOf(
        "Novice 1" to "Novice 1",
        "Novice 2" to "Novice 2",
        "A1 (Entry)" to "A1 Entry",
        "A2 (Foundation)" to "A2 Foundation",
        "B3 (Intermediate)" to "B3 Interm.",
        "B4 (Upper Intermediate)" to "B4 Upper",
        "C5 (Fluent)" to "C5 Fluent",
        "C6 (Advanced)" to "C6 Adv."
    )
    val lengthOptions = listOf("200", "400", "600", "800", "1000")

    val genres = listOf(
        "Adventure", "Daily Life", "Fantasy", "Mystery",
        "Sci-Fi", "Historical", "Romance", "Pirates", "Music"
    )

    var selectedGenreToFetch by remember { mutableStateOf<String?>(null) }
    var showOverwriteConfirmation by remember { mutableStateOf(false) }

    if (showOverwriteConfirmation) {
        AlertDialog(
            onDismissRequest = {
                showOverwriteConfirmation = false
                selectedGenreToFetch = null
            },
            title = { Text("Overwrite Plot?") },
            text = { Text("Are you sure you want to overwrite your current plot text with a new AI-generated premise?") },
            confirmButton = {
                Button(
                    shape = CircleShape,
                    onClick = {
                        showOverwriteConfirmation = false
                        selectedGenreToFetch?.let { genre ->
                            onSelectGenre(genre)
                        }
                        selectedGenreToFetch = null
                    }
                ) {
                    Text("Overwrite")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showOverwriteConfirmation = false
                        selectedGenreToFetch = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Story Plot composer card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Story Plot *",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Describe a scene or theme in English or Mandarin",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        var genreExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = genreExpanded,
                            onExpandedChange = { if (!isGeneratingPrompt) genreExpanded = it }
                        ) {
                            FilledTonalButton(
                                onClick = { if (!isGeneratingPrompt) genreExpanded = true },
                                enabled = !isGeneratingPrompt,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            ) {
                                Text(
                                    text = "Inspire me",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "Choose genre",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            ExposedDropdownMenu(
                                expanded = genreExpanded,
                                onDismissRequest = { genreExpanded = false }
                            ) {
                                genres.forEach { genreOption ->
                                    DropdownMenuItem(
                                        text = { Text(genreOption) },
                                        onClick = {
                                            genreExpanded = false
                                            if (plot.isNotBlank()) {
                                                selectedGenreToFetch = genreOption
                                                showOverwriteConfirmation = true
                                            } else {
                                                onSelectGenre(genreOption)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = if (isGeneratingPrompt) "Generating premise..." else plot,
                        onValueChange = onPlotChange,
                        enabled = !isGeneratingPrompt,
                        placeholder = { Text("e.g. A college student looking for a night-market job in Kaohsiung…") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        trailingIcon = {
                            if (isGeneratingPrompt) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                }
            }

            // TOCFL Level chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Level (TOCFL band) *",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    skillLevelOptions.forEach { (value, label) ->
                        val selected = skillLevel == value
                        FilterChip(
                            selected = selected,
                            onClick = { onSkillLevelChange(value) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Done,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                                    )
                                }
                            } else null,
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
            }

            // Character length connected segmented button row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Number of Mandarin characters *",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    lengthOptions.forEachIndexed { index, option ->
                        val selected = length == option
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = lengthOptions.size),
                            onClick = { onLengthChange(option) },
                            selected = selected,
                            icon = {},
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primary,
                                activeContentColor = MaterialTheme.colorScheme.onPrimary,
                                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                activeBorderColor = MaterialTheme.colorScheme.primary,
                                inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Required vocabulary tonal card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Required Mandarin vocabulary (optional)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = requiredTerms,
                        onValueChange = onRequiredTermsChange,
                        placeholder = { Text("e.g. 電腦, 學習, 朋友") },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Expressive pill action row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalButton(
                    onClick = onClearForm,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    enabled = uiState !is StoryUiState.Loading && !isGeneratingPrompt
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onGenerate,
                    modifier = Modifier
                        .weight(2f)
                        .height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    enabled = plot.isNotBlank() && uiState !is StoryUiState.Loading && !isGeneratingPrompt
                ) {
                    if (uiState is StoryUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Weaving story…", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Text("Create story", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (uiState is StoryUiState.Error) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onResetError) {
                            Text(
                                "Dismiss",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenLightPreview() {
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        HomeScreen(
            plot = "A rainy afternoon near Lotus Pond in Kaohsiung",
            onPlotChange = {},
            skillLevel = "A2 (Foundation)",
            onSkillLevelChange = {},
            length = "400",
            onLengthChange = {},
            requiredTerms = "蓮池潭, 咖啡",
            onRequiredTermsChange = {},
            uiState = StoryUiState.Idle,
            onGenerate = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenDarkPreview() {
    MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeScreen(
                plot = "A rainy afternoon near Lotus Pond in Kaohsiung",
                onPlotChange = {},
                skillLevel = "A2 (Foundation)",
                onSkillLevelChange = {},
                length = "400",
                onLengthChange = {},
                requiredTerms = "蓮池潭, 咖啡",
                onRequiredTermsChange = {},
                uiState = StoryUiState.Idle,
                onGenerate = {}
            )
        }
    }
}
