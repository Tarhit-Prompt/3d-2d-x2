package com.example.engine

import android.opengl.Matrix
import com.example.model.SceneObject
import com.example.model.TransformTool
import com.example.model.Vec3
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Ray(val origin: Vec3, val dir: Vec3)

enum class GizmoHandle {
    NONE,
    AXIS_X,
    AXIS_Y,
    AXIS_Z,
    CENTER_FREE,
    SCREEN_RING
}

object Raycaster {

    private class RayScratch {
        val invVP = FloatArray(16)
        val inVec = FloatArray(4)
        val nearWorld = FloatArray(4)
        val farWorld = FloatArray(4)
        val clip = FloatArray(4)
    }

    private val scratchTL = object : ThreadLocal<RayScratch>() {
        override fun initialValue(): RayScratch = RayScratch()
    }

    fun screenToRay(
        touchX: Float,
        touchY: Float,
        viewportW: Float,
        viewportH: Float,
        viewProjMatrix: FloatArray
    ): Ray? {
        if (viewportW <= 1f || viewportH <= 1f) return null
        val s = scratchTL.get() ?: RayScratch()
        if (!Matrix.invertM(s.invVP, 0, viewProjMatrix, 0)) return null

        val ndcX = (2f * touchX / viewportW) - 1f
        val ndcY = 1f - (2f * touchY / viewportH)

        s.inVec[0] = ndcX
        s.inVec[1] = ndcY
        s.inVec[2] = -1f
        s.inVec[3] = 1f
        Matrix.multiplyMV(s.nearWorld, 0, s.invVP, 0, s.inVec, 0)

        s.inVec[2] = 1f
        Matrix.multiplyMV(s.farWorld, 0, s.invVP, 0, s.inVec, 0)

        if (abs(s.nearWorld[3]) < 1e-6f || abs(s.farWorld[3]) < 1e-6f) return null

        val ox = s.nearWorld[0] / s.nearWorld[3]
        val oy = s.nearWorld[1] / s.nearWorld[3]
        val oz = s.nearWorld[2] / s.nearWorld[3]

        val fx = s.farWorld[0] / s.farWorld[3]
        val fy = s.farWorld[1] / s.farWorld[3]
        val fz = s.farWorld[2] / s.farWorld[3]

        val dx = fx - ox
        val dy = fy - oy
        val dz = fz - oz
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-6f) return null

