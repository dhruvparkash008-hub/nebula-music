package com.auramusic.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.PlaybackAudioInfo
import com.auramusic.core.model.Track
import com.auramusic.core.ui.theme.AuraTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsForNerdsSheet(
    track: Track,
    audioInfo: PlaybackAudioInfo,
    playbackSpeed: Float,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AuraTheme.colors.surfaceCardElevated,
        contentColor = AuraTheme.colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Stats for Nerds",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AuraTheme.colors.textPrimary
            )
            HorizontalDivider(color = AuraTheme.colors.dividerSubtle)

            StatLine("Track", "${track.title} — ${track.artist}")
            StatLine("Source", track.sourceType.name)
            StatLine("Verified Codec", audioInfo.codec)
            StatLine("Bitrate", "${audioInfo.bitrateKbps} kbps")
            StatLine("Sample Rate", "${audioInfo.sampleRateHz} Hz")
            StatLine("Bit Depth", "${audioInfo.bitDepth}-bit")
            StatLine("Lossless", if (audioInfo.isLossless) "Yes (Lossless)" else "No (Lossy)")
            StatLine("Output Device", audioInfo.outputDeviceName)
            StatLine("Bit-Perfect USB DAC", if (audioInfo.isBitPerfectActive) "Active" else "Inactive")
            StatLine("Playback Speed", "${"%.2f".format(playbackSpeed)}x")

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraTheme.colors.textSecondary)
        Text(
            text = value,
            style = AuraTheme.typographyTokens.TabularTimestamp,
            fontWeight = FontWeight.SemiBold,
            color = AuraTheme.colors.textPrimary
        )
    }
}
