package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ProfDoc
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.parseProfAccent

@Composable
fun PersonaAvatar(
    prof: ProfDoc?,
    size: Dp = 32.dp,
    showRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val id = prof?.id?.lowercase() ?: "dev"
    val accent = parseProfAccent(prof?.accent)
    val resId = when (id) {
        "dev" -> R.drawable.img_avatar_dev
        "phil" -> R.drawable.img_avatar_phil
        "ric" -> R.drawable.img_avatar_ric
        else -> null
    }

    val ringModifier = if (showRing) {
        modifier
            .size(size)
            .clip(CircleShape)
            .border(width = 1.5.dp, color = accent, shape = CircleShape)
    } else {
        modifier
            .size(size)
            .clip(CircleShape)
    }

    if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = "${prof?.name ?: "Prof"} avatar",
            contentScale = ContentScale.Crop,
            modifier = ringModifier
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = ringModifier.background(accent.copy(alpha = 0.22f))
        ) {
            Text(
                text = (prof?.name?.take(1) ?: "P").uppercase(),
                color = accent,
                fontFamily = FrauncesFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.44f).sp
            )
        }
    }
}
