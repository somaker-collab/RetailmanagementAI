package com.example.retailflow.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.retailflow.ui.theme.ErrorRedBg
import com.example.retailflow.ui.theme.ErrorRedText
import com.example.retailflow.ui.theme.FacebookBlue
import com.example.retailflow.ui.theme.InfoBlueBg
import com.example.retailflow.ui.theme.InfoBlueText
import com.example.retailflow.ui.theme.InstagramPink
import com.example.retailflow.ui.theme.LiveGreenBg
import com.example.retailflow.ui.theme.LiveGreenText
import com.example.retailflow.ui.theme.PrimaryBlueSoft
import com.example.retailflow.ui.theme.PurpleBg
import com.example.retailflow.ui.theme.PurpleText
import com.example.retailflow.ui.theme.SlateMuted
import com.example.retailflow.ui.theme.SurfaceMuted
import com.example.retailflow.ui.theme.WarningAmberBg
import com.example.retailflow.ui.theme.WarningAmberText
import com.example.retailflow.ui.theme.WhatsappGreen

@Composable
fun PillBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(30.dp),
        modifier = modifier
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun OrderStatusPill(status: String, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        "Pending confirmation" -> WarningAmberBg to WarningAmberText
        "Accepted" -> InfoBlueBg to InfoBlueText
        "Processing" -> PurpleBg to PurpleText
        "Ready for dispatch" -> PrimaryBlueSoft to InfoBlueText
        "Shipped" -> InfoBlueBg to InfoBlueText
        "Out for delivery" -> WarningAmberBg to WarningAmberText
        "Delivered" -> LiveGreenBg to LiveGreenText
        "Rejected" -> ErrorRedBg to ErrorRedText
        "Cancelled" -> SurfaceMuted to SlateMuted
        else -> InfoBlueBg to InfoBlueText
    }
    PillBadge(text = status, backgroundColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun PlatformPill(platform: String, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (platform.lowercase()) {
        "whatsapp" -> LiveGreenBg to WhatsappGreen to "WhatsApp"
        "instagram" -> ErrorRedBg to InstagramPink to "Instagram"
        "facebook" -> InfoBlueBg to FacebookBlue to "Facebook"
        else -> SurfaceMuted to SlateMuted to platform.replaceFirstChar { it.uppercase() }
    }
    PillBadge(text = label, backgroundColor = bg, contentColor = fg, modifier = modifier)
}

private infix fun <A, B, C> Pair<A, B>.to(third: C): Triple<A, B, C> = Triple(first, second, third)

@Composable
fun AiStatusPill(active: Boolean, pausedLabel: String = "AI Paused", modifier: Modifier = Modifier) {
    PillBadge(
        text = if (active) "AI Active" else pausedLabel,
        backgroundColor = if (active) LiveGreenBg else WarningAmberBg,
        contentColor = if (active) LiveGreenText else WarningAmberText,
        modifier = modifier
    )
}
