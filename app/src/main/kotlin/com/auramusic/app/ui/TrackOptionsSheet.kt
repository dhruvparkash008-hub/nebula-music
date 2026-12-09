package com.auramusic.app.ui

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.auramusic.core.ui.motion.springPressScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.core.model.AudioSourceType
import com.auramusic.core.model.Track
import com.auramusic.core.ui.components.AuraArtwork
import com.auramusic.core.ui.motion.AudioQualityBadge
import com.auramusic.core.ui.theme.AuraTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    onDismiss: () -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onUpgradeQuality: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onToggleLike: (Track) -> Unit,
    onShareSongLink: (Track) -> Unit = {},
    onShowStatsForNerds: (Track) -> Unit = {},
    onAddToPlaylist: (Track) -> Unit = {}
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuraArtwork(
                    artworkUrl = track.artworkUrl,
                    contentDescription = track.title,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(54.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AuraTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    AudioQualityBadge(
                        formatLabel = track.formatLabel,
                        sampleRateHz = track.sampleRateHz,
                        bitDepth = track.bitDepth,
                        isLossless = track.sourceType == AudioSourceType.LOCAL_FLAC ||
                            track.sourceType == AudioSourceType.LOSSLESS_PROVIDER,
                        bitrateKbps = track.bitrateKbps,
                        compact = true
                    )
                }
            }

            HorizontalDivider(color = AuraTheme.colors.dividerSubtle)

            OptionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = "Play Next",
                onClick = {
                    onPlayNext(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = Icons.Rounded.AddToQueue,
                label = "Add to Queue",
                onClick = {
                    onAddToQueue(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = "Add to playlist",
                onClick = {
                    onAddToPlaylist(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = Icons.Rounded.HighQuality,
                label = "Upgrade Quality (Find Lossless FLAC)",
                tint = AuraTheme.colors.losslessGold,
                onClick = {
                    onUpgradeQuality(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = Icons.Rounded.Download,
                label = if (track.isDownloaded) "Downloaded Offline" else "Download Offline",
                onClick = {
                    onDownload(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (track.isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                tint = if (track.isLiked) AuraTheme.colors.accent else AuraTheme.colors.textPrimary,
                onClick = {
                    onToggleLike(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = Icons.Rounded.Share,
                label = "Share via Song.link (Odesli)",
                onClick = {
                    onShareSongLink(track)
                    onDismiss()
                }
            )
            OptionRow(
                icon = Icons.Rounded.Info,
                label = "Stats for Nerds",
                onClick = {
                    onDismiss()
                    onShowStatsForNerds(track)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    label: String,
    tint: Color = AuraTheme.colors.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(RoundedCornerShape(AuraTheme.radius.chip))
            .springPressScale(pressedScale = 0.98f, onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = AuraTheme.colors.textPrimary
        )
    }
}