        return Ray(Vec3(ox, oy, oz), Vec3(dx / len, dy / len, dz / len))
    }

    fun gizmoScaleForCamera(gizmoPos: Vec3, cameraEye: Vec3): Float {
        val dx = gizmoPos.x - cameraEye.x
        val dy = gizmoPos.y - cameraEye.y
        val dz = gizmoPos.z - cameraEye.z
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        return (dist * 0.18f).coerceIn(0.65f, 3.2f)
    }

    fun hitTestGizmo(
        ray: Ray,
        gizmoCenter: Vec3,
        cameraEye: Vec3,
        tool: TransformTool
    ): GizmoHandle {
        if (tool == TransformTool.NONE) return GizmoHandle.NONE
        val scale = gizmoScaleForCamera(gizmoCenter, cameraEye)
        val hitThreshold = 0.22f * scale

        if (tool == TransformTool.MOVE || tool == TransformTool.SCALE) {
            // Center sphere/cube check
            if (raySphereDist(ray, gizmoCenter) < 0.24f * scale) {
                return GizmoHandle.CENTER_FREE
            }
            val axisLen = 1.2f * scale
            val dX = raySegmentDistance(ray, gizmoCenter, gizmoCenter + Vec3(axisLen, 0f, 0f))
            val dY = raySegmentDistance(ray, gizmoCenter, gizmoCenter + Vec3(0f, axisLen, 0f))
            val dZ = raySegmentDistance(ray, gizmoCenter, gizmoCenter + Vec3(0f, 0f, axisLen))

            val minD = min(dX, min(dY, dZ))
            if (minD < hitThreshold) {
                return when (minD) {
                    dX -> GizmoHandle.AXIS_X
                    dY -> GizmoHandle.AXIS_Y
                    else -> GizmoHandle.AXIS_Z
                }
            }
        } else if (tool == TransformTool.ROTATE) {
            val ringRadius = 1.05f * scale
            val ringThreshold = 0.20f * scale

            val dX = rayCircleDistance(ray, gizmoCenter, Vec3(1f, 0f, 0f), ringRadius)
            val dY = rayCircleDistance(ray, gizmoCenter, Vec3(0f, 1f, 0f), ringRadius)
            val dZ = rayCircleDistance(ray, gizmoCenter, Vec3(0f, 0f, 1f), ringRadius)

            val camDir = normalize(cameraEye - gizmoCenter)
            val dOuter = rayCircleDistance(ray, gizmoCenter, camDir, ringRadius * 1.18f)

            val minD = min(min(dX, dY), min(dZ, dOuter))
            if (minD < ringThreshold) {
                return when (minD) {
                    dX -> GizmoHandle.AXIS_X
                    dY -> GizmoHandle.AXIS_Y
                    dZ -> GizmoHandle.AXIS_Z
                    else -> GizmoHandle.SCREEN_RING
                }
            }
        }
        return GizmoHandle.NONE
    }

    fun hitTestSphere(ray: Ray, center: Vec3, radius: Float): Float? {
        val oc = ray.origin - center
        val b = dot(oc, ray.dir)
        val c = dot(oc, oc) - radius * radius
        val disc = b * b - c
        if (disc < 0f) return null
        val sqrtD = sqrt(disc)
        val t = -b - sqrtD
        val hitT = if (t > 0.05f) t else (-b + sqrtD)
        return if (hitT > 0.05f) hitT else null
    }

    fun hitTestObjects(ray: Ray, objects: List<SceneObject>): SceneObject? {
        var bestObj: SceneObject? = null
        var bestT = Float.POSITIVE_INFINITY

        for (obj in objects) {
            if (!obj.visible) continue
            val hitT = hitTestSphere(ray, obj.worldCenter(), obj.worldRadius() * 1.08f)
            if (hitT != null && hitT < bestT) {
                bestT = hitT
                bestObj = obj
            }
        }
        return bestObj
    }

    fun projectScreenDeltaToAxis(
        gizmoCenter: Vec3,
        axisDir: Vec3,
        deltaX: Float,
        deltaY: Float,
        viewportW: Float,
        viewportH: Float,
        viewProjMatrix: FloatArray,
        worldSensitivity: Float
    ): Float {
        val p0 = projectToScreen(gizmoCenter, viewportW, viewportH, viewProjMatrix) ?: return 0f
        val p1 = projectToScreen(gizmoCenter + axisDir, viewportW, viewportH, viewProjMatrix) ?: return 0f
        val sx = p1.x - p0.x
        val sy = p1.y - p0.y
        val sLen = sqrt(sx * sx + sy * sy)
        if (sLen < 2f) {
            return (deltaX - deltaY) * worldSensitivity
        }
        val dotScreen = (deltaX.coerceIn(-80f, 80f) * sx + deltaY.coerceIn(-80f, 80f) * sy) / sLen
        return (dotScreen / max(24f, sLen)).coerceIn(-2.5f, 2.5f)
    }

    fun projectToScreen(
        world: Vec3,
        viewportW: Float,
        viewportH: Float,
        viewProjMatrix: FloatArray
    ): Vec3? {
        val s = scratchTL.get() ?: RayScratch()
        s.inVec[0] = world.x
        s.inVec[1] = world.y
        s.inVec[2] = world.z
        s.inVec[3] = 1f
        Matrix.multiplyMV(s.clip, 0, viewProjMatrix, 0, s.inVec, 0)
        if (abs(s.clip[3]) < 1e-5f) return null
        val nx = s.clip[0] / s.clip[3]
        val ny = s.clip[1] / s.clip[3]
        val sx = (nx + 1f) * 0.5f * viewportW
        val sy = (1f - ny) * 0.5f * viewportH
        return Vec3(sx, sy, s.clip[2] / s.clip[3])
    }

    private fun raySphereDist(ray: Ray, center: Vec3): Float {
        val oc = center - ray.origin
        val t = max(0f, dot(oc, ray.dir))
        val closest = ray.origin + ray.dir * t
        return length(closest - center)
    }

    private fun raySegmentDistance(ray: Ray, a: Vec3, b: Vec3): Float {
        val u = ray.dir
        val v = b - a
        val w = ray.origin - a
        val aDot = dot(u, u)
        val bDot = dot(u, v)
        val cDot = dot(v, v)
        val dDot = dot(u, w)
        val eDot = dot(v, w)
        val denom = aDot * cDot - bDot * bDot

        var sN: Float
        var sD = denom
        var tN: Float
        var tD = denom

        if (denom < 1e-6f) {
            sN = 0f
            sD = 1f
            tN = eDot
            tD = cDot
        } else {
            sN = (bDot * eDot - cDot * dDot)
            tN = (aDot * eDot - bDot * dDot)
            if (sN < 0f) {
                sN = 0f
                tN = eDot
                tD = cDot
            }
        }

        if (tN < 0f) {
            tN = 0f
            sN = max(0f, -dDot)
            sD = aDot
        } else if (tN > tD) {
            tN = tD
            sN = max(0f, -dDot + bDot)
            sD = aDot
        }

        val sc = if (abs(sN) < 1e-6f) 0f else sN / sD
        val tc = if (abs(tN) < 1e-6f) 0f else tN / tD
        val dP = w + (u * sc) - (v * tc)
        return length(dP)
    }

    private fun rayCircleDistance(ray: Ray, center: Vec3, normal: Vec3, radius: Float): Float {
        val denom = dot(ray.dir, normal)
        if (abs(denom) > 1e-4f) {
            val t = dot(center - ray.origin, normal) / denom
            if (t > 0f) {
                val hit = ray.origin + ray.dir * t
                val distFromCenter = length(hit - center)
                return abs(distFromCenter - radius)
            }
        }
        // Fallback sample points on circle for grazing angles
        val basis1 = normalize(
            if (abs(normal.y) < 0.9f) cross(normal, Vec3(0f, 1f, 0f))
            else cross(normal, Vec3(1f, 0f, 0f))
        )
        val basis2 = cross(normal, basis1)
        var best = Float.POSITIVE_INFINITY
        val steps = 24
        for (i in 0 until steps) {
            val a = (i.toFloat() / steps) * (2f * Math.PI.toFloat())
            val pt = center + (basis1 * (kotlin.math.cos(a) * radius)) + (basis2 * (kotlin.math.sin(a) * radius))
            best = min(best, raySphereDist(ray, pt))
        }
        return best
    }

    fun dot(a: Vec3, b: Vec3): Float = a.x * b.x + a.y * b.y + a.z * b.z
    fun length(v: Vec3): Float = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
    fun normalize(v: Vec3): Vec3 {
        val l = length(v)
        return if (l > 1e-6f) Vec3(v.x / l, v.y / l, v.z / l) else Vec3(0f, 1f, 0f)
    }
    fun cross(a: Vec3, b: Vec3): Vec3 = Vec3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    )
}
