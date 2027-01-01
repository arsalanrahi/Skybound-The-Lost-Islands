package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.model.WorldId
import com.example.rendering.GameRenderer.drawStarShape
import com.example.ui.theme.*

enum class PillButtonStyle(
    val top: Color,
    val bottom: Color,
    val border: Color,
    val textColor: Color,
    val glow: Color
) {
    GOLD(GoldHighlight, GoldDeep, GoldOutline, Color(0xFF3E1E08), Color(0xFFFFD54F)),
    BLUE(ButtonBlueTop, ButtonBlueBottom, ButtonBlueBorder, Color.White, Color(0xFF64B5F6)),
    PURPLE(ButtonPurpleTop, ButtonPurpleBottom, Color(0xFF340C6B), Color.White, Color(0xFFCE93D8)),
    GREEN(ButtonGreenTop, ButtonGreenBottom, Color(0xFF0C541C), Color.White, Color(0xFF81C784)),
    RED(ButtonRedTop, ButtonRedBottom, Color(0xFF66070C), Color.White, Color(0xFFFF8A80))
}

@Composable
fun GlossyPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillButtonStyle = PillButtonStyle.BLUE,
    icon: ImageVector? = null,
    height: Dp = 48.dp,
    fontSize: TextUnit = 15.sp,
    enabled: Boolean = true,
    tag: String = "pill_button"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .testTag(tag)
            .scale(scale)
            .heightIn(min = 48.dp)
            .height(height)
            .shadow(elevation = if (pressed) 2.dp else 6.dp, shape = shape, spotColor = Color.Black)
            .clip(shape)
            .background(
                if (enabled) Brush.verticalGradient(listOf(style.top, style.bottom))
                else Brush.verticalGradient(listOf(Color(0xFF607D8B), Color(0xFF37474F)))
            )
            .border(width = 2.5.dp, color = if (enabled) style.border else Color(0xFF263238), shape = shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Glossy top specular highlight strip
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(0.92f)
                .padding(top = 3.dp)
                .height(height * 0.34f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = if (enabled) 0.48f else 0.15f), Color.Transparent))
                )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) style.textColor else Color(0xFFCFD8DC),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    color = if (enabled) style.textColor else Color(0xFFCFD8DC),
                    shadow = if (style == PillButtonStyle.GOLD) {
                        Shadow(Color(0x55FFFFFF), Offset(0f, 1f), 1f)
                    } else {
                        Shadow(Color(0xAA000000), Offset(0f, 2f), 3f)
                    }
                ),
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WoodRibbonBanner(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(WoodLight, WoodDark)))
            .border(3.dp, WoodBorder, shape)
            .padding(horizontal = 28.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                color = GoldHighlight,
                shadow = Shadow(Color(0xCC2A1102), Offset(0f, 2.5f), 4f)
            ),
            maxLines = 1
        )
    }
}

@Composable
fun CircleNavButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    contentDescription: String = "Back",
    tag: String = "circle_back_button"
) {
    Box(
        modifier = modifier
            .testTag(tag)
            .size(48.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(ButtonBlueTop, ButtonBlueBottom)))
            .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
fun StarIconCanvas(
    filled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.46f
        val fill = if (filled) StarGold else Color(0xFF334A73)
        val stroke = if (filled) Color(0xFF7D4300) else Color(0xFF1A2845)
        drawStarShape(size.width * 0.5f, size.height * 0.5f, r, r * 0.46f, fill, stroke)
        if (filled) {
            drawCircle(Color(0xAAFFFFFF), r * 0.16f, Offset(size.width * 0.42f, size.height * 0.36f))
        }
    }
}

@Composable
fun GemIconCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.88f, h * 0.36f)
            lineTo(w * 0.72f, h * 0.92f)
            lineTo(w * 0.28f, h * 0.92f)
            lineTo(w * 0.12f, h * 0.36f)
            close()
        }
        drawPath(path, Brush.verticalGradient(listOf(GemPink, GemPurple, Color(0xFF7B1FA2))))
        drawPath(path, Color(0xFF3D0066), style = Stroke(2.2f))
        drawCircle(Color(0xDDFFFFFF), w * 0.11f, Offset(w * 0.36f, h * 0.34f))
    }
}

