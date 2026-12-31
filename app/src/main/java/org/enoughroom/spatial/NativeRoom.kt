package org.enoughroom.spatial

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import org.enoughroom.core.Clearance
import org.enoughroom.core.Room
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
internal fun NativeRoom(state: LabState) {
    val context = LocalContext.current
    var scene by remember { mutableStateOf<RoomScene?>(null) }
    val cabinet = scene?.cabinet
    val apply = scene?.applyTarget
    DisposableEffect(Unit) {
        onDispose { scene?.dispose(); scene = null }
    }
    SpatialView(
        modifier = Modifier.pointerInput(apply, state.tabletop) {
            if (apply == null) return@pointerInput
            detectSpatialTapGesture(context, TargetEntity.hit(apply)) {
                if (state.plan?.meetsMargin() == true && !state.playing) state.applyPlan()
            }
        }.pointerInput(cabinet, state.tabletop) {
            if (cabinet == null) return@pointerInput
            var drag = 0.0
            detectSpatialDragGesture(
                targetedToEntity = TargetEntity.hit(cabinet),
                context = context,
                onDragStart = { _, _ -> drag = state.slide / 100.0 },
                onDrag = { event ->
                    val current = scene ?: return@detectSpatialDragGesture
                    val local = current.roomDelta(event.dragAmount.x, event.dragAmount.y, event.dragAmount.z)
                    drag = (drag + local.x * Room.RAIL_X - local.z * Room.RAIL_Y)
                        .coerceIn(0.0, Room.MAX_SLIDE_CM / 100.0)
                    state.move((drag * 100).roundToInt())
                },
            )
        },
        initial = { content, _ ->
            val built = RoomScene(content)
            try {
                built.create()
                built.update(state)
                scene = built
                state.sceneError = false
            } catch (error: Exception) {
                Log.e("EnoughRoom", "Could not construct the room", error)
                built.dispose()
                state.sceneError = true
            }
        },
        update = { _, _ -> scene?.update(state) }
    )
}

private class RoomScene(private val content: SpatialViewContent) {
    private val resources = mutableListOf<AutoCloseable>()
    private var root: Entity? = null
    private var boxMesh: MeshResource? = null
    private var wheelMesh: MeshResource? = null
    private var pin: Entity? = null
    private var closestPin: Entity? = null
    private lateinit var suggestion: Entity
    lateinit var applyTarget: Entity
        private set
    private lateinit var ruler: Entity
    private lateinit var rulerTip: Entity
    private lateinit var beacon: Entity
    private var cabinetTop: Entity? = null
    private val chairs = mutableMapOf<Room.Chair, Entity>()
    private val sweeps = mutableMapOf<Room.Chair, Entity>()
    private var cabinetFront: UnlitMaterial? = null
    private var blocked = false
    private var lastTabletop: Boolean? = null
    private var lastSlide = -1
    private var lastChair: Room.Chair? = null
    lateinit var cabinet: Entity
        private set

    companion object {
        const val MODEL_SCALE = 0.34
        private const val CABINET = 0xC78C58
        private const val HIT = 0xEF754E
    }

