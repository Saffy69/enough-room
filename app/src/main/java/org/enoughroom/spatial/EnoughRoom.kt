package org.enoughroom.spatial

import android.app.Application
import android.util.Log
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.launch
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.enoughroom.core.Clearance
import org.enoughroom.core.Room
import org.enoughroom.core.RailStudy
import kotlin.math.min

class LaunchActivity : SpatialLaunchActivity()
class EnoughRoomApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::enoughRoom)
    }
}

private const val ROOM_STAGE = "dining_room"
private val ink = Color(0xFFF2F5EA)
private val quiet = Color(0xFFB8CBBD)
private val mint = Color(0xFFC7EBC9)
private val clay = Color(0xFFFFB487)
private val panel = Color(0xFF152C27)
private val stroke = Color(0xFF416056)

internal class LabState {
    var chair by mutableStateOf(Room.Chair.MANUAL)
        private set
    var slide by mutableIntStateOf(0)
        private set
    var comfort by mutableIntStateOf(Room.INITIAL_COMFORT_CM)
        private set
    var progress by mutableDoubleStateOf(0.0)
        private set
    var playing by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set
    var sound by mutableStateOf(false)
    var tabletop by mutableStateOf(true)
    var stageVisible by mutableStateOf(false)
    var sceneError by mutableStateOf(false)
    private var studies by mutableStateOf<Map<Room.Chair, RailStudy>>(emptyMap())
    val report get() = studies[chair]?.at(slide)
    val otherChair get() = if (chair == Room.Chair.MANUAL) Room.Chair.POWER else Room.Chair.MANUAL
    val comparison get() = studies[otherChair]?.at(slide)
    val plan get() = studies[chair]?.plan(comfort)

    fun selectChair(value: Room.Chair) {
        if (chair == value) return
        chair = value
        inspect()
    }
    fun move(value: Int) {
        val next = value.coerceIn(0, Room.MAX_SLIDE_CM)
        if (next == slide) return
        slide = next
        inspect()
    }
    fun adjustMargin(change: Int) { comfort = (comfort + change).coerceIn(0, 25) }
    fun pause() {
        if (playing) paused = true
        playing = false
    }
    fun inspect() {
        playing = false
        paused = false
        progress = report?.let { it.firstContact()?.progress() ?: it.closestAt() } ?: 0.0
    }
    fun toggleReplay() {
        if (playing) pause()
        else if (report != null) {
            if (!paused) progress = 0.0
            paused = false
            playing = true
        }
    }
    fun applyPlan() {
        val target = plan ?: return
        if (target.slideCm() < 0) return
        move(target.slideCm())
        inspect()
        if (target.meetsMargin()) toggleReplay()
    }

    @Composable fun Run() {
        val assets = androidx.compose.ui.platform.LocalContext.current.assets
        LaunchedEffect(assets) {
            if (studies.isEmpty()) {
                studies = withContext(Dispatchers.IO) {
                    Room.Chair.values().associateWith { profile ->
                        try {
                            java.io.DataInputStream(assets.open(profile.name + ".bin").buffered()).use { RailStudy.read(it) }
                        } catch (error: java.io.IOException) {
                            Log.w("EnoughRoom", "Rebuilding missing rail study", error)
                            RailStudy.compute(profile)
                        }
                    }
                }
                inspect()
            }
        }
        // Short, optional system feedback uses the media volume and never gates playback.
        val cues = remember(sound) {
            if (sound) runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 35) }
                .onFailure { Log.w("EnoughRoom", "Feedback unavailable", it) }.getOrNull() else null
        }
        DisposableEffect(cues) { onDispose { cues?.release() } }
        val activeCues by androidx.compose.runtime.rememberUpdatedState(cues)
        LaunchedEffect(playing, chair, slide) {
            if (!playing) return@LaunchedEffect
            val stop = report?.firstContact()?.progress() ?: 1.0
            val from = progress
            val start = withFrameNanos { it }
            while (playing) {
                val elapsed = withFrameNanos { it - start }
                if (!playing) break
                progress = min(stop, from + elapsed / 6_200_000_000.0)
                if (progress >= stop) {
                    playing = false
                    val tone = when (report?.atMargin(comfort)) {
                        Clearance.Verdict.BLOCKED -> ToneGenerator.TONE_PROP_NACK
                        Clearance.Verdict.CLEAR -> ToneGenerator.TONE_PROP_ACK
                        else -> ToneGenerator.TONE_PROP_BEEP
                    }
                    runCatching { activeCues?.startTone(tone, 150) }
                }
            }
        }
    }
}