@Composable
fun SkyCrystalLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val crystalW = if (compact) 46.dp else 62.dp
    val crystalH = if (compact) 30.dp else 44.dp
    val titleSize = if (compact) 42.sp else 54.sp
    val subtitleSize = if (compact) 13.sp else 16.sp
    val strokeWidth = if (compact) 9f else 12f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating glowing Sky Crystal gem crowning the title
        Canvas(modifier = Modifier.size(width = crystalW, height = crystalH)) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x9940F2FF), Color(0x0040F2FF)),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = h * 0.9f
                ),
                radius = h * 0.9f,
                center = Offset(w * 0.5f, h * 0.52f)
            )
            val outer = Path().apply {
                moveTo(w * 0.5f, h * 0.04f)
                lineTo(w * 0.74f, h * 0.44f)
                lineTo(w * 0.62f, h * 0.92f)
                lineTo(w * 0.5f, h * 0.98f)
                lineTo(w * 0.38f, h * 0.92f)
                lineTo(w * 0.26f, h * 0.44f)
                close()
            }
            drawPath(outer, Brush.verticalGradient(listOf(Color(0xFFE0FFFF), CrystalCyan, CrystalBlue)))
            val leftFacet = Path().apply {
                moveTo(w * 0.5f, h * 0.04f)
                lineTo(w * 0.5f, h * 0.98f)
                lineTo(w * 0.38f, h * 0.92f)
                lineTo(w * 0.26f, h * 0.44f)
                close()
            }
            drawPath(leftFacet, Color(0x55FFFFFF))
            val rightFacet = Path().apply {
                moveTo(w * 0.5f, h * 0.04f)
                lineTo(w * 0.74f, h * 0.44f)
                lineTo(w * 0.62f, h * 0.92f)
                lineTo(w * 0.5f, h * 0.98f)
                close()
            }
            drawPath(rightFacet, Color(0x44004BA0))
            drawPath(outer, Color(0xFF0B2352), style = Stroke(3.2f))
            drawPath(outer, Color.White.copy(alpha = 0.85f), style = Stroke(1.3f))
            // Tiny glint sparkles
            drawCircle(Color.White, h * 0.07f, Offset(w * 0.22f, h * 0.26f))
            drawCircle(Color(0xFFE0FFFF), h * 0.055f, Offset(w * 0.8f, h * 0.32f))
        }

        // Chunky gold beveled "Skybound" title with dark navy outline (matches screenshot)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.offset(y = if (compact) (-5).dp else (-7).dp)
        ) {
            Text(
                text = "Skybound",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleSize,
                    color = Color(0xFF0A1F4D),
                    drawStyle = Stroke(
                        width = strokeWidth,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    ),
                    shadow = Shadow(color = Color(0xAA061332), offset = Offset(0f, 5f), blurRadius = 4f)
                ),
                maxLines = 1
            )
            Text(
                text = "Skybound",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleSize,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFF89E), Color(0xFFFFD53D), Color(0xFFFF9800))
                    )
                ),
                maxLines = 1
            )
        }

        // Deep navy ribbon banner "The Lost Islands" with gold trim
        Box(
            modifier = Modifier
                .offset(y = if (compact) (-10).dp else (-12).dp)
                .shadow(6.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF1A438F), Color(0xFF091B45))))
                .border(2.dp, Color(0xFFFFCA28), RoundedCornerShape(10.dp))
                .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = 2.dp)
        ) {
            Text(
                text = "The Lost Islands",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = subtitleSize,
                    color = TextWhite,
                    shadow = Shadow(Color(0xDD000000), Offset(0f, 2f), 2f)
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * High-detail painted world artwork for World Select, Level Select, and Story Gallery cards.
 */
@Composable
fun WorldArtworkCanvas(worldId: WorldId, modifier: Modifier = Modifier) {
    val drawableRes = when (worldId) {
        WorldId.GREEN_FOREST -> R.drawable.img_world_forest_1798618135472
        WorldId.FROZEN_KINGDOM -> R.drawable.img_world_frozen_1798618136192
        WorldId.LOST_DESERT -> R.drawable.img_world_desert_1798618136062
        WorldId.CRYSTAL_CAVES -> R.drawable.img_world_crystal_1798618135559
        WorldId.SKY_KINGDOM -> R.drawable.img_world_sky_1798618136620
    }
    val description = when (worldId) {
        WorldId.GREEN_FOREST -> "Green Forest floating island artwork"
        WorldId.FROZEN_KINGDOM -> "Frozen Kingdom snowy castle artwork"
        WorldId.LOST_DESERT -> "Lost Desert golden ruins artwork"
        WorldId.CRYSTAL_CAVES -> "Crystal Caves glowing cavern artwork"
        WorldId.SKY_KINGDOM -> "Sky Kingdom celestial temple artwork"
    }
    if (LocalInspectionMode.current) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        AsyncImage(
            model = drawableRes,
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}
