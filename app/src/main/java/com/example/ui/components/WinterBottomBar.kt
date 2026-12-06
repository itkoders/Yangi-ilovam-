package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

data class WinterNavItem(
    val label: String,
    @DrawableRes val icon: Int,
    val selected: Boolean,
    val badgeCount: Int = 0,
    val onClick: () -> Unit
)

/**
 * Qishki bayram uslubidagi pastki navigatsiya paneli: tepada chiroqli garland,
 * tanlangan tab oltin plitka ichida ko'rinadi. Yozuvlar va nishonlar ilovaning
 * o'zida chiziladi, shuning uchun til va ma'lumotlar o'zgarganda to'g'ri ko'rinadi.
 */
@Composable
fun WinterBottomBar(
    items: List<WinterNavItem>,
    modifier: Modifier = Modifier
) {
    val barShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = barShape, ambientColor = Color(0x331E5BE0), spotColor = Color(0x331E5BE0))
            .clip(barShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFF4F8FF), Color(0xFFDCE8FA))
                )
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.nav_garland),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { item ->
                WinterNavButton(item = item, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WinterNavButton(
    item: WinterNavItem,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = item.onClick)
            .padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(width = 64.dp, height = 56.dp),
            contentAlignment = Alignment.Center
        ) {
            if (item.selected) {
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 56.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFE9C978), Color(0xFFB98A36))
                            )
                        )
                )
            }
            Box(modifier = Modifier.size(40.dp)) {
                Image(
                    painter = painterResource(id = item.icon),
                    contentDescription = item.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-4).dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE53935)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (item.badgeCount > 9) "9+" else item.badgeCount.toString(),
                            color = Color.White,
                            style = TextStyle(
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )
                    }
                }
            }
        }
        Text(
            text = item.label,
            color = if (item.selected) Color.White else Color(0xFF1E2A44),
            fontSize = 12.sp,
            fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
