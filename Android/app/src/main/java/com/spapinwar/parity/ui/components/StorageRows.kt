package com.spapinwar.parity.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spapinwar.parity.R
import com.spapinwar.parity.data.Disk
import com.spapinwar.parity.data.Share
import com.spapinwar.parity.ui.UnraidFormat
import com.spapinwar.parity.ui.diskHealth
import com.spapinwar.parity.ui.usageLevel
import com.spapinwar.parity.ui.theme.Parity

@Composable
fun DiskRow(disk: Disk) {
    val colors = Parity.colors
    val (icon, tint) = when (disk.type?.lowercase()) {
        "parity" -> Icons.Rounded.VerifiedUser to colors.blue
        "cache" -> Icons.Rounded.Bolt to colors.orange
        "flash", "boot" -> Icons.Rounded.Memory to colors.gray
        else -> Icons.Rounded.Storage to colors.gray
    }
    val fsSize = disk.fsSize?.takeIf { it > 0 }
    val usedFraction = fsSize?.let { size -> disk.fsUsed?.let { it / size } }
    val health = diskHealth(disk.status)
    val usedLabel = stringResource(R.string.dashboard_used).lowercase()
    val subtitle = buildList {
        if (fsSize != null && usedFraction != null) {
            add("${UnraidFormat.sizeKilobytes(fsSize * usedFraction) ?: ""} $usedLabel")
        }
        UnraidFormat.size(disk.size)?.let(::add)
        disk.fsType?.let(::add)
        disk.device?.let(::add)
    }.filter { it.isNotBlank() }.joinToString(" · ")

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    UnraidFormat.diskName(disk.name),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (health != null) {
                    if (health.ok) {
                        Icon(
                            Icons.Rounded.Verified,
                            contentDescription = stringResource(R.string.native_healthy),
                            modifier = Modifier.size(14.dp),
                            tint = colors.green,
                        )
                    } else {
                        val healthTint = if (health.notPresent) colors.secondaryText else colors.red
                        Text(
                            health.text,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(healthTint.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = healthTint,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (usedFraction != null) {
                    Text(
                        UnraidFormat.percent(usedFraction * 100),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
            }
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (usedFraction != null) {
                UsageBar(
                    usedFraction,
                    levelColor(usageLevel(usedFraction), good = colors.blue),
                    Modifier.padding(top = 3.dp),
                    height = 5.dp,
                )
            }
        }
        val temp = disk.temp
        if (temp != null && temp > 0) TemperaturePill(temp)
    }
}

@Composable
fun ShareRow(share: Share) {
    val colors = Parity.colors
    val used = share.used
    val free = share.free
    val usedFraction = if (used != null && free != null && used + free > 0) used / (used + free) else null
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(Icons.Rounded.Folder, colors.cyan)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    share.name,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                UnraidFormat.sizeKilobytes(used)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                }
            }
            if (!share.comment.isNullOrEmpty()) {
                Text(
                    share.comment,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (usedFraction != null) {
                UsageBar(usedFraction, colors.cyan, Modifier.padding(top = 3.dp), height = 5.dp)
            }
        }
    }
}