    fun create() {
        val room = entity("Room")
        root = room
        content.addEntity(room)
        boxMesh = retain(MeshResource.createBox(v(1.0, 1.0, 1.0)))
        wheelMesh = retain(MeshResource.createCylinder(0.5f, 1f))
        val wood = material(0x9A7354)
        val woodLight = material(0xBE9670)
        val wall = material(0xA5B2A6)
        val wallCap = material(0xDADED0)
        val seat = material(0x305F53)
        val softSeat = material(0x79AC91)
        val black = material(0x172723)
        val hub = material(0xC9D4C8)
        val route = material(0x79B89A, .54f)
        val swept = material(0x87CFAC, .075f)
        val hit = material(HIT)
        val goal = material(0xB5E9C5)
        val floor = material(0x566E61)
        val floorLine = material(0x799082)
        val threshold = material(0xDEE9CD)
        val darkWood = material(0x795639)
        val shade = material(0x132B26, .23f)
        val cabinetMat = material(CABINET)
        cabinetFront = cabinetMat

        box(room, "Floor", Room.WIDTH / 2, -0.045, Room.DEPTH / 2, Room.WIDTH, .09, Room.DEPTH, floor)
        box(room, "Entry floor", Room.TURN_X, -0.04, -.59, 1.06, .08, 1.18, floor)
        for (x in 1..9) box(room, "Floor joint", x * .5, .001, Room.DEPTH / 2, .008, .003, Room.DEPTH, floorLine)
        for (y in 1..7) box(room, "Floor joint", Room.WIDTH / 2, .001, y * .5, Room.WIDTH, .003, .008, floorLine)
        box(room, "Door threshold", Room.TURN_X, .01, 0.0, 1.06, .01, .05, threshold)
        Room.FIXED.filter { it.id() != "table" }.forEach {
            val height = if (it.id().endsWith("jamb")) .49 else .72
            footprint(room, it.label(), it, height / 2, height, wall)
            footprint(room, "${it.label()} top", it, height + .016, .032, wallCap)
        }
        // Full-height door stiles mark the modeled opening without blocking the seated view.
        for (x in listOf(.535, 1.665)) box(room, "Door stile", x, 1.05, -.05, .07, 2.10, .10, wallCap)

        val table = Room.TABLE
        footprint(room, "Table shadow", table.translate(.025, -.04), .005, .002, shade)
        footprint(room, "Dining table", table, .74, .09, woodLight)
        for (y in listOf(1.52, 2.25)) {
            box(room, "Woven mat", 3.765, .79, y, .33, .01, .46, seat)
            cylinder(room, "Stoneware", 3.765, .802, y, .225, .012, .225, wallCap)
            cylinder(room, "Cup", 3.765, .85, y + .17, .08, .1, .08, wood)
        }
        for (x in listOf(table.minX() + .10, table.maxX() - .10)) {
            for (y in listOf(table.minY() + .12, table.maxY() - .12)) {
                box(room, "Table leg", x, .35, y, .085, .70, .085, wood)
            }
        }
        footprint(room, "Place mat", Room.Rect("", "", 3.08, 1.64, 3.38, 2.07), .790, .01, seat)
        cylinder(room, "Plate", 3.24, .801, Room.TURN_Y, .21, .012, .21, wallCap)

        val original = Room.SIDEBOARD
        val cabinetWidth = original.maxX() - original.minX()
        val depth = original.maxY() - original.minY()
        cabinet = entity("Sideboard · drag to move", room)
        // Target the visible body so the input shape and its transform stay aligned.
        val cabinetSize = v(cabinetWidth, .77, depth)
        cabinet.components.set(ModelComponent(retain(MeshResource.createBox(cabinetSize)), cabinetMat))
        val shape = retain(ShapeResource.createBox(cabinetSize))
        val physics = retain(PhysicsMaterialResource())
        cabinet.components.set(InteractableComponent())
        cabinet.components.set(CollisionComponent(collisionShape = listOf(shape), physicsMaterial = physics))
        cabinetTop = entity("Sideboard trim", room)
        val trim = checkNotNull(cabinetTop)
        box(trim, "Sideboard top", 0.0, .795, 0.0, cabinetWidth, .05, depth, woodLight)
        // A target above the cabinet remains reachable when the two footprints overlap.
        suggestion = entity("Smallest verified move", room)
        val edge = material(0xA2F1CB)
        val outline = material(0x98F4CF, .55f)
        for (side in listOf(-1, 1)) {
            box(suggestion, "Ghost edge", .0, .836, side * depth / 2, cabinetWidth, .014, .016, outline)
            box(suggestion, "Ghost edge", side * cabinetWidth / 2, .836, .0, .016, .014, depth, outline)
            box(suggestion, "Ghost post", side * cabinetWidth / 2, .42, depth / 2, .012, .83, .012, outline)
        }
        box(suggestion, "Target stem", .0, .94, .0, .012, .21, .012, edge)
        applyTarget = entity("Tap to move and replay", suggestion)
        val targetSize = v(.32, .26, .075)
        applyTarget.components.set(ModelComponent(retain(MeshResource.createBox(targetSize)), edge))
        applyTarget.components.set(InteractableComponent())
        applyTarget.components.set(CollisionComponent(collisionShape = listOf(retain(ShapeResource.createBox(targetSize))),
            physicsMaterial = physics))
        place(applyTarget, .0, 1.16, .0)
        val short = box(suggestion, "Check", -.054, 1.143, -.041, .09, .026, .012, black)
        val long = box(suggestion, "Check", .029, 1.167, -.041, .158, .026, .012, black)
        transform(short).setEulerAngles(EulerAngles(0f, 0f, -45f))
        transform(long).setEulerAngles(EulerAngles(0f, 0f, 45f))
        suggestion.enabled = false

        // Thin face details are visual accents on the modeled front plane.
        for (side in listOf(-1, 1)) {
            box(trim, "Drawer inset", side * .293, .58, -depth / 2 - .001, .548, .225, .002, wood)
            box(trim, "Drawer pull", side * .293, .59, -depth / 2 - .003, .145, .018, .002, wallCap)
        }
        box(trim, "Cast shadow", -.025, .006, -.04, cabinetWidth, .002, depth, shade)
        box(trim, "Book", .33, .844, .0, .26, .048, .21, seat)
        box(trim, "Book", .315, .883, .0, .24, .03, .19, wallCap)
        cylinder(trim, "Plant pot", -.415, .9, .0, .20, .16, .20, darkWood)
        for (i in -1..1) {
            cylinder(trim, "Leaves", -.415 + i * .052, 1.015, .0, .08, if (i == 0) .23 else .15, .10,
                if (i == 0) softSeat else seat, -i * 25.0)
        }
        val sideboardMidX = (original.minX() + original.maxX()) / 2
        val sideboardMidY = (original.minY() + original.maxY()) / 2
        line(room, "Sideboard slide guide", sideboardMidX, sideboardMidY,
            sideboardMidX + Room.MAX_SLIDE_CM / 100.0 * Room.RAIL_X,
            sideboardMidY + Room.MAX_SLIDE_CM / 100.0 * Room.RAIL_Y,
            .014, .036, route)

        Room.Chair.values().forEach { profile ->
            val chair = entity(profile.label, room)
            chairs[profile] = chair
            val wheels = if (profile == Room.Chair.MANUAL) .56 else .39
            box(chair, "Chair shadow", 0.0, .008, .0, profile.width, .002,
                profile.front - profile.rear, shade)
            box(chair, "Seat", 0.0, .50, .01, profile.width - .16, .10, .49, softSeat)
            box(chair, "Seat back", 0.0, .72, profile.rear + .08, profile.width - .16, .40, .09, seat)
            box(chair, "Base", 0.0, .24, (profile.front + profile.rear) / 2,
                profile.width - .15, .16, profile.front - profile.rear - .10, black)
            for (side in listOf(-1, 1)) {
                val x = side * (profile.width / 2 - .046)
                val axle = profile.rear + wheels / 2
                cylinder(chair, "Rear wheel", x, wheels / 2, axle, wheels, .07, wheels, black, 90.0)
                cylinder(chair, "Rear hub", x + side * .040, wheels / 2, axle, wheels * .73, .012, wheels * .73, hub, 90.0)
                cylinder(chair, "Front caster", side * .21, .075, profile.front - .075, .15, .065, .15, black, 90.0)
                box(chair, "Armrest", side * .20, .69, .02, .065, .048, .32, black)
                box(chair, "Footrest stem", side * .10, .23, profile.front + .025, .05, .21, .05, seat)
            }
            footprint(chair, "Footrest", profile.parts[1], .135, .04, softSeat)
            val footprintGroup = entity("Swept footprint · ${profile.label}", room)
            sweeps[profile] = footprintGroup
            // A series of translucent sections shows the changing occupied area.
            for (i in 0..36) {
                val pose = Room.pose(i / 36.0)
                val section = entity("Swept pose", footprintGroup)
                place(section, pose.x(), .014 + i * .00008, pose.y(), -Math.toDegrees(pose.angle()))
                profile.parts.forEach { footprint(section, it.label(), it, 0.0, .002, swept) }
            }
        }

        line(room, "Approach", Room.TURN_X, Room.START_Y, Room.TURN_X, Room.TURN_Y, .025, .030, route)
        line(room, "Table approach", Room.TURN_X, Room.TURN_Y, Room.END_X, Room.TURN_Y, .025, .030, route)
        cylinder(room, "Turn pivot", Room.TURN_X, .027, Room.TURN_Y, .12, .018, .12, route)
        cylinder(room, "Place at the table", Room.END_X, .028, Room.TURN_Y, .19, .023, .19, goal)
        val markers = entity("First contact marker", room)
        pin = markers
        box(markers, "Contact stem", 0.0, .105, 0.0, .022, .21, .022, hit)
        box(markers, "Cross", 0.0, .23, 0.0, .14, .035, .035, hit, 45.0)
        box(markers, "Cross", 0.0, .23, 0.0, .14, .035, .035, hit, -45.0)
        cylinder(markers, "Contact dot", 0.0, .041, 0.0, .10, .022, .10, hit)
        cylinder(markers, "Footrest-height contact", 0.0, .135, 0.0, .057, .024, .057, hit)
        markers.enabled = false
        beacon = entity("Contact above the cabinet", room)
        box(beacon, "Contact leader", .0, .575, .0, .013, .88, .013, hit)
        cylinder(beacon, "Contact beacon", .0, 1.015, .0, .105, .052, .105, hit)
        beacon.enabled = false
        ruler = box(room, "Closest gap", .0, .14, .0, .01, .01, .01, edge)
        rulerTip = cylinder(room, "Chair endpoint", .0, .16, .0, .035, .025, .035, edge)
        ruler.enabled = false
        rulerTip.enabled = false
        closestPin = cylinder(room, "Narrowest clearance marker", 0.0, .038, 0.0, .08, .018, .08, goal).apply {
            enabled = false
        }
    }

