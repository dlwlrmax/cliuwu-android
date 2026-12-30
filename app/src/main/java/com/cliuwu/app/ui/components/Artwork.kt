package com.cliuwu.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cliuwu.app.data.ArtStyle
import com.cliuwu.app.ui.theme.Ink

fun artColors(style: ArtStyle): List<Color> = when (style) {
    ArtStyle.AmberNight -> listOf(Color(0xFFE8A84C), Color(0xFF8B3E2F), Color(0xFF141A21))
    ArtStyle.OceanDusk -> listOf(Color(0xFFF3B66B), Color(0xFF3D6B78), Color(0xFF101820))
    ArtStyle.Garden -> listOf(Color(0xFF6FCF97), Color(0xFF1E5B45), Color(0xFF0E1915))
    ArtStyle.NeonCity -> listOf(Color(0xFFC36BFF), Color(0xFF4A2D8F), Color(0xFF12111E))
    ArtStyle.RedSun -> listOf(Color(0xFFF0604D), Color(0xFF5A1E22), Color(0xFF100C10))
    ArtStyle.Moonlit -> listOf(Color(0xFFA8C7E8), Color(0xFF2E4660), Color(0xFF0B1118))
    ArtStyle.MintWave -> listOf(Color(0xFF78D6A6), Color(0xFF1F5B56), Color(0xFF0B1517))
    ArtStyle.VioletRain -> listOf(Color(0xFF9B7EDE), Color(0xFF3B2C63), Color(0xFF100E1A))
}

@Composable
fun ArtBackdrop(
    style: ArtStyle,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
) {
    val colors = artColors(style)
    Box(modifier.background(Brush.linearGradient(colors))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = Color(0x33F1EDE5),
                radius = w * 0.22f,
                center = Offset(w * 0.74f, h * 0.3f),
            )
            drawCircle(
                color = Color(0x22E8A84C),
                radius = w * 0.34f,
                center = Offset(w * 0.74f, h * 0.3f),
            )
            drawLine(
                color = Color(0x55F1EDE5),
                start = Offset(0f, h * 0.66f),
                end = Offset(w, h * 0.64f),
                strokeWidth = 1f,
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xE607090C)),
                    startY = h * 0.46f,
                    endY = h,
                ),
                topLeft = Offset(0f, h * 0.46f),
                size = Size(w, h * 0.54f),
            )
        }
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
fun Artwork(
    style: ArtStyle,
    modifier: Modifier = Modifier,
    title: String? = null,
    imageUrl: String? = null,
) {
    Box(modifier.clip(RoundedCornerShape(12.dp))) {
        ArtBackdrop(style, Modifier.matchParentSize(), imageUrl)
        if (title != null) {
            Text(
                text = title,
                color = Color(0xFFF1EDE5),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            )
        }
    }
}

@Composable
fun PosterArt(style: ArtStyle, modifier: Modifier = Modifier) {
    ArtBackdrop(style, modifier)
}

@Composable
fun Scrim(modifier: Modifier = Modifier, fraction: Float = 0.55f) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                0f to Color(0x00000000),
                fraction to Ink.copy(alpha = 0.78f),
                1f to Ink,
            ),
        ),
    )
}
