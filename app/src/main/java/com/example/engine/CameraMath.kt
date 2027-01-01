package com.example.engine

import android.opengl.Matrix
import com.example.model.CameraAnimationState
import com.example.model.CameraMovementPreset
import com.example.model.CameraRigState
import com.example.model.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

data class ComputedCamera(
    val rig: CameraRigState,
    val eye: Vec3,
    val target: Vec3,
    val up: Vec3,
    val viewMatrix: FloatArray,
    val projMatrix: FloatArray,
    val viewProjMatrix: FloatArray
)

object CameraMath {

    fun easeInOutCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - Math.pow((-2f * x + 2f).toDouble(), 3.0).toFloat() / 2f
    }

    private fun isContinuous360Preset(preset: CameraMovementPreset): Boolean {
        return preset == CameraMovementPreset.ORBIT_360 || preset == CameraMovementPreset.TURNTABLE
    }

    private fun isClosedLoopPreset(preset: CameraMovementPreset): Boolean {
        return preset == CameraMovementPreset.FPV_SWOOP ||
            preset == CameraMovementPreset.FIGURE_EIGHT ||
            preset == CameraMovementPreset.HANDHELD_DRIFT
    }

    fun resolveAnimationAt(anim: CameraAnimationState, nowNs: Long): CameraAnimationState {
        if (!anim.isPlaying || anim.startTimeNs <= 0L || nowNs <= 0L) return anim
        val dur = max(0.5f, anim.durationSec)
        val speed = anim.speedMultiplier.coerceIn(0.25f, 3.0f)
        val elapsedSec = ((nowNs - anim.startTimeNs) / 1_000_000_000.0).toFloat().coerceAtLeast(0f) * speed
        return if (anim.loop) {
            if (isContinuous360Preset(anim.preset) || isClosedLoopPreset(anim.preset)) {
                // Uniform continuous periodic phase (0 -> 1 -> 0...) — zero pause, zero snap, zero slowdown kink
                val phase = (elapsedSec / dur) % 1.0f
                anim.copy(progress = phase.coerceIn(0f, 1f), pauseRemainingSec = 0f)
            } else {
                // C-infinity raised-cosine smooth wave (0 -> 1 -> 0):
                // both velocity AND acceleration are continuous at every turnaround, zero cut or jerk!
                val rad = (elapsedSec / dur) * PI.toFloat()
                val p = (0.5f - 0.5f * cos(rad)).coerceIn(0f, 1f)
                anim.copy(progress = p, pauseRemainingSec = 0f)
            }
        } else {
            val p = (elapsedSec / dur).coerceIn(0f, 1f)
            anim.copy(progress = p, pauseRemainingSec = 0f)
        }
    }

    fun applyAnimation(
        base: CameraRigState,
        anim: CameraAnimationState,
        trackingTarget: Vec3?,
        nowNs: Long = 0L
    ): CameraRigState {
        val resolvedAnim = if (nowNs > 0L) resolveAnimationAt(anim, nowNs) else anim
        val baseWithTrack = if (resolvedAnim.subjectTracking && trackingTarget != null) {
            base.copy(panX = trackingTarget.x, panY = trackingTarget.y, panZ = trackingTarget.z)
        } else {
            base
        }

        if (!resolvedAnim.isPlaying && resolvedAnim.progress <= 0.0001f) {
            return baseWithTrack
        }

        val e = if (resolvedAnim.loop && !isContinuous360Preset(resolvedAnim.preset)) {
            resolvedAnim.progress
        } else {
            easeInOutCubic(resolvedAnim.progress)
        }
        val animated = when (resolvedAnim.preset) {
            CameraMovementPreset.ORBIT_360 ->
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg + 360f * (if (resolvedAnim.loop) resolvedAnim.progress else e))

            CameraMovementPreset.ORBIT_LEFT ->
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg - 90f * e)

            CameraMovementPreset.ORBIT_RIGHT ->
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg + 90f * e)

            CameraMovementPreset.TURNTABLE ->
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg + 360f * resolvedAnim.progress)

            CameraMovementPreset.CINEMATIC_ORBIT ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg + 120f * e,
                    elevationDeg = (baseWithTrack.elevationDeg + sin(e * PI).toFloat() * 14f).coerceIn(-80f, 85f),
                    distance = (baseWithTrack.distance * (1f - 0.18f * sin(e * PI).toFloat())).coerceIn(0.6f, 120f)
                )

            CameraMovementPreset.ARC_SHOT ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg + 150f * e,
                    elevationDeg = (baseWithTrack.elevationDeg + 10f * sin(e * PI).toFloat()).coerceIn(-80f, 85f)
                )

            CameraMovementPreset.DOLLY_IN ->
                baseWithTrack.copy(distance = (baseWithTrack.distance * (1f - 0.52f * e)).coerceIn(0.5f, 120f))

            CameraMovementPreset.DOLLY_OUT ->
                baseWithTrack.copy(distance = (baseWithTrack.distance * (1f + 0.85f * e)).coerceIn(0.5f, 120f))

            CameraMovementPreset.SLOW_PUSH ->
                baseWithTrack.copy(distance = (baseWithTrack.distance * (1f - 0.30f * e)).coerceIn(0.5f, 120f))

            CameraMovementPreset.PULL_BACK ->
                baseWithTrack.copy(
                    distance = (baseWithTrack.distance * (1f + 1.15f * e)).coerceIn(0.5f, 120f),
                    elevationDeg = (baseWithTrack.elevationDeg + 12f * e).coerceIn(-80f, 85f)
                )

            CameraMovementPreset.DOLLY_ZOOM -> {
                val startDist = baseWithTrack.distance.coerceIn(1.8f, 25f)
                val startFovRad = Math.toRadians(baseWithTrack.fovDeg.toDouble())
                val frustumHalfH = tan(startFovRad * 0.5) * startDist
                val newDist = (startDist * (1f + 1.15f * e)).coerceIn(1.2f, 45f)
                val newFov = Math.toDegrees(2.0 * kotlin.math.atan(frustumHalfH / newDist)).toFloat().coerceIn(14f, 100f)
                baseWithTrack.copy(distance = newDist, fovDeg = newFov)
            }

            CameraMovementPreset.CRASH_ZOOM -> {
                val fastEase = if (resolvedAnim.loop) e else easeInOutCubic((resolvedAnim.progress * 1.15f).coerceIn(0f, 1f))
                baseWithTrack.copy(
                    distance = (baseWithTrack.distance * (1f - 0.65f * fastEase)).coerceIn(0.6f, 120f),
                    fovDeg = (baseWithTrack.fovDeg - 18f * fastEase).coerceIn(18f, 95f)
                )
            }

            CameraMovementPreset.PAN_LEFT ->
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg - 45f * e)

            CameraMovementPreset.PAN_RIGHT ->
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg + 45f * e)

            CameraMovementPreset.WHIP_PAN -> {
                val whip = if (resolvedAnim.loop) e else easeInOutCubic((resolvedAnim.progress * 1.6f).coerceIn(0f, 1f))
                baseWithTrack.copy(azimuthDeg = baseWithTrack.azimuthDeg + 110f * whip)
            }

            CameraMovementPreset.TRACK_LEFT -> {
                val rad = Math.toRadians(baseWithTrack.azimuthDeg.toDouble())
                val rightX = cos(rad).toFloat()
                val rightZ = -sin(rad).toFloat()
                val shift = -2.6f * e
                baseWithTrack.copy(
                    panX = baseWithTrack.panX + rightX * shift,
                    panZ = baseWithTrack.panZ + rightZ * shift
                )
            }

            CameraMovementPreset.TRACK_RIGHT -> {
                val rad = Math.toRadians(baseWithTrack.azimuthDeg.toDouble())
                val rightX = cos(rad).toFloat()
                val rightZ = -sin(rad).toFloat()
                val shift = 2.6f * e
                baseWithTrack.copy(
                    panX = baseWithTrack.panX + rightX * shift,
                    panZ = baseWithTrack.panZ + rightZ * shift
                )
            }

            CameraMovementPreset.TILT_UP ->
                baseWithTrack.copy(elevationDeg = (baseWithTrack.elevationDeg + 32f * e).coerceIn(-82f, 86f))

            CameraMovementPreset.TILT_DOWN ->
                baseWithTrack.copy(elevationDeg = (baseWithTrack.elevationDeg - 32f * e).coerceIn(-82f, 86f))

            CameraMovementPreset.PEDESTAL_UP ->
                baseWithTrack.copy(panY = baseWithTrack.panY + 1.8f * e)

            CameraMovementPreset.DRONE_CRANE ->
                baseWithTrack.copy(
                    elevationDeg = (baseWithTrack.elevationDeg + 34f * e).coerceIn(-80f, 85f),
                    distance = (baseWithTrack.distance * (1f + 0.55f * e)).coerceIn(0.6f, 120f),
                    azimuthDeg = baseWithTrack.azimuthDeg + 25f * e
                )

            CameraMovementPreset.DRONE_RISE ->
                baseWithTrack.copy(
                    elevationDeg = (baseWithTrack.elevationDeg + 42f * e).coerceIn(-80f, 86f),
                    distance = (baseWithTrack.distance * (1f + 0.45f * e)).coerceIn(0.6f, 120f)
                )

            CameraMovementPreset.DRONE_DIVE ->
                baseWithTrack.copy(
                    elevationDeg = (baseWithTrack.elevationDeg - 36f * e).coerceIn(-75f, 85f),
                    distance = (baseWithTrack.distance * (1f - 0.50f * e)).coerceIn(0.6f, 120f)
                )

            CameraMovementPreset.SPIRAL_UP ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg + 360f * e,
                    elevationDeg = (baseWithTrack.elevationDeg + 28f * e).coerceIn(-80f, 86f),
                    distance = (baseWithTrack.distance * (1f - 0.20f * e)).coerceIn(0.6f, 120f)
                )

            CameraMovementPreset.SPIRAL_DOWN ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg - 360f * e,
                    elevationDeg = (baseWithTrack.elevationDeg - 26f * e).coerceIn(-75f, 86f),
                    distance = (baseWithTrack.distance * (1f + 0.25f * e)).coerceIn(0.6f, 120f)
                )

            CameraMovementPreset.FPV_SWOOP ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg + 75f * sin(e * PI).toFloat(),
                    elevationDeg = (baseWithTrack.elevationDeg - 18f * sin(e * PI).toFloat()).coerceIn(-75f, 85f),
                    rollDeg = baseWithTrack.rollDeg + 14f * sin(e * 2.0 * PI).toFloat(),
                    distance = (baseWithTrack.distance * (1f - 0.35f * sin(e * PI).toFloat())).coerceIn(0.6f, 120f)
                )

            CameraMovementPreset.FIGURE_EIGHT ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg + 42f * sin(e * 2.0 * PI).toFloat(),
                    elevationDeg = (baseWithTrack.elevationDeg + 12f * sin(e * 4.0 * PI).toFloat()).coerceIn(-80f, 85f)
                )

            CameraMovementPreset.HANDHELD_DRIFT ->
                baseWithTrack.copy(
                    azimuthDeg = baseWithTrack.azimuthDeg + 6f * sin(e * 2.0 * PI).toFloat(),
                    elevationDeg = (baseWithTrack.elevationDeg + 3.5f * sin(e * 3.0 * PI).toFloat()).coerceIn(-80f, 85f),
                    rollDeg = baseWithTrack.rollDeg + 2.2f * sin(e * 2.0 * PI).toFloat()
                )
        }
        return clampAboveGround(animated)
    }

    const val MIN_CAMERA_GROUND_Y = 0.08f

    fun clampAboveGround(rig: CameraRigState): CameraRigState {
        val dist = max(0.25f, rig.distance)
        val safePanY = max(MIN_CAMERA_GROUND_Y, rig.panY)
        val minSin = ((MIN_CAMERA_GROUND_Y - safePanY) / dist).coerceIn(-1f, 1f)
        val minElDeg = Math.toDegrees(kotlin.math.asin(minSin.toDouble())).toFloat()
        val safeEl = rig.elevationDeg.coerceIn(minElDeg, 88f)
        return if (safePanY != rig.panY || safeEl != rig.elevationDeg) {
            rig.copy(panY = safePanY, elevationDeg = safeEl)
        } else {
            rig
        }
    }

    fun computeEye(rig: CameraRigState): Vec3 {
        val clamped = clampAboveGround(rig)
        val az = Math.toRadians(clamped.azimuthDeg.toDouble())
        val el = Math.toRadians(clamped.elevationDeg.coerceIn(-88f, 88f).toDouble())
        val cosEl = cos(el).toFloat()
        val sinEl = sin(el).toFloat()
        val sinAz = sin(az).toFloat()
        val cosAz = cos(az).toFloat()
        val dist = max(0.25f, clamped.distance)
        return Vec3(
            clamped.panX + dist * cosEl * sinAz,
            max(MIN_CAMERA_GROUND_Y, clamped.panY + dist * sinEl),
            clamped.panZ + dist * cosEl * cosAz
        )
    }

    fun rigWithFixedEye(
        eye: Vec3,
        azimuthDeg: Float,
        elevationDeg: Float,
        rollDeg: Float,
        base: CameraRigState
    ): CameraRigState {
        val clampedEl = elevationDeg.coerceIn(-86f, 86f)
        val azRad = Math.toRadians(azimuthDeg.toDouble())
        val elRad = Math.toRadians(clampedEl.toDouble())
        val cosEl = cos(elRad).toFloat()
        val sinEl = sin(elRad).toFloat()
        val sinAz = sin(azRad).toFloat()
        val cosAz = cos(azRad).toFloat()
        val dist = max(0.25f, base.distance)
        return base.copy(
            azimuthDeg = azimuthDeg,
            elevationDeg = clampedEl,
            rollDeg = rollDeg,
            panX = eye.x - dist * cosEl * sinAz,
            panY = eye.y - dist * sinEl,
            panZ = eye.z - dist * cosEl * cosAz
        )
    }

    fun compute(
        rig: CameraRigState,
        aspect: Float,
        near: Float = 0.05f,
        far: Float = 400f
    ): ComputedCamera {
        val safeRig = clampAboveGround(rig)
        val target = Vec3(safeRig.panX, safeRig.panY, safeRig.panZ)
        val eye = computeEye(safeRig)

        // Base world up, rotated by rollDeg (Dutch tilt) around view forward vector
        val fx = target.x - eye.x
        val fy = target.y - eye.y
        val fz = target.z - eye.z
        val fLen = max(1e-5f, kotlin.math.sqrt(fx * fx + fy * fy + fz * fz))
        val fnx = fx / fLen
        val fny = fy / fLen
        val fnz = fz / fLen

        val upWorld = Vec3(0f, 1f, 0f)
        val up = if (kotlin.math.abs(rig.rollDeg) > 0.01f) {
            rotateVectorAroundAxis(upWorld, Vec3(fnx, fny, fnz), Math.toRadians(rig.rollDeg.toDouble()).toFloat())
        } else {
            upWorld
        }

        val view = FloatArray(16)
        Matrix.setLookAtM(view, 0, eye.x, eye.y, eye.z, target.x, target.y, target.z, up.x, up.y, up.z)

        val proj = FloatArray(16)
        val adaptiveNear = (rig.distance * 0.018f).coerceIn(near, 1.5f)
        val adaptiveFar = max(far, rig.distance * 10f)
        Matrix.perspectiveM(proj, 0, rig.fovDeg.coerceIn(12f, 110f), max(0.1f, aspect), adaptiveNear, adaptiveFar)

        val vp = FloatArray(16)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        return ComputedCamera(rig, eye, target, up, view, proj, vp)
    }

    private fun rotateVectorAroundAxis(v: Vec3, axis: Vec3, angleRad: Float): Vec3 {
        val c = cos(angleRad)
        val s = sin(angleRad)
        val dot = v.x * axis.x + v.y * axis.y + v.z * axis.z
        val cx = axis.y * v.z - axis.z * v.y
        val cy = axis.z * v.x - axis.x * v.z
        val cz = axis.x * v.y - axis.y * v.x
        return Vec3(
            v.x * c + cx * s + axis.x * dot * (1f - c),
            v.y * c + cy * s + axis.y * dot * (1f - c),
            v.z * c + cz * s + axis.z * dot * (1f - c)
        )
    }
}

