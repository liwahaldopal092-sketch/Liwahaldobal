package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.GameId
import com.example.ui.theme.*
import java.io.File

@Composable
fun LocalMediaAssetImage(
    filePath: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    remoteUrl: String? = null
): Boolean {
    val cleanRemote = remoteUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
    val localFileExists = remember(filePath) {
        !filePath.isNullOrBlank() && !filePath.startsWith("http", ignoreCase = true) && File(filePath).exists()
    }
    if (localFileExists) {
        val bitmap = remember(filePath) {
            runCatching { BitmapFactory.decodeFile(File(filePath!!).absolutePath)?.asImageBitmap() }.getOrNull()
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
            return true
        }
    }
    if (!cleanRemote.isNullOrBlank()) {
        val context = LocalContext.current
        var loadFailed by remember(cleanRemote) { mutableStateOf(false) }
        if (!loadFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(cleanRemote)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                onError = { loadFailed = true },
                modifier = modifier
            )
            return true
        }
    }
    return false
}

@Composable
fun ClubAvatarImage(
    photoUrl: String?,
    localFilePath: String?,
    avatarTag: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fallbackTextStyle: TextStyle = MaterialTheme.typography.titleSmall,
    fallbackTextColor: Color = PureWhite
) {
    val cleanRemote = photoUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
    val cleanLocal = localFilePath?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("http", ignoreCase = true) }
    val context = LocalContext.current
    val localFile = remember(cleanLocal) { cleanLocal?.let(::File)?.takeIf { it.exists() } }
    var remoteFailed by remember(cleanRemote) { mutableStateOf(false) }

    when {
        !cleanRemote.isNullOrBlank() && !remoteFailed -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(cleanRemote)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { remoteFailed = true },
                modifier = modifier
            )
        }
        localFile != null -> {
            val bitmap = remember(localFile.absolutePath) {
                runCatching { BitmapFactory.decodeFile(localFile.absolutePath)?.asImageBitmap() }.getOrNull()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            } else {
                Text(avatarTag.ifBlank { "1V1" }, style = fallbackTextStyle, color = fallbackTextColor, fontWeight = FontWeight.Bold)
            }
        }
        else -> {
            Text(avatarTag.ifBlank { "1V1" }, style = fallbackTextStyle, color = fallbackTextColor, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun GameCoverArtwork(
    gameId: GameId,
    modifier: Modifier = Modifier,
    customMediaPath: String? = null,
    remoteMediaUrl: String? = null
) {
    Box(modifier = modifier.background(DeepNavySurface)) {
        val renderedCustom = LocalMediaAssetImage(
            filePath = customMediaPath,
            remoteUrl = remoteMediaUrl,
            contentDescription = "${gameId.code} custom cover",
            modifier = Modifier.fillMaxSize()
        )
        if (!renderedCustom) {
            when (gameId) {
                GameId.BRAIN_DUEL -> Image(
                    painter = painterResource(id = R.drawable.img_brain_duel),
                    contentDescription = "Ultimate Brain Duel artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                GameId.TANK_BATTLE -> Image(
                    painter = painterResource(id = R.drawable.img_tank_battle),
                    contentDescription = "Tank Battle artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                GameId.ARENA_FIGHT, GameId.ROCKET_DUEL -> Image(
                    painter = painterResource(id = R.drawable.img_arena_rocket),
                    contentDescription = "Arena & Rocket artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                GameId.NUMBER_DRAW -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.linearGradient(listOf(Color(0xFF141B33), Color(0xFF1E2D59))))
                        val balls = listOf(ElectricBlue, ElectricPurple, EmeraldWin, AmberGold, ElectricCyan)
                        balls.forEachIndexed { idx, col ->
                            val cx = size.width * (0.18f + idx * 0.16f)
                            val cy = size.height * (if (idx % 2 == 0) 0.42f else 0.58f)
                            drawCircle(col.copy(alpha = 0.28f), radius = 28.dp.toPx(), center = Offset(cx, cy))
                            drawCircle(col, radius = 19.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                        }
                    }
                    Text("1 — 80", style = MaterialTheme.typography.headlineMedium, color = PureWhite, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                }
                GameId.SCRATCHY -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.linearGradient(listOf(Color(0xFF231942), Color(0xFF14243E))))
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(ElectricPurple, ElectricCyan)),
                            topLeft = Offset(size.width * 0.14f, size.height * 0.2f),
                            size = Size(size.width * 0.72f, size.height * 0.6f),
                            cornerRadius = CornerRadius(14.dp.toPx()),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                        for (i in 0..4) {
                            val x = size.width * (0.24f + i * 0.12f)
                            drawLine(AmberGold.copy(alpha = 0.7f), Offset(x, size.height * 0.34f), Offset(x + 18.dp.toPx(), size.height * 0.66f), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                }
                GameId.SPIN_WHEEL -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.radialGradient(listOf(Color(0xFF1F274D), DeepNavySurface)))
                        val r = size.minDimension * 0.36f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val cols = listOf(ElectricPurple, ElectricBlue, AmberGold, EmeraldWin, ElectricCyan, CrimsonAlert)
                        cols.forEachIndexed { idx, col ->
                            drawArc(col.copy(alpha = 0.85f), idx * 60f, 60f, true, Offset(center.x - r, center.y - r), Size(r * 2, r * 2))
                        }
                        drawCircle(ObsidianGraphite, radius = r * 0.28f, center = center)
                        drawCircle(PureWhite, radius = r, center = center, style = Stroke(2.dp.toPx()))
                    }
                }
                GameId.LUCKY_777 -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.linearGradient(listOf(Color(0xFF1C132E), Color(0xFF0E1B33))))
                        val w = size.width * 0.22f
                        val h = size.height * 0.56f
                        val y = size.height * 0.22f
                        listOf(0.14f, 0.39f, 0.64f).forEach { rx ->
                            drawRoundRect(ElevatedNavyCard, Offset(size.width * rx, y), Size(w, h), CornerRadius(10.dp.toPx()))
                            drawRoundRect(AmberGold.copy(alpha = 0.75f), Offset(size.width * rx, y), Size(w, h), CornerRadius(10.dp.toPx()), style = Stroke(2.dp.toPx()))
                        }
                    }
                    Text("7  7  7", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = AmberGold, modifier = Modifier.align(Alignment.Center))
                }
                GameId.BILLIARDS -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.linearGradient(listOf(Color(0xFF0B3B2B), Color(0xFF07231A))))
                        drawRoundRect(
                            color = Color(0xFF4E342E),
                            topLeft = Offset(size.width * 0.08f, size.height * 0.14f),
                            size = Size(size.width * 0.84f, size.height * 0.72f),
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            style = Stroke(width = 5.dp.toPx())
                        )
                        val cx = size.width * 0.52f
                        val cy = size.height * 0.5f
                        drawCircle(Color(0xFF111111), radius = 18.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(PureWhite, radius = 8.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(PureWhite, radius = 11.dp.toPx(), center = Offset(size.width * 0.27f, cy))
                        drawCircle(AmberGold, radius = 10.dp.toPx(), center = Offset(size.width * 0.70f, size.height * 0.38f))
                        drawCircle(ElectricBlue, radius = 10.dp.toPx(), center = Offset(size.width * 0.72f, size.height * 0.62f))
                        drawLine(Color(0xFFD7CCC8), Offset(size.width * 0.04f, size.height * 0.72f), Offset(size.width * 0.22f, cy + 4.dp.toPx()), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                    }
                    Text("8", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ObsidianGraphite, modifier = Modifier.align(Alignment.Center))
                }
                GameId.COLOR_CLASH -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Brush.horizontalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF311B4D), Color(0xFF991B1B))))
                        drawLine(ElectricCyan, Offset(size.width * 0.5f, 0f), Offset(size.width * 0.5f, size.height), strokeWidth = 3.dp.toPx())
                        drawCircle(ElectricBlue, radius = 17.dp.toPx(), center = Offset(size.width * 0.24f, size.height * 0.5f))
                        drawCircle(CrimsonAlert, radius = 17.dp.toPx(), center = Offset(size.width * 0.76f, size.height * 0.5f))
                        drawCircle(AmberGold, radius = 6.dp.toPx(), center = Offset(size.width * 0.5f, size.height * 0.35f))
                        drawCircle(PureWhite, radius = 5.dp.toPx(), center = Offset(size.width * 0.5f, size.height * 0.65f))
                    }
                    Text("RED VS BLUE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PureWhite, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, ObsidianGraphite.copy(alpha = 0.72f))))
        )
    }
}
