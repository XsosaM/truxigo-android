package com.miempresa.rutatrujillo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miempresa.rutatrujillo.ui.theme.LinePalette

@Composable
fun LineBadge(
    code: String,
    type: String = "MICRO",
    colorHex: String? = null,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val badgeColor = remember(colorHex, code) {
        try {
            if (!colorHex.isNullOrBlank()) {
                Color(android.graphics.Color.parseColor(colorHex))
            } else {
                val index = (code.hashCode() and 0x7FFFFFFF) % LinePalette.size
                LinePalette[index]
            }
        } catch (e: Exception) {
            val index = (code.hashCode() and 0x7FFFFFFF) % LinePalette.size
            LinePalette[index]
        }
    }

    Surface(
        color = badgeColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.size(size)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(2.dp)
        ) {
            Text(
                text = code,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = if (size >= 50.dp) 13.sp else 11.sp,
                maxLines = 1
            )
            Text(
                text = type.uppercase(),
                color = Color.White,
                fontSize = if (size >= 50.dp) 8.sp else 7.sp,
                maxLines = 1
            )
        }
    }
}
