package com.keystore.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.keystore.app.ui.theme.Brand

@Composable
private fun isDark() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Soft, brand-tinted elevation; flat in dark mode (shadows read as muddy there). */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 14.dp): Modifier =
    if (isDark()) this
    else this.shadow(elevation, shape, ambientColor = Brand.Red.copy(alpha = 0.10f), spotColor = Brand.Red.copy(alpha = 0.16f))

/** App canvas: the themed background with two soft brand-tinted glows. */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val glow = if (isDark()) Brand.Red.copy(alpha = 0.16f) else Color(0xFFFFE0E3)
    Box(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .background(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(0f, 0f), radius = 1100f))
            .background(Brush.radialGradient(listOf(glow.copy(alpha = glow.alpha * 0.6f), Color.Transparent), center = Offset(1400f, 2200f), radius = 1200f)),
    ) {
        // No Surface at the root, so pin the content colour (dark mode would
        // otherwise inherit black text on the dark canvas).
        val scope = this
        CompositionLocalProvider(LocalContentColor provides cs.onBackground) { scope.content() }
    }
}

/** Rounded surface card with a soft shadow. */
@Composable
fun WhiteCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.softShadow(shape), shape = shape, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** Full-width gradient pill button (primary call to action). */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .height(56.dp)
            .then(if (enabled) Modifier.softShadow(shape, 12.dp) else Modifier)
            .clip(shape)
            .background(if (enabled) Brand.buttonGradient else Brush.linearGradient(listOf(Color(0xFFB8BCC6), Color(0xFFB8BCC6))))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            icon?.let { Icon(it, contentDescription = null, tint = Color.White) }
            Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Circular quick action with a label underneath. */
@Composable
fun CircleAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(Modifier.size(58.dp).softShadow(CircleShape, 10.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Selectable pill chip (e.g. category filters). */
@Composable
fun PillChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .then(if (selected) Modifier.softShadow(shape, 8.dp) else Modifier)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text, style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

data class NavItem(val icon: ImageVector, val label: String, val selected: Boolean, val onClick: () -> Unit)

/** Floating pill bottom bar with a raised gradient center action (e.g. add). */
@Composable
fun PillBottomBar(left: NavItem, center: NavItem, right: NavItem) {
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(50)
        Surface(Modifier.fillMaxWidth().height(66.dp).softShadow(shape, 18.dp), shape = shape, color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                NavButton(left, Modifier.weight(1f))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .softShadow(CircleShape, 10.dp)
                            .clip(CircleShape)
                            .background(Brand.buttonGradient)
                            .clickable(role = Role.Button, onClick = center.onClick)
                            .semantics { contentDescription = center.label },
                        contentAlignment = Alignment.Center,
                    ) { Icon(center.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp)) }
                }
                NavButton(right, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavButton(item: NavItem, modifier: Modifier) {
    val tint = if (item.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(CircleShape).clickable(role = Role.Tab, onClick = item.onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

/** Transparent center-aligned top bar with a circular, shadowed back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    CenterAlignedTopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(start = 12.dp).size(44.dp).softShadow(CircleShape, 8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        ),
    )
}
