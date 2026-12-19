package com.example.lotuspondreader.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.lotuspondreader.models.UserSettings
import com.example.lotuspondreader.theme.MyApplicationTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onSettingsChanged: (UserSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAboutDialog by remember { mutableStateOf(false) }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Lotus Pond Reader") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Lotus Pond Reader is an interactive tool designed to help Mandarin learners master Traditional Chinese characters, with a specific focus on Taiwanese language patterns and cultural context.")

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Key Features", fontWeight = FontWeight.Bold)
                        Text("• Adaptive Difficulty: Choose from 8 TOCFL levels.\n• Interlinear Assistance: Toggle Pinyin/Zhuyin.\n• English Translations: Read natural English translations.\n• Vocabulary Practice: AI integrates custom words.\n• Wear OS Companion: Real-time story sync and reading on your wrist with support for physical crown scrolling.")
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("How to Use", fontWeight = FontWeight.Bold)
                        Text("1. Get a Gemini API key and enter it in Settings.\n2. Enter a plot or theme.\n3. Select your proficiency level.\n4. (Optional) Enter vocabulary to study.\n5. Create and wait for content.\n6. Toggle options on the story screen.\n7. Practice reading aloud.\n8. Your generated stories are automatically saved to your device's local database. You can access them anytime from the History tab and tap on any entry to read it again.")
                    }

                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            shape = CircleShape,
                            onClick = { uriHandler.openUri("https://en.wikipedia.org/wiki/Test_of_Chinese_as_a_Foreign_Language") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("TOCFL", maxLines = 1)
                        }
                        Button(
                            shape = CircleShape,
                            onClick = { uriHandler.openUri("https://aistudio.google.com/app/apikey") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Get API Key", maxLines = 1)
                        }
                    }

                    HorizontalDivider()

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            "Version 0.5.0 · Published December 13, 2026",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = CircleShape,
                    onClick = { showAboutDialog = false }
                ) {
                    Text("Close")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. API & Model
        SettingsGroupCard(title = "API & Model") {
            OutlinedTextField(
                value = settings.apiKey,
                onValueChange = { onSettingsChanged(settings.copy(apiKey = it)) },
                label = { Text("Gemini API key *") },
                placeholder = { Text("Enter your Google AI Studio API key") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                modifier = Modifier.fillMaxWidth(),
                supportingText = { Text("Your key is stored locally on your device.") }
            )

            var modelExpanded by remember { mutableStateOf(false) }
            val models = listOf(
                "gemini-flash-lite-latest",
                "gemini-flash-latest"
            )
            val modelLabels = mapOf(
                "gemini-flash-lite-latest" to "Gemini Flash Lite (Fast and cheap, best for most use cases)",
                "gemini-flash-latest" to "Gemini Flash (Takes longer, costs more, best for complex story ideas)"
            )

            ExposedDropdownMenuBox(
                expanded = modelExpanded,
                onExpandedChange = { modelExpanded = it },
            ) {
                OutlinedTextField(
                    value = modelLabels[settings.selectedModel] ?: settings.selectedModel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Gemini model") },
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = modelExpanded,
                    onDismissRequest = { modelExpanded = false }
                ) {
                    models.forEach { selectionOption ->
                        DropdownMenuItem(
                            text = { Text(modelLabels[selectionOption] ?: selectionOption) },
                            onClick = {
                                onSettingsChanged(settings.copy(selectedModel = selectionOption))
                                modelExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // 2. Story Generation Defaults
        SettingsGroupCard(title = "Story Generation Defaults") {
            SettingsToggleRow(
                title = "Generate Pinyin",
                subtitle = "Include tone-marked Pinyin automatically",
                checked = settings.generatePinyin,
                onCheckedChange = { onSettingsChanged(settings.copy(generatePinyin = it)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            SettingsToggleRow(
                title = "Generate Zhuyin",
                subtitle = "Include Bopomofo pronunciation automatically",
                checked = settings.generateZhuyin,
                onCheckedChange = { onSettingsChanged(settings.copy(generateZhuyin = it)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            SettingsToggleRow(
                title = "Generate English translation",
                subtitle = "Include sentence-by-sentence English translation",
                checked = settings.generateTranslation,
                onCheckedChange = { onSettingsChanged(settings.copy(generateTranslation = it)) }
            )
        }

        // 3. Appearance
        SettingsGroupCard(title = "Appearance") {
            val themeOptions = listOf("system", "light", "dark")
            val themeLabels = listOf("System", "Light", "Dark")

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                themeOptions.forEachIndexed { index, option ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                        onClick = { onSettingsChanged(settings.copy(themePreference = option)) },
                        selected = settings.themePreference == option,
                        icon = { SegmentedButtonDefaults.Icon(active = settings.themePreference == option) },
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(themeLabels[index])
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            SettingsToggleRow(
                title = "Dynamic color",
                subtitle = "Default uses Lotus Pond brand colors; enable to follow Android wallpaper colors (Android 12+)",
                checked = settings.useDynamicColor,
                onCheckedChange = { onSettingsChanged(settings.copy(useDynamicColor = it)) }
            )
        }

        // 4. Wear OS Companion
        SettingsGroupCard(title = "Wear OS Companion") {
            var wearOsLevelExpanded by remember { mutableStateOf(false) }
            val wearOsLevels = listOf(
                "Novice 1", "Novice 2", "A1 (Entry)", "A2 (Foundation)",
                "B3 (Intermediate)", "B4 (Upper Intermediate)",
                "C5 (Fluent)", "C6 (Advanced)"
            )

            ExposedDropdownMenuBox(
                expanded = wearOsLevelExpanded,
                onExpandedChange = { wearOsLevelExpanded = it },
            ) {
                OutlinedTextField(
                    value = settings.wearOsStoryLevel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Wear OS story generation level") },
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = wearOsLevelExpanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = wearOsLevelExpanded,
                    onDismissRequest = { wearOsLevelExpanded = false }
                ) {
                    wearOsLevels.forEach { selectionOption ->
                        DropdownMenuItem(
                            text = { Text(selectionOption) },
                            onClick = {
                                onSettingsChanged(settings.copy(wearOsStoryLevel = selectionOption))
                                wearOsLevelExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // 5. About
        FilledTonalButton(
            onClick = { showAboutDialog = true },
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("About Lotus Pond Reader", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsScreen(
                settings = UserSettings(apiKey = "sk-demo", useDynamicColor = false),
                onSettingsChanged = {}
            )
        }
    }
}
