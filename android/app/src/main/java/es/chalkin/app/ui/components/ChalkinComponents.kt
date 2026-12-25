package es.chalkin.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import es.chalkin.app.BuildConfig
import es.chalkin.app.R
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinNavy
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSurface
import kotlin.math.absoluteValue

data class BottomDestination(
    val route: String,
    val icon: ImageVector,
)

private val GymsIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Gyms",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        ) {
            moveTo(12f, 7f)
            verticalLineTo(3f)
            horizontalLineTo(2f)
            verticalLineTo(21f)
            horizontalLineTo(22f)
            verticalLineTo(7f)
            horizontalLineTo(12f)
            close()
            window(6f, 19f)
            window(6f, 15f)
            window(6f, 11f)
            window(6f, 7f)
            window(10f, 19f)
            window(10f, 15f)
            window(10f, 11f)
            window(10f, 7f)
            moveTo(20f, 19f)
            horizontalLineTo(12f)
            verticalLineTo(17f)
            horizontalLineTo(14f)
            verticalLineTo(15f)
            horizontalLineTo(12f)
            verticalLineTo(13f)
            horizontalLineTo(14f)
            verticalLineTo(11f)
            horizontalLineTo(12f)
            verticalLineTo(9f)
            horizontalLineTo(20f)
            verticalLineTo(19f)
            close()
            window(18f, 13f)
            window(18f, 17f)
        }
    }.build()
}

private fun androidx.compose.ui.graphics.vector.PathBuilder.window(x: Float, bottom: Float) {
    moveTo(x, bottom)
    horizontalLineTo(x - 2f)
    verticalLineTo(bottom - 2f)
    horizontalLineTo(x)
    verticalLineTo(bottom)
    close()
}

val bottomDestinations = listOf(
    BottomDestination("home", Icons.Filled.Home),
    BottomDestination("me", Icons.Filled.Person),
    BottomDestination("feed", Icons.Filled.Description),
    BottomDestination("stats", Icons.Filled.BarChart),
    BottomDestination("gyms", GymsIcon),
)

@Composable
fun ChalkinHeader(
    username: String?,
    profilePicture: String? = null,
    onProfile: () -> Unit,
    onLogout: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChalkinNavy)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.chalkin_logo),
                contentDescription = null,
                modifier = Modifier.size(38.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = "Chalkin",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(ChalkinOrange, CircleShape)
                    .clickable(onClick = onProfile),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = (username?.trim()?.firstOrNull() ?: '?').uppercase(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (!profilePicture.isNullOrBlank()) {
                    AsyncImage(
                        model = mediaUrl(profilePicture),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Salir",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .clickable(onClick = onLogout)
                    .padding(vertical = 10.dp, horizontal = 2.dp),
            )
        }
    }
}

@Composable
fun ProfileAvatar(
    username: String,
    profilePicture: String?,
    size: Dp,
) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        GradientAvatar(username, size = size)
        if (!profilePicture.isNullOrBlank()) {
            AsyncImage(
                model = mediaUrl(profilePicture),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

internal fun mediaUrl(path: String): String {
    if (path.startsWith("http")) return path
    return BuildConfig.API_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
}

/**
 * Opens an external web URL safely: enforces https:// (or http:// in debug)
 * and handles devices without a browser activity without crashing.
 */
internal fun openSafeExternalUrl(context: android.content.Context, url: String): Boolean {
    val uri = runCatching { android.net.Uri.parse(url.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase()
    val allowed = scheme == "https" || (BuildConfig.DEBUG && scheme == "http")
    if (!allowed || uri.host.isNullOrBlank()) return false
    return try {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
        true
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(
            context,
            "No hay navegador disponible para abrir el enlace.",
            android.widget.Toast.LENGTH_SHORT,
        ).show()
        false
    }
}

@Composable
fun ChalkinBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChalkinSurface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = ChalkinBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bottomDestinations.forEach { destination ->
                val active = currentRoute == destination.route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigate(destination.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(3.dp)
                            .background(if (active) ChalkinOrange else Color.Transparent),
                    )
                    Spacer(Modifier.height(7.dp))
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = if (active) ChalkinOrange else ChalkinInk,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun SectionKicker(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = ChalkinMuted,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    tint: Color = ChalkinOrange,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ChalkinInk,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = ChalkinBorder)
    }
}

@Composable
fun FlatStat(
    value: String,
    label: String,
    valueColor: Color = ChalkinInk,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionKicker(label)
        Text(
            text = value,
            style = MaterialTheme.typography.displayMedium,
            color = valueColor,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GradientAvatar(
    username: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val palettes = listOf(
        Color(0xFFFF6B9A) to Color(0xFFC44DFF),
        Color(0xFF6B7CFF) to Color(0xFFB04DFF),
        Color(0xFFFF9A62) to Color(0xFFFF4D8D),
        Color(0xFF2EC4B6) to Color(0xFF3B82F6),
    )
    val pair = palettes[username.hashCode().absoluteValue % palettes.size]
    Box(
        modifier = modifier
            .size(size)
            .background(
                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(pair.first, pair.second)
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = (username.trim().firstOrNull() ?: '?').uppercase(),
            color = Color.White,
            style = if (size >= 64.dp) {
                MaterialTheme.typography.displayMedium
            } else {
                MaterialTheme.typography.titleMedium
            },
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun GradeDot(colorHex: String?, size: Dp = 12.dp) {
    val color = runCatching {
        Color(android.graphics.Color.parseColor(colorHex))
    }.getOrDefault(ChalkinMuted)
    Box(
        modifier = Modifier
            .size(size)
            .background(color, CircleShape)
            .border(1.dp, ChalkinBorder, CircleShape)
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    HorizontalDivider(color = ChalkinBorder, modifier = modifier)
}