/**
 * Frame-rate-independent exponential damping filter for butter-smooth camera orbit, pan, zoom,
 * and angle-preset transitions across 60Hz–240Hz displays.
 */
class CameraRigSmoother {
    private var current: CameraRigState? = null

    fun snapTo(target: CameraRigState): CameraRigState {
        current = target
        return target
    }

    fun step(
        target: CameraRigState,
        dtSec: Float,
        stiffness: Float = 26f,
        preserveExactContinuousAzimuth: Boolean = false
    ): CameraRigState {
        val cur = current
        if (cur == null || dtSec <= 0f || stiffness <= 0f) {
            current = target
            return target
        }

        val dt = dtSec.coerceIn(0.0005f, 0.05f)
        val alpha = 1f - exp(-stiffness * dt)

        // Always use shortest-angle modular delta so 360° orbit loop wrap (397.6° -> 38.4°)
        // smoothly advances +0.8° instead of violently whipping backwards -359.2°.
        val dAz = ((target.azimuthDeg - cur.azimuthDeg) % 360f + 540f) % 360f - 180f
        val dEl = target.elevationDeg - cur.elevationDeg
        val dDist = target.distance - cur.distance
        val dFov = target.fovDeg - cur.fovDeg
        val dPanX = target.panX - cur.panX
        val dPanY = target.panY - cur.panY
        val dPanZ = target.panZ - cur.panZ
        val dRoll = target.rollDeg - cur.rollDeg
        val dAperture = target.apertureFStop - cur.apertureFStop
        val dFocus = target.focusDistance - cur.focusDistance

        val converged = abs(dAz) < 0.005f &&
            abs(dEl) < 0.005f &&
            abs(dDist) < 0.0005f &&
            abs(dFov) < 0.005f &&
            abs(dPanX) < 0.0005f &&
            abs(dPanY) < 0.0005f &&
            abs(dPanZ) < 0.0005f &&
            abs(dRoll) < 0.005f &&
            abs(dAperture) < 0.002f &&
            abs(dFocus) < 0.002f

        val next = if (converged) {
            target
        } else {
            target.copy(
                azimuthDeg = cur.azimuthDeg + dAz * alpha,
                elevationDeg = cur.elevationDeg + dEl * alpha,
                distance = cur.distance + dDist * alpha,
                fovDeg = cur.fovDeg + dFov * alpha,
                panX = cur.panX + dPanX * alpha,
                panY = cur.panY + dPanY * alpha,
                panZ = cur.panZ + dPanZ * alpha,
                rollDeg = cur.rollDeg + dRoll * alpha,
                apertureFStop = cur.apertureFStop + dAperture * alpha,
                focusDistance = cur.focusDistance + dFocus * alpha
            )
        }
        current = next
        return next
    }
}
