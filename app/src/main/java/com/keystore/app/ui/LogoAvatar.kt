package com.keystore.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keystore.app.data.AppSettings
import com.keystore.app.data.model.VaultEntry
import com.keystore.app.logo.BrandCatalog

/**
 * Shows a service logo. Offline path (always available): a rounded, on-brand
 * monogram. Online path (only if the user enabled it): the fetched favicon,
 * falling back to the monogram until/if it loads.
 */
@Composable
fun LogoAvatar(entry: VaultEntry, size: Dp = 44.dp) {
    val brand = remember(entry.website, entry.title) {
        BrandCatalog.match(entry.website.ifBlank { entry.title })
    }
    val domain = entry.website.ifBlank { brand?.domain ?: "" }.ifBlank { null }
    val color = brand?.color ?: BrandCatalog.fallbackColor(entry.title.ifBlank { "?" })
    val initial = brand?.initial ?: entry.title.firstOrNull()?.uppercase() ?: "?"

    LogoAvatarCore(domain = domain, color = color, initial = initial, size = size)
}

@Composable
fun LogoAvatarCore(domain: String?, color: Color, initial: String, size: Dp = 44.dp) {
    val graph = rememberGraph()
    val settings by graph.settings.flow.collectAsState(initial = AppSettings.Settings())
    var bitmap by remember(domain) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(domain, settings.fetchLogosOnline) {
        bitmap = if (domain != null) {
            graph.logoRepository.logo(domain, allowNetwork = settings.fetchLogosOnline)
        } else {
            null
        }
    }

    val shape = RoundedCornerShape(size / 4)
    Box(
        modifier = Modifier.size(size).clip(shape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(size).clip(shape).padding(size / 8),
            )
        } else {
            val onColor = if (color.luminance() > 0.55f) Color(0xFF14161C) else Color.White
            Text(
                initial,
                color = onColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value / 2.2f).sp,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
