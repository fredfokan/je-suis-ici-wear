package ch.fokan.jesuisici

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF0A0014)
private val Cyan = Color(0xFF00F0FF)
private val Magenta = Color(0xFFFF2A6D)
private val Yellow = Color(0xFFF9F002)
private val Green = Color(0xFF39FF14)
private val Dim = Color(0xFF8B7BB5)
private val Mono = FontFamily.Monospace

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WatchApp() }
    }
}

private sealed interface Phase {
    data object NeedPermission : Phase
    data object LocationOff : Phase
    data class Busy(val step: String) : Phase
    data class Failed(val reason: String) : Phase
    data class Ready(val spot: Spot, val map: ImageBitmap?) : Phase
}

private sealed interface SendState {
    data object Idle : SendState
    data object Sending : SendState
    data class Done(val result: PhoneLink.Result) : SendState
}

private fun neon(color: Color, size: TextUnit, bold: Boolean = false) = TextStyle(
    color = color, fontFamily = Mono, fontSize = size,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    shadow = Shadow(color = color.copy(alpha = 0.8f), offset = Offset.Zero, blurRadius = 10f),
)

private fun hasPermission(ctx: Context) =
    ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
private fun WatchApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var phase by remember { mutableStateOf<Phase>(Phase.Busy("init")) }
    var send by remember { mutableStateOf<SendState>(SendState.Idle) }
    val listState = rememberScalingLazyListState()

    fun scan() = scope.launch {
        send = SendState.Idle
        if (!hasPermission(ctx)) { phase = Phase.NeedPermission; return@launch }
        if (!Geo.enabled(ctx)) { phase = Phase.LocationOff; return@launch }
        phase = Phase.Busy("satellite lock…")
        val loc = Geo.locate(ctx)
        if (loc == null) { phase = Phase.Failed("aucune position"); return@launch }
        val acc = loc.accuracy.takeIf { loc.hasAccuracy() }
        phase = Phase.Busy("map…")
        phase = withContext(Dispatchers.IO) {
            val addr = Geo.address(ctx, loc.latitude, loc.longitude)
            val spot = Spot(loc.latitude, loc.longitude, acc, System.currentTimeMillis(), addr)
            val map = runCatching {
                WatchMap.render(loc.latitude, loc.longitude, WatchMap.zoomFor(acc)).asImageBitmap()
            }.getOrNull()
            Phase.Ready(spot, map)
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { scan() }
    val askPermission = {
        permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(Unit) { if (hasPermission(ctx)) scan() else { phase = Phase.NeedPermission; askPermission() } }

    val blink by rememberInfiniteTransition(label = "blink").animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse), label = "a"
    )

    Scaffold(
        modifier = Modifier.background(Bg),
        timeText = { TimeText(timeTextStyle = neon(Cyan, 12.sp)) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().background(Bg),
            contentPadding = PaddingValues(top = 26.dp, bottom = 40.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { Text("//JE SUIS ICI", style = neon(Cyan, 14.sp, bold = true)) }
            when (val p = phase) {
                is Phase.Busy -> {
                    item { Text("> ${p.step}", style = neon(Yellow, 12.sp), modifier = Modifier.alpha(blink)) }
                }
                Phase.NeedPermission -> {
                    item { Notice("accès à la position refusé") }
                    item { NeonButton("AUTORISER", Cyan) { askPermission() } }
                }
                Phase.LocationOff -> {
                    item { Notice("localisation désactivée") }
                    item {
                        NeonButton("RÉGLAGES", Cyan) {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                        }
                    }
                    item { NeonButton("⟳ RÉESSAYER", Yellow) { scan() } }
                }
                is Phase.Failed -> {
                    item { Notice("!! ${p.reason}") }
                    item { NeonButton("⟳ RÉESSAYER", Yellow) { scan() } }
                }
                is Phase.Ready -> {
                    item { MapView(p.map) }
                    item {
                        Text("LOCK ${p.spot.accuracyText} · ${p.spot.timeText.takeLast(5)}", style = neon(Magenta, 11.sp))
                    }
                    item {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("LAT ${p.spot.latText}", style = neon(Cyan, 11.sp))
                            Text("LON ${p.spot.lonText}", style = neon(Cyan, 11.sp))
                        }
                    }
                    p.spot.address?.let { a ->
                        item { Text("≈ $a", style = neon(Dim, 10.sp), textAlign = TextAlign.Center, maxLines = 3) }
                    }
                    item {
                        val sending = send == SendState.Sending
                        NeonButton(if (sending) "ENVOI…" else "ENVOYER ➜ TÉL", Green,
                            modifier = if (sending) Modifier.alpha(blink) else Modifier) {
                            if (!sending) scope.launch {
                                send = SendState.Sending
                                val r = PhoneLink.send(ctx, p.spot)
                                send = SendState.Done(r)
                                if (r == PhoneLink.Result.Sent) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                    }
                    (send as? SendState.Done)?.let { d ->
                        item {
                            val (msg, color) = when (d.result) {
                                PhoneLink.Result.Sent -> "✓ reçu — touche la notif sur ton téléphone" to Green
                                PhoneLink.Result.NoNotif -> "reçu, mais notifs bloquées : ouvre Je suis ici sur le tél" to Yellow
                                PhoneLink.Result.NoPhone -> "téléphone non connecté" to Magenta
                                PhoneLink.Result.NoAnswer -> "pas de réponse — appli tél v2.1 installée ?" to Magenta
                                PhoneLink.Result.Error -> "erreur d'envoi" to Magenta
                            }
                            Text(msg, style = neon(color, 10.sp), textAlign = TextAlign.Center)
                        }
                    }
                    item { NeonButton("⟳ RESCAN", Yellow) { scan() } }
                }
            }
        }
    }
}

@Composable
private fun MapView(map: ImageBitmap?) {
    Box(
        Modifier.size(150.dp).clip(CircleShape).border(2.dp, Cyan, CircleShape).background(Color(0xFF12002B)),
        contentAlignment = Alignment.Center,
    ) {
        if (map != null) {
            Image(map, contentDescription = "Carte satellite", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text("carte hors ligne", style = neon(Dim, 10.sp))
        }
        // Réticule néon au centre.
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = 14.dp.toPx()
            val w = 2.dp.toPx()
            drawCircle(Magenta, radius = r, center = c, style = Stroke(w))
            drawCircle(Magenta, radius = 3.dp.toPx(), center = c)
            listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach { d ->
                drawLine(Magenta, c + d * (r + 3.dp.toPx()), c + d * (r + 12.dp.toPx()), strokeWidth = w)
            }
        }
    }
}

@Composable
private fun Notice(text: String) =
    Text("> $text", style = neon(Magenta, 11.sp), textAlign = TextAlign.Center)

@Composable
private fun NeonButton(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .border(1.dp, color, CutCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f), CutCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = neon(color, 12.sp, bold = true))
    }
}