    fun update(s: LabState) {
        val model = checkNotNull(root)
        if (s.tabletop != lastTabletop) {
            lastTabletop = s.tabletop
            if (s.tabletop) {
                place(model, -.78, -.38, 1.52)
                transform(model).setScaleVector(v(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE))
            } else {
                // Nominal seated offset from the stage origin. Runtime alignment needs
                // validation on the headset and is independent of the geometry measurements.
                place(model, -Room.TURN_X - .52, -1.12, .64)
                transform(model).setScaleVector(v(1.0, 1.0, 1.0))
            }
        }
        if (s.slide != lastSlide) {
            lastSlide = s.slide
            val rectangle = Room.sideboard(s.slide)
            val x = (rectangle.minX() + rectangle.maxX()) / 2
            val y = (rectangle.minY() + rectangle.maxY()) / 2
            place(cabinet, x, .385, y)
            cabinetTop?.let { place(it, x, 0.0, y) }
        }
        if (s.chair != lastChair) {
            lastChair = s.chair
            for ((profile, chair) in chairs) chair.enabled = profile == s.chair
            for ((profile, sweep) in sweeps) sweep.enabled = profile == s.chair
        }
        val plan = s.plan
        val showTarget = plan != null && plan.meetsMargin() && plan.slideCm() != s.slide && !s.playing
        suggestion.enabled = showTarget
        if (showTarget) {
            val target = Room.sideboard(plan.slideCm())
            place(suggestion, (target.minX() + target.maxX()) / 2, .0, (target.minY() + target.maxY()) / 2)
        }
        val pose = Room.pose(s.progress)
        place(chairs.getValue(s.chair), pose.x(), 0.0, pose.y(), -Math.toDegrees(pose.angle()))
        val report = s.report
        val contact = report?.firstContact()
        val activeContact = contact?.takeIf { s.progress + 1e-6 >= it.progress() }
        if ((activeContact != null) != blocked) {
            blocked = activeContact != null
            cabinetFront?.setBaseColor(color(if (blocked) HIT else CABINET))
        }
        pin?.let {
            it.enabled = activeContact != null
            activeContact?.point()?.let { p -> place(it, p.x(), 0.0, p.y()) }
        }
        beacon.enabled = activeContact != null
        activeContact?.point()?.let { place(beacon, it.x(), .0, it.y()) }
        closestPin?.let {
            val closest = report?.takeIf { contact == null && kotlin.math.abs(s.progress - it.closestAt()) < 1e-6 }
            it.enabled = closest != null
            ruler.enabled = closest != null
            rulerTip.enabled = closest != null
            if (closest != null) {
                val p = closest.closest().onObstacle()
                val q = Clearance.onChair(s.chair, closest)
                place(it, p.x(), .16, p.y())
                place(rulerTip, q.x(), .16, q.y())
                val dx = p.x() - q.x()
                val dy = p.y() - q.y()
                place(ruler, (p.x() + q.x()) / 2, .16, (p.y() + q.y()) / 2, -Math.toDegrees(atan2(dx, dy)))
                transform(ruler).setScaleVector(v(.018, .015, hypot(dx, dy).coerceAtLeast(.001)))
            }
        }
    }