fun enoughRoom(scope: SpatialAppScope) = with(scope) {
    val state = LabState()
    DefaultWindowContainer {
        PicoTheme {
            state.Run()
            val navigation = LocalSpatialNavigator.current
            val coroutine = rememberCoroutineScope()
            var notice by remember { mutableStateOf("") }
            var switching by remember { mutableStateOf(false) }
            ControlPanel(
                state,
                modifier = Modifier.windowConstraints(width = 920.dp, height = 650.dp),
                notice = if (state.sceneError) "The room model could not load. The floor plan is still available." else notice,
                switching = switching,
                onToggleStage = {
                    if (!switching) {
                        switching = true
                        val closing = state.stageVisible
                        coroutine.launch {
                            try {
                                notice = if (closing) {
                                    state.pause()
                                    navigation.closeStage()
                                    ""
                                } else {
                                    when (val result = navigation.openStage(id = ROOM_STAGE, style = StageStyle.Full)) {
                                        OpenStageResult.Allowed -> ""
                                        OpenStageResult.NotAllowed -> "PICO did not allow the stage to open. The floor plan is available."
                                        is OpenStageResult.Error -> {
                                            Log.w("EnoughRoom", "Open stage failed (${result.code}): ${result.reason}")
                                            "The room could not open. Check the PICO runtime."
                                        }
                                    }
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                Log.e("EnoughRoom", if (closing) "Stage close failed" else "Stage open failed", error)
                                notice = if (closing) "The room could not close. Try again."
                                    else "The room could not open. Check the PICO runtime."
                            } finally {
                                switching = false
                            }
                        }
                    }
                }
            )
        }
    }
    Stage(id = ROOM_STAGE, immersion = Immersion(default = 100, min = 0, max = 100)) {
        DisposableEffect(state) {
            state.stageVisible = true
            onDispose {
                state.stageVisible = false
                state.sceneError = false
                state.pause()
            }
        }
        NativeRoom(state)
    }
}

@Composable
private fun ControlPanel(
    s: LabState,
    modifier: Modifier,
    notice: String,
    switching: Boolean,
    onToggleStage: () -> Unit
) {
    Column(modifier.background(panel, RoundedCornerShape(30.dp)).padding(26.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column {
                Text("Enough Room", color = ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("Dining room  /  Can the footrest make the turn?", color = quiet, fontSize = 15.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Action(if (s.sound) "Sound on" else "Sound off", choice = s.sound) { s.sound = !s.sound }
                if (s.stageVisible) {
                    Action(if (s.tabletop) "Full scale" else "Tabletop") { s.tabletop = !s.tabletop }
                }
                Action(if (switching) "Please wait…" else if (s.stageVisible) "Close room" else "Open room",
                    filled = !s.stageVisible, enabled = !switching, action = onToggleStage)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Plan(s)
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Action(when { s.playing -> "Pause"; s.paused -> "Resume"; else -> "Replay turn" },
                        filled = true, enabled = s.report != null, action = s::toggleReplay)
                    Action(if (s.report?.firstContact() != null) "Show contact" else "Closest point",
                        enabled = s.report != null, action = s::inspect)
                }
                Text(when {
                    !s.stageVisible -> "Open the room to drag the sideboard in 3D."
                    s.playing -> "Watch the footrest as the chair turns."
                    s.plan?.let { it.meetsMargin() && it.slideCm() != s.slide } == true ->
                        "Drag the sideboard or tap the mint check to try the move."
                    else -> "Drag the sideboard along its guide to test a new position."
                }, color = quiet, fontSize = 14.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val clear = s.report?.atMargin(s.comfort) == Clearance.Verdict.CLEAR
                Column(Modifier.fillMaxWidth().background(if (clear) Color(0xFF244E3B) else Color(0xFF49362D),
                    RoundedCornerShape(16.dp)).padding(14.dp)) {
                    Text(summary(s.report, s.comfort), color = if (clear) mint else clay,
                        fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Same layout · ${s.otherChair.label.lowercase()} · ${shortResult(s.comparison, s.comfort)}",
                        color = ink, fontSize = 14.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Action("Manual", choice = s.chair == Room.Chair.MANUAL) { s.selectChair(Room.Chair.MANUAL) }
                    Action("Power", choice = s.chair == Room.Chair.POWER) { s.selectChair(Room.Chair.POWER) }
                    Text("${s.chair.widthCm()} × ${s.chair.lengthCm()} cm", color = quiet, fontSize = 14.sp)
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Comfort margin · ${s.comfort} cm", color = ink, fontSize = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Action("−1 cm", enabled = s.comfort > 0) { s.adjustMargin(-1) }
                        Action("+1 cm", enabled = s.comfort < 25) { s.adjustMargin(1) }
                    }
                }
                Text("Sideboard · ${s.slide} cm from original", color = ink, fontSize = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Action("−5", enabled = s.slide > 0) { s.move(s.slide - 5) }
                    Action("−1", enabled = s.slide > 0) { s.move(s.slide - 1) }
                    Action("+1", enabled = s.slide < Room.MAX_SLIDE_CM) { s.move(s.slide + 1) }
                    Action("+5", enabled = s.slide < Room.MAX_SLIDE_CM) { s.move(s.slide + 5) }
                    Action("40 cm") { s.move(Room.DEMO_SLIDE_CM) }
                    Action("Original", enabled = s.slide > 0) { s.move(0) }
                }
                s.plan?.let { plan ->
                    val distance = plan.slideCm()
                    val fits = plan.meetsMargin()
                    Column(Modifier.fillMaxWidth().background(Color(0xFF203E36), RoundedCornerShape(16.dp))
                        .padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (fits) "Smallest move · $distance cm" else "No move meets ${s.comfort} cm",
                            fontSize = 19.sp, color = if (fits) mint else clay, fontWeight = FontWeight.Bold)
                        Text(when {
                            distance < 0 -> "No verified separation on this guide."
                            fits -> "${distance * 6} mm right · ${distance * 8} mm inward from original"
                            else -> "${plan.obstacle()} limits the best verified gap to ${plan.verifiedCm()} cm."
                        }, color = quiet, fontSize = 14.sp)
                        if (distance >= 0) {
                            Action(if (fits) "Replay at $distance cm" else "Inspect best gap",
                                filled = fits, enabled = !s.playing, action = s::applyPlan)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(notice.ifEmpty { "Synthetic room · One modeled route · Check real dimensions and chair handling before moving furniture." },
            color = quiet, fontSize = 13.sp)
    }
}

private fun shortResult(report: Clearance.Report?, margin: Int) = when (report?.atMargin(margin)) {
    Clearance.Verdict.BLOCKED -> "blocked"
    Clearance.Verdict.UNCERTAIN -> "uncertain"
    Clearance.Verdict.CLEAR -> "clears ≥ ${report.guaranteedCm()} cm"
    Clearance.Verdict.TIGHT -> "tight ≥ ${report.guaranteedCm()} cm"
    null -> "checking…"
}

internal fun summary(report: Clearance.Report?, margin: Int): String {
    if (report == null) return "Checking the route…"
    return when (report.atMargin(margin)) {
        Clearance.Verdict.BLOCKED -> report.firstContact().let { "${it.part()} hits the ${it.obstacle().lowercase()}" }
        Clearance.Verdict.UNCERTAIN -> "Too close to confirm"
        Clearance.Verdict.TIGHT -> "Tight · at least ${report.guaranteedCm()} cm"
        else -> "Clears · at least ${report.guaranteedCm()} cm"
    }
}

@Composable
private fun Action(label: String, filled: Boolean = false, enabled: Boolean = true, choice: Boolean? = null, action: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    val emphasized = enabled && (filled || choice == true)
    Box(Modifier.background(if (emphasized) mint else panel, shape)
        .border(1.dp, stroke, shape)
        .then(if (choice == null) Modifier else Modifier.semantics { selected = choice })
        .clickable(enabled = enabled, role = Role.Button, onClick = action)
        .padding(horizontal = 11.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (emphasized) panel else if (enabled) ink else quiet.copy(alpha = 0.6f), fontSize = 15.sp)
    }
}

@Composable
private fun Plan(state: LabState) {
    val pose = Room.pose(state.progress)
    val selected = state.chair
    val contact = state.report?.firstContact()
    val closest = state.report?.takeIf { contact == null && kotlin.math.abs(state.progress - it.closestAt()) < 1e-6 }
    val cabinet = Room.sideboard(state.slide)
    val labelPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF2F5EA.toInt()
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
    }
    Canvas(Modifier.size(420.dp, 360.dp).background(Color(0xFF203E36), RoundedCornerShape(15.dp))
        .semantics { contentDescription = "Floor plan of the doorway, sideboard, and table. ${summary(state.report, state.comfort)}" }) {
        val m = min(size.width / 5.08f, size.height / 5.18f)
        fun point(x: Double, y: Double) = Offset(size.width / 2 + (x.toFloat() - Room.WIDTH.toFloat() / 2) * m, (4.03f - y.toFloat()) * m)
        fun label(text: String, x: Double, y: Double, dark: Boolean = false) {
            val p = point(x, y)
            labelPaint.color = if (dark) 0xFF152C27.toInt() else 0xFFF2F5EA.toInt()
            labelPaint.textSize = 12.dp.toPx()
            drawIntoCanvas { it.nativeCanvas.drawText(text, p.x, p.y, labelPaint) }
        }
        fun rect(r: Room.Rect, color: Color) = drawRect(color, point(r.minX(), r.maxY()),
            Size(((r.maxX() - r.minX()) * m).toFloat(), ((r.maxY() - r.minY()) * m).toFloat()))
        fun polygon(part: Room.Rect, p: Room.Pose): Path {
            val points = Clearance.corners(part, p).map { point(it.x(), it.y()) }
            return Path().apply { moveTo(points[0].x, points[0].y); points.drop(1).forEach { lineTo(it.x, it.y) }; close() }
        }
        rect(Room.Rect("floor", "", 0.0, 0.0, Room.WIDTH, Room.DEPTH), Color(0xFF355247))
        for (i in 1..9) drawLine(stroke, point(i * .5, 0.0), point(i * .5, Room.DEPTH), 1.dp.toPx())
        for (i in 1..7) drawLine(stroke, point(0.0, i * .5), point(Room.WIDTH, i * .5), 1.dp.toPx())
        for (r in Room.FIXED) rect(r, if (r.id() == "table") Color(0xFF8C7762) else Color(0xFFB2BEAE))
        for (i in 0..30) selected.parts.forEach {
            drawPath(polygon(it, Room.pose(i / 30.0)), mint.copy(alpha = 0.055f))
        }
        drawLine(mint.copy(alpha = .65f), point(Room.TURN_X, Room.START_Y), point(Room.TURN_X, Room.TURN_Y), 1.5.dp.toPx())
        drawLine(mint.copy(alpha = .65f), point(Room.TURN_X, Room.TURN_Y), point(Room.END_X, Room.TURN_Y), 1.5.dp.toPx())
        val end = Room.sideboard(Room.MAX_SLIDE_CM)
        drawLine(clay, point(Room.SIDEBOARD.minX() + .595, Room.SIDEBOARD.maxY()),
            point(end.minX() + .595, end.maxY()), 2.dp.toPx())
        rect(cabinet, clay.copy(alpha = .92f))
        state.plan?.takeIf { it.meetsMargin() && state.slide != it.slideCm() }?.let {
            val target = Room.sideboard(it.slideCm())
            drawRect(mint, point(target.minX(), target.maxY()),
                Size((1.19 * m).toFloat(), (.4 * m).toFloat()), style = Stroke(1.5.dp.toPx()))
        }
        label("Sideboard", (cabinet.minX() + cabinet.maxX()) / 2, (cabinet.minY() + cabinet.maxY()) / 2 - .075, dark = true)
        label("Table", (Room.TABLE.minX() + Room.TABLE.maxX()) / 2, 1.87)
        label("106 cm doorway", 2.48, -.46)
        label(when {
            !state.stageVisible -> "50 cm grid"
            state.tabletop -> "Tabletop · 34%"
            else -> "Full scale"
        }, 3.66, -.86)
        selected.parts.forEach {
            val shape = polygon(it, pose)
            drawPath(shape, mint.copy(alpha = .30f)); drawPath(shape, mint, style = Stroke(2.dp.toPx()))
        }
        contact?.takeIf { state.progress >= it.progress() - 1e-6 }?.point()?.let {
            drawCircle(panel, 10.dp.toPx(), point(it.x(), it.y()))
            drawCircle(clay, 8.dp.toPx(), point(it.x(), it.y()), style = Stroke(2.dp.toPx()))
            drawCircle(clay, 2.dp.toPx(), point(it.x(), it.y()))
        }
        closest?.closest()?.onObstacle()?.let {
            val from = Clearance.onChair(selected, closest)
            drawLine(mint, point(from.x(), from.y()), point(it.x(), it.y()), 3.dp.toPx())
            drawCircle(panel, 5.dp.toPx(), point(it.x(), it.y()))
            drawCircle(mint, 5.dp.toPx(), point(it.x(), it.y()), style = Stroke(2.dp.toPx()))
        }
    }
}
