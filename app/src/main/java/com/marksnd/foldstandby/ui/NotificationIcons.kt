package com.marksnd.foldstandby.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.marksnd.foldstandby.service.NotificationBus

/** App icons for currently active notifications; no notification contents are exposed. */
@Composable
internal fun NotificationIcons(modifier: Modifier = Modifier) {
    val packages by NotificationBus.activeApps.collectAsState()
    val context = LocalContext.current
    if (packages.isEmpty()) return
    val palette = LocalPalette.current
    Row(modifier.padding(top = 4.dp).semantics { contentDescription = "앱 알림 ${packages.size}개" },
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        packages.take(4).forEach { pkg ->
            val icon = remember(pkg) { runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(48, 48).asImageBitmap() }.getOrNull() }
            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(19.dp).clip(RoundedCornerShape(5.dp)))
        }
        if (packages.size > 4) Label("+${packages.size - 4}", 12.dp, palette.primary)
    }
}
