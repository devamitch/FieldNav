// Package declaration: mid-sized composite components ("Molecules") inside `ui.molecules`.
package com.example.fieldnav.ui.molecules

// `animateDpAsState` smoothly slides the active tab pill left/right in 120ms.
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
// `BoxWithConstraints` measures available width so each tab gets an equal fraction (`maxWidth / tabs.size`).
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
// `navigationBarsPadding()` keeps the floating pill safely above Android gesture/home bars.
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fieldnav.core.constants.AppConstants
import com.example.fieldnav.ui.theme.FieldNavColors

/** Definition of one bottom-bar tab (unique id, label under icon, and Material vector icon). */
data class FloatingTabItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Lightweight floating pill tab bar for up to 4 top-level tabs with a fast 120ms sliding indicator.
 */
@Composable
fun FloatingPillTabBar(
    tabs: List<FloatingTabItem>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FieldNavColors.current
    val safeSelected = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(AppConstants.Ui.PillRadius),
            color = colors.tabBarGlass,
            border = BorderStroke(AppConstants.Ui.HairlineWidth, colors.hairline),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(AppConstants.Ui.FloatingTabBarHeight)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val tabWidth = maxWidth / tabs.size.coerceAtLeast(1)
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * safeSelected,
                    animationSpec = AppConstants.Motion.fastTween(),
                    label = "tab_slide"
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(AppConstants.Ui.PillRadius))
                        .background(colors.tabActivePill)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { index, item ->
                        val isSelected = index == safeSelected
                        val itemColor = if (isSelected) colors.primaryAccent else colors.inkMuted

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(AppConstants.Ui.PillRadius))
                                .clickable { onSelectTab(index) }
                                .testTag("nav_tab_${item.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = itemColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = itemColor,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