    fun roomDelta(x: Float, y: Float, z: Float): Vector3 {
        // Convert both points into the room frame to remove the origin and account for scale.
        val room = checkNotNull(root)
        val a = content.convertPosition(Vector3(0f, 0f, 0f), ViewCoordinateSpace.Global, room)
        val b = content.convertPosition(Vector3(x, y, z), ViewCoordinateSpace.Global, room)
        return Vector3(b.x - a.x, b.y - a.y, b.z - a.z)
    }

    fun dispose() {
        root?.takeIf { it.valid }?.let {
            runCatching { content.removeEntity(it) }.onFailure { error -> Log.w("EnoughRoom", "Room detach failed", error) }
            runCatching { if (it.valid) it.destroy() }.onFailure { error -> Log.w("EnoughRoom", "Room cleanup", error) }
        }
        root = null
        resources.asReversed().forEach { resource ->
            runCatching { resource.close() }.onFailure { Log.w("EnoughRoom", "Resource cleanup", it) }
        }
        resources.clear()
    }

    private fun entity(name: String, parent: Entity? = null): Entity = Entity().apply {
        setName(name)
        // A plain Entity has a transform on the current SDK. Also handle an empty component set.
        if (components[TransformComponent::class.java] == null) components.set(TransformComponent())
        parent?.addChild(this)
    }

