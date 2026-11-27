package com.auramusic.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.AiHubConfig
import com.auramusic.core.model.AiProvider
import com.auramusic.core.model.AiRecommendationSet
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.TrackRow
import com.auramusic.core.ui.glass.LiquidGlassSurface
import com.auramusic.core.ui.theme.AuraTheme
import dev.chrisbanes.haze.HazeState

private val AI_QUICK_PROMPTS = listOf(
    "Late night neon drive",
    "High-energy gym bass",
    "Acoustic chill focus",
    "Dreamy indie & synthwave",
    "Upbeat pop party mix"
)

@Composable
fun AiHubScreen(
    config: AiHubConfig,
    recommendation: AiRecommendationSet?,
    isGenerating: Boolean,
    currentTrackId: String?,
    hazeState: HazeState,
    onBack: () -> Unit,
    onUpdateConfig: ((AiHubConfig) -> AiHubConfig) -> Unit,
    onGenerateMix: (String) -> Unit,
    onPlayMix: (AiRecommendationSet) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    var prompt by remember { mutableStateOf("") }
    var apiKeyInput by remember(config.apiKey) { mutableStateOf(config.apiKey) }
    var modelInput by remember(config.modelName) { mutableStateOf(config.modelName) }
    var endpointInput by remember(config.endpointUrl) { mutableStateOf(config.endpointUrl) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = AuraTheme.colors.textPrimary
                    )
                }
                Column {
                    Text(
                        text = "AI Hub",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary
                    )
                    Text(
                        text = "Smart Recommendations & BPM-Aware Automix",
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraTheme.colors.textSecondary
                    )
                }
            }
        }

        // Prompt & Generator Card
        item {
            LiquidGlassSurface(
                hazeState = hazeState,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Describe your vibe, mood, or activity") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AI_QUICK_PROMPTS) { chip ->
                            FilterChip(
                                selected = prompt == chip,
                                onClick = { prompt = chip },
                                label = { Text(chip) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AuraTheme.colors.accent,
                                    selectedLabelColor = AuraTheme.colors.textPrimary
                                )
                            )
                        }
                    }

                    Button(
                        onClick = { onGenerateMix(prompt.ifBlank { "Personalized mix based on my taste" }) },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = AuraTheme.colors.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                color = AuraTheme.colors.textPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Text("  Generate AI Mix", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Generated Mix Results
        if (recommendation != null && recommendation.tracks.isNotEmpty()) {
            item {
                LiquidGlassSurface(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = recommendation.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AuraTheme.colors.textPrimary
                        )
                        Text(
                            text = "${recommendation.moodDescription} • Automix Crossfade: ${recommendation.suggestedCrossfadeSeconds.toInt()}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTheme.colors.textSecondary
                        )
                        Button(
                            onClick = { onPlayMix(recommendation) },
                            colors = ButtonDefaults.buttonColors(containerColor = AuraTheme.colors.accent)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Text("Play with Smart Automix")
                        }
                    }
                }
            }

            itemsIndexed(recommendation.tracks, key = { _, t -> "ai_${t.id}" }) { index, track ->
                TrackRow(
                    track = track,
                    isPlaying = track.id == currentTrackId,
                    onClick = { onPlayTracks(recommendation.tracks, index) },
                    onToggleLike = { onToggleLike(track) },
                    onMoreClick = { onTrackMoreClick(track) }
                )
            }
        }

        // AI Provider Setup Card
        item {
            LiquidGlassSurface(
                hazeState = hazeState,
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "AI Provider Configuration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable AI Hub", color = AuraTheme.colors.textPrimary)
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { enabled -> onUpdateConfig { it.copy(enabled = enabled) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = AuraTheme.colors.accent)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smart Automix Crossfade", color = AuraTheme.colors.textPrimary)
                        Switch(
                            checked = config.smartAutomixEnabled,
                            onCheckedChange = { automix -> onUpdateConfig { it.copy(smartAutomixEnabled = automix) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = AuraTheme.colors.accent)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiProvider.entries) { provider ->
                            FilterChip(
                                selected = config.provider == provider,
                                onClick = {
                                    endpointInput = provider.defaultEndpoint
                                    modelInput = provider.defaultModel
                                    onUpdateConfig {
                                        it.copy(
                                            provider = provider,
                                            endpointUrl = provider.defaultEndpoint,
                                            modelName = provider.defaultModel
                                        )
                                    }
                                },
                                label = { Text(provider.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AuraTheme.colors.accent,
                                    selectedLabelColor = AuraTheme.colors.textPrimary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Model Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endpointInput,
                        onValueChange = { endpointInput = it },
                        label = { Text("Endpoint URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateConfig {
                                it.copy(
                                    enabled = true,
                                    apiKey = apiKeyInput.trim(),
                                    modelName = modelInput.trim(),
                                    endpointUrl = endpointInput.trim()
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AuraTheme.colors.accent)
                    ) {
                        Text("Save AI Settings")
                    }
                }
            }
        }
    }
}
