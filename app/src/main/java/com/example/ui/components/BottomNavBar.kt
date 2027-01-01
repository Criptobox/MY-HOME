package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMyHomeColors

enum class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("home", "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    ENERGY("energy", "Energía", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_tab_energy"),
    BATTERY("battery", "Batería", Icons.Filled.BatteryChargingFull, Icons.Outlined.BatteryStd, "nav_tab_battery"),
    SETTINGS("settings", "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_tab_settings")
}

@Composable
fun MyHomeBottomNavBar(
    selectedTab: TopTab,
    onSelectTab: (TopTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val dockShape = RoundedCornerShape(30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .shadow(
                elevation = if (ext.isDark) 24.dp else 14.dp,
                shape = dockShape,
                ambientColor = if (ext.isDark) Color(0x6600E676) else Color(0x28009B4D),
                spotColor = if (ext.isDark) Color(0x55000000) else Color(0x22000000)
            )
            .clip(dockShape)
            .background(
                if (ext.isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xA6132E27),
                            Color(0xB8061410)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xE8FFFFFF),
                            Color(0xCCF2FAF6)
                        )
                    )
                }
            )
            .drawBehind {
                // Crisp specular glass reflection line along top edge of dock
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (ext.isDark) 0.45f else 0.95f),
                            primaryColor.copy(alpha = 0.55f),
                            Color.White.copy(alpha = if (ext.isDark) 0.40f else 0.90f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.1f, 1.dp.toPx()),
                    end = Offset(size.width * 0.9f, 1.dp.toPx()),
                    strokeWidth = 1.3.dp.toPx()
                )
            }
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.50f else 0.95f),
                            MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.35f else 0.25f),
                            Color.White.copy(alpha = if (ext.isDark) 0.16f else 0.65f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(800f, 200f)
                    )
                ),
                dockShape
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val itemShape = RoundedCornerShape(22.dp)
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.10f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tab_scale"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .testTag(tab.testTag)
                        .clip(itemShape)
                        .background(
                            if (isSelected) {
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.34f else 0.22f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.10f else 0.08f)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (ext.isDark) 0.45f else 0.8f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        )
                                    ),
                                    shape = itemShape
                                )
                            } else Modifier
                        )
                        .clickable { onSelectTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 4.dp)
                                .width(22.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp).scale(iconScale)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

