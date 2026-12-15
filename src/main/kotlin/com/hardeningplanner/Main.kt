package com.hardeningplanner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import java.awt.Taskbar
import javax.imageio.ImageIO
import com.hardeningplanner.ui.screens.ComparisonScreen
import com.hardeningplanner.ui.screens.ScenarioScreen
import com.hardeningplanner.ui.screens.StepVisualizerScreen
import com.hardeningplanner.ui.state.NavTab
import com.hardeningplanner.ui.state.PlannerState
import com.hardeningplanner.ui.theme.AppColors
import com.hardeningplanner.ui.theme.HardeningPlannerTheme

fun main() {
    // Configuramos nombre e icono nativo en el Dock / barra de tareas antes de abrir la ventana
    System.setProperty("apple.awt.application.name", "HardeningPlanner")
    val awtIcon = runCatching {
        Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")?.use(ImageIO::read)
    }.getOrNull()

    if (awtIcon != null) {
        runCatching {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
                Taskbar.getTaskbar().iconImage = awtIcon
            }
        }
    }

    val windowIcon = awtIcon?.let { BitmapPainter(it.toComposeImageBitmap()) }

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "HardeningPlanner",
            icon = windowIcon,
            state = WindowState(size = DpSize(1320.dp, 840.dp))
        ) {
            HardeningPlannerApp()
        }
    }
}

@Composable
fun HardeningPlannerApp() {
    val state = remember { PlannerState() }

    HardeningPlannerTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = AppColors.Background
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Sidebar sólida y limpia
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .background(AppColors.Sidebar)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(AppColors.Primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Shield,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text("HardeningPlanner", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("2.º DAM · RA2 y RA3", color = AppColors.TextSecondary, fontSize = 11.sp)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        "NAVEGACIÓN",
                        color = AppColors.TextTertiary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )

                    SidebarNavItem(
                        tab = NavTab.SCENARIO,
                        icon = Icons.Default.AccountTree,
                        selected = state.activeTab == NavTab.SCENARIO,
                        onClick = { state.activeTab = NavTab.SCENARIO }
                    )
                    SidebarNavItem(
                        tab = NavTab.COMPARISON,
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        selected = state.activeTab == NavTab.COMPARISON,
                        onClick = { state.activeTab = NavTab.COMPARISON }
                    )
                    SidebarNavItem(
                        tab = NavTab.VISUALIZER,
                        icon = Icons.Default.PlayCircleOutline,
                        selected = state.activeTab == NavTab.VISUALIZER,
                        onClick = { state.activeTab = NavTab.VISUALIZER }
                    )

                    Spacer(Modifier.weight(1f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppColors.Surface)
                            .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "ESCENARIO ACTIVO",
                            color = AppColors.TextTertiary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            state.scenario.name,
                            color = AppColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        state.statusMessage?.let { msg ->
                            Text(msg, color = AppColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(AppColors.Border)
                )

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.activeTab) {
                        NavTab.SCENARIO -> ScenarioScreen(state)
                        NavTab.COMPARISON -> ComparisonScreen(state)
                        NavTab.VISUALIZER -> StepVisualizerScreen(state)
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    tab: NavTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) AppColors.Primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) AppColors.Primary else AppColors.TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            tab.label,
            color = if (selected) AppColors.TextPrimary else AppColors.TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp
        )
    }
}