    private fun transform(entity: Entity): TransformComponent =
        checkNotNull(entity.components[TransformComponent::class.java])

    private fun place(node: Entity, x: Double, height: Double, y: Double, degrees: Double = 0.0) {
        transform(node).apply {
            setPosition(v(x, height, -y))
            setEulerAngles(EulerAngles(0f, degrees.toFloat(), 0f))
        }
    }

    private fun box(parent: Entity, name: String, x: Double, h: Double, y: Double,
                    w: Double, height: Double, d: Double, mat: UnlitMaterial, yaw: Double = 0.0): Entity =
        entity(name, parent).apply {
            components.set(ModelComponent(checkNotNull(boxMesh), mat))
            place(this, x, h, y, yaw)
            transform(this).setScaleVector(v(w, height, d))
        }

    private fun cylinder(parent: Entity, name: String, x: Double, h: Double, y: Double,
                         w: Double, height: Double, d: Double, mat: UnlitMaterial, roll: Double = 0.0): Entity =
        entity(name, parent).apply {
            components.set(ModelComponent(checkNotNull(wheelMesh), mat))
            place(this, x, h, y)
            transform(this).apply {
                setScaleVector(v(w, height, d))
                if (roll != 0.0) setEulerAngles(EulerAngles(0f, 0f, roll.toFloat()))
            }
        }

    private fun line(parent: Entity, name: String, x1: Double, y1: Double, x2: Double, y2: Double,
                     h: Double, width: Double, mat: UnlitMaterial): Entity =
        box(parent, name, (x1 + x2) / 2, h, (y1 + y2) / 2, width, .009,
            hypot(x2 - x1, y2 - y1), mat, -Math.toDegrees(atan2(x2 - x1, y2 - y1)))

    private fun footprint(parent: Entity, name: String, r: Room.Rect, h: Double,
                          height: Double, mat: UnlitMaterial): Entity =
        box(parent, name, (r.minX() + r.maxX()) / 2, h, (r.minY() + r.maxY()) / 2,
            r.maxX() - r.minX(), height, r.maxY() - r.minY(), mat)

    private fun color(hex: Int) = Color4(
        ((hex shr 16) and 255) / 255f, ((hex shr 8) and 255) / 255f, (hex and 255) / 255f, 1f
    )

    private fun material(hex: Int, opacity: Float = 1f): UnlitMaterial =
        retain(UnlitMaterial.create(if (opacity == 1f) BlendingMode.OPAQUE else BlendingMode.TRANSPARENT)).apply {
            setBaseColor(color(hex))
            if (opacity != 1f) {
                setOpacity(opacity)
                setDepthWrite(false)
                setCullingMode(MaterialCullingMode.BACK)
            }
        }

    private fun <T : AutoCloseable> retain(resource: T): T = resource.also { resources.add(it) }
    private fun v(x: Double, y: Double, z: Double) = Vector3(x.toFloat(), y.toFloat(), z.toFloat())
}

