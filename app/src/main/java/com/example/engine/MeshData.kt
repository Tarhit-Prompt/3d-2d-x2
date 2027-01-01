package com.example.engine

import android.graphics.Bitmap
import com.example.model.ObjectType
import com.example.model.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class MeshData(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray,
    val minBounds: Vec3,
    val maxBounds: Vec3,
    val textureKey: String? = null,
    val baseColor: FloatArray = floatArrayOf(0.88f, 0.88f, 0.90f, 1f)
) {
    val vertexCount: Int = positions.size / 3
    val indexCount: Int = indices.size

    fun buildInterleavedBuffer(): FloatBuffer {
        val strideFloats = 8 // pos(3) + normal(3) + uv(2)
        val data = FloatArray(vertexCount * strideFloats)
        for (i in 0 until vertexCount) {
            val pIdx = i * 3
            val uIdx = i * 2
            val out = i * strideFloats
            data[out] = positions[pIdx]
            data[out + 1] = positions[pIdx + 1]
            data[out + 2] = positions[pIdx + 2]
            data[out + 3] = normals[pIdx]
            data[out + 4] = normals[pIdx + 1]
            data[out + 5] = normals[pIdx + 2]
            data[out + 6] = if (uIdx + 1 < uvs.size) uvs[uIdx] else 0f
            data[out + 7] = if (uIdx + 1 < uvs.size) uvs[uIdx + 1] else 0f
        }
        return ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    fun buildIndexBuffer(): IntBuffer {
        return ByteBuffer.allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .apply {
                put(indices)
                position(0)
            }
    }
}

data class CameraRigPart(
    val key: String,
    val mesh: MeshData,
    val baseColor: FloatArray
)

object AssetRegistry {
    val meshes = ConcurrentHashMap<String, MeshData>()
    val bitmaps = ConcurrentHashMap<String, Bitmap>()
    val thumbnails = ConcurrentHashMap<String, Bitmap>()
    @Volatile
    var cameraRigParts: List<CameraRigPart> = emptyList()
    @Volatile
    var grassParts: List<List<CameraRigPart>> = emptyList()
    @Volatile
    var version: Long = 1L
        private set

    init {
        registerBuiltInMeshes()
    }

    private fun registerBuiltInMeshes() {
        meshes[keyForPrimitive(ObjectType.CUBE)] = MeshFactory.createCube()
        meshes[keyForPrimitive(ObjectType.SPHERE)] = MeshFactory.createSphere()
        meshes[keyForPrimitive(ObjectType.CYLINDER)] = MeshFactory.createCylinder()
        meshes[keyForPrimitive(ObjectType.CONE)] = MeshFactory.createCone()
        meshes[keyForPrimitive(ObjectType.TORUS)] = MeshFactory.createTorus()
        meshes[keyForPrimitive(ObjectType.PLANE)] = MeshFactory.createPlane()
        meshes[KEY_CAMERA_RIG] = MeshFactory.createCameraRigMesh()
        meshes[KEY_NATURAL_GROUND] = MeshFactory.createNaturalGroundMesh()
        meshes[KEY_SKY_DOME] = MeshFactory.createSkyDomeMesh()
    }

    fun keyForPrimitive(type: ObjectType): String = "builtin_${type.name}"

    const val KEY_CAMERA_RIG = "builtin_camera_rig"
    const val KEY_NATURAL_GROUND = "builtin_natural_ground"
    const val KEY_SKY_DOME = "builtin_sky_dome"
    const val KEY_TEX_COC_GRASS_GRID = "builtin_tex_coc_grass_grid"
    const val KEY_TEX_NATURAL_GRASS = "builtin_tex_natural_grass"
    const val KEY_TEX_SKY_CLOUDS = "builtin_tex_sky_clouds"

    fun putMesh(key: String, mesh: MeshData) {
        meshes[key] = mesh
        version++
    }

    fun putBitmap(key: String, bitmap: Bitmap) {
        bitmaps[key] = bitmap
        thumbnails.remove(key)?.let { old ->
            if (old !== bitmap && !old.isRecycled) runCatching { old.recycle() }
        }
        version++
    }

    /**
     * Returns a compact cached thumbnail Bitmap (max 96px) for ultra-fast, zero-lag
     * rendering inside the Layers side panel without holding full-resolution copies.
     */
    fun getOrCreateThumbnail(key: String, maxSize: Int = 96): Bitmap? {
        val existing = thumbnails[key]
        if (existing != null && !existing.isRecycled) return existing
        val src = bitmaps[key] ?: return null
        if (src.isRecycled || src.width <= 0 || src.height <= 0) return null
        val longest = max(src.width, src.height)
        val thumb = if (longest <= maxSize) {
            src
        } else {
            val scale = maxSize.toFloat() / longest.toFloat()
            val tw = max(1, (src.width * scale).toInt())
            val th = max(1, (src.height * scale).toInt())
            runCatching { Bitmap.createScaledBitmap(src, tw, th, true) }.getOrNull() ?: return src
        }
        thumbnails[key] = thumb
        return thumb
    }

    /**
     * Safely evicts unreferenced imported meshes and bitmaps to prevent RAM/VRAM growth
     * when users import and delete many 2D images or 3D models.
     */
    fun pruneUnusedAssets(referencedMeshKeys: Set<String>, referencedTextureKeys: Set<String>) {
        val protectedRigMeshes = HashSet<String>()
        val protectedRigTex = HashSet<String>()
        for (p in cameraRigParts) {
            protectedRigMeshes.add(p.key)
            p.mesh.textureKey?.let { protectedRigTex.add(it) }
        }
        for (group in grassParts) {
            for (p in group) {
                protectedRigMeshes.add(p.key)
                p.mesh.textureKey?.let { protectedRigTex.add(it) }
            }
        }

        var removedAny = false
        val meshIter = meshes.keys.iterator()
        while (meshIter.hasNext()) {
            val k = meshIter.next()
            if (k.startsWith("builtin_") || k.startsWith("__tz_") || k in protectedRigMeshes || k in referencedMeshKeys) {
                continue
            }
            meshIter.remove()
            removedAny = true
        }

        val texIter = bitmaps.entries.iterator()
        while (texIter.hasNext()) {
            val (k, bmp) = texIter.next()
            if (k.startsWith("builtin_") || k.startsWith("__tz_") || k in protectedRigTex || k in referencedTextureKeys) {
                continue
            }
            texIter.remove()
            val thumb = thumbnails.remove(k)
            if (thumb != null && thumb !== bmp && !thumb.isRecycled) {
                runCatching { thumb.recycle() }
            }
            if (!bmp.isRecycled) {
                runCatching { bmp.recycle() }
            }
            removedAny = true
        }

        if (removedAny) {
            version++
        }
    }

    fun ensureImageQuadMesh(aspectRatio: Float): String {
        val safeAspect = aspectRatio.coerceIn(0.15f, 6f)
        val key = "quad_${"%.4f".format(safeAspect)}"
        if (!meshes.containsKey(key)) {
            meshes[key] = MeshFactory.createImageQuad(safeAspect)
            version++
        }
        return key
    }
}

object MeshFactory {

    /** Unit cube sitting flush on Y=0: x in [-0.5,0.5], y in [0,1], z in [-0.5,0.5] */
    fun createCube(): MeshData {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()

        fun addFace(
            v0: FloatArray, v1: FloatArray, v2: FloatArray, v3: FloatArray,
            nx: Float, ny: Float, nz: Float
        ) {
            val base = p.size / 3
            val verts = arrayOf(v0, v1, v2, v3)
            val tex = arrayOf(
                floatArrayOf(0f, 1f),
                floatArrayOf(1f, 1f),
                floatArrayOf(1f, 0f),
                floatArrayOf(0f, 0f)
            )
            for (i in 0..3) {
                p.add(verts[i][0]); p.add(verts[i][1]); p.add(verts[i][2])
                n.add(nx); n.add(ny); n.add(nz)
                uv.add(tex[i][0]); uv.add(tex[i][1])
            }
            idx.add(base); idx.add(base + 1); idx.add(base + 2)
            idx.add(base); idx.add(base + 2); idx.add(base + 3)
        }

        val h = 0.5f
        // Front (+Z)
        addFace(floatArrayOf(-h, 0f, h), floatArrayOf(h, 0f, h), floatArrayOf(h, 1f, h), floatArrayOf(-h, 1f, h), 0f, 0f, 1f)
        // Back (-Z)
        addFace(floatArrayOf(h, 0f, -h), floatArrayOf(-h, 0f, -h), floatArrayOf(-h, 1f, -h), floatArrayOf(h, 1f, -h), 0f, 0f, -1f)
        // Right (+X)
        addFace(floatArrayOf(h, 0f, h), floatArrayOf(h, 0f, -h), floatArrayOf(h, 1f, -h), floatArrayOf(h, 1f, h), 1f, 0f, 0f)
        // Left (-X)
        addFace(floatArrayOf(-h, 0f, -h), floatArrayOf(-h, 0f, h), floatArrayOf(-h, 1f, h), floatArrayOf(-h, 1f, -h), -1f, 0f, 0f)
        // Top (+Y)
        addFace(floatArrayOf(-h, 1f, h), floatArrayOf(h, 1f, h), floatArrayOf(h, 1f, -h), floatArrayOf(-h, 1f, -h), 0f, 1f, 0f)
        // Bottom (-Y)
        addFace(floatArrayOf(-h, 0f, -h), floatArrayOf(h, 0f, -h), floatArrayOf(h, 0f, h), floatArrayOf(-h, 0f, h), 0f, -1f, 0f)

        return MeshData(
            positions = p.toFloatArray(),
            normals = n.toFloatArray(),
            uvs = uv.toFloatArray(),
            indices = idx.toIntArray(),
            minBounds = Vec3(-h, 0f, -h),
            maxBounds = Vec3(h, 1f, h)
        )
    }

    /** Sphere of radius 0.5 sitting flush on Y=0 (center at Y=0.5) */
    fun createSphere(rings: Int = 28, sectors: Int = 40): MeshData {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()
        val r = 0.5f

        for (i in 0..rings) {
            val v = i.toFloat() / rings
            val phi = v * PI
            val yNorm = cos(phi).toFloat()
            val ringRadius = sin(phi).toFloat()

            for (j in 0..sectors) {
                val u = j.toFloat() / sectors
                val theta = u * 2.0 * PI
                val xNorm = (ringRadius * cos(theta)).toFloat()
                val zNorm = (ringRadius * sin(theta)).toFloat()

                p.add(xNorm * r)
                p.add(0.5f + yNorm * r)
                p.add(zNorm * r)

                n.add(xNorm); n.add(yNorm); n.add(zNorm)
                uv.add(u); uv.add(v)
            }
        }

        val stride = sectors + 1
        for (i in 0 until rings) {
            for (j in 0 until sectors) {
                val a = i * stride + j
                val b = (i + 1) * stride + j
                val c = (i + 1) * stride + (j + 1)
                val d = i * stride + (j + 1)
                idx.add(a); idx.add(b); idx.add(d)
                idx.add(b); idx.add(c); idx.add(d)
            }
        }

        return MeshData(
            positions = p.toFloatArray(),
            normals = n.toFloatArray(),
            uvs = uv.toFloatArray(),
            indices = idx.toIntArray(),
            minBounds = Vec3(-r, 0f, -r),
            maxBounds = Vec3(r, 1f, r)
        )
    }

    /** Cylinder radius 0.5, height 1.0 sitting flush on Y=0 */
    fun createCylinder(segments: Int = 36): MeshData {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()
        val r = 0.5f

        // Side wall
        val sideBase = 0
        for (i in 0..segments) {
            val u = i.toFloat() / segments
            val angle = u * 2.0 * PI
            val cx = cos(angle).toFloat()
            val cz = sin(angle).toFloat()
            // bottom vertex
            p.add(cx * r); p.add(0f); p.add(cz * r)
            n.add(cx); n.add(0f); n.add(cz)
            uv.add(u); uv.add(1f)
            // top vertex
            p.add(cx * r); p.add(1f); p.add(cz * r)
            n.add(cx); n.add(0f); n.add(cz)
            uv.add(u); uv.add(0f)
        }
        for (i in 0 until segments) {
            val b0 = sideBase + i * 2
            val t0 = b0 + 1
            val b1 = b0 + 2
            val t1 = b0 + 3
            idx.add(b0); idx.add(t0); idx.add(b1)
            idx.add(t0); idx.add(t1); idx.add(b1)
        }

        // Top cap
        val topCenter = p.size / 3
        p.add(0f); p.add(1f); p.add(0f); n.add(0f); n.add(1f); n.add(0f); uv.add(0.5f); uv.add(0.5f)
        val topRing = p.size / 3
        for (i in 0..segments) {
            val angle = (i.toFloat() / segments) * 2.0 * PI
            val cx = cos(angle).toFloat()
            val cz = sin(angle).toFloat()
            p.add(cx * r); p.add(1f); p.add(cz * r)
            n.add(0f); n.add(1f); n.add(0f)
            uv.add(0.5f + cx * 0.5f); uv.add(0.5f + cz * 0.5f)
        }
        for (i in 0 until segments) {
            idx.add(topCenter); idx.add(topRing + i + 1); idx.add(topRing + i)
        }

        // Bottom cap
        val botCenter = p.size / 3
        p.add(0f); p.add(0f); p.add(0f); n.add(0f); n.add(-1f); n.add(0f); uv.add(0.5f); uv.add(0.5f)
        val botRing = p.size / 3
        for (i in 0..segments) {
            val angle = (i.toFloat() / segments) * 2.0 * PI
            val cx = cos(angle).toFloat()
            val cz = sin(angle).toFloat()
            p.add(cx * r); p.add(0f); p.add(cz * r)
            n.add(0f); n.add(-1f); n.add(0f)
            uv.add(0.5f + cx * 0.5f); uv.add(0.5f + cz * 0.5f)
        }
        for (i in 0 until segments) {
            idx.add(botCenter); idx.add(botRing + i); idx.add(botRing + i + 1)
        }

        return MeshData(
            positions = p.toFloatArray(),
            normals = n.toFloatArray(),
            uvs = uv.toFloatArray(),
            indices = idx.toIntArray(),
            minBounds = Vec3(-r, 0f, -r),
            maxBounds = Vec3(r, 1f, r)
        )
    }

    /** Cone base radius 0.5, height 1.0 sitting flush on Y=0 */
    fun createCone(segments: Int = 36): MeshData {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()
        val r = 0.5f
        val slopeLen = sqrt(r * r + 1f)
        val nySlope = r / slopeLen
        val nrSlope = 1f / slopeLen

        for (i in 0 until segments) {
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments
            val a0 = u0 * 2.0 * PI
            val a1 = u1 * 2.0 * PI
            val aMid = (a0 + a1) * 0.5

            val base = p.size / 3
            // Apex
            p.add(0f); p.add(1f); p.add(0f)
            n.add((cos(aMid) * nrSlope).toFloat()); n.add(nySlope); n.add((sin(aMid) * nrSlope).toFloat())
            uv.add((u0 + u1) * 0.5f); uv.add(0f)

            // Base 0
            p.add((cos(a0) * r).toFloat()); p.add(0f); p.add((sin(a0) * r).toFloat())
            n.add((cos(a0) * nrSlope).toFloat()); n.add(nySlope); n.add((sin(a0) * nrSlope).toFloat())
            uv.add(u0); uv.add(1f)

            // Base 1
            p.add((cos(a1) * r).toFloat()); p.add(0f); p.add((sin(a1) * r).toFloat())
            n.add((cos(a1) * nrSlope).toFloat()); n.add(nySlope); n.add((sin(a1) * nrSlope).toFloat())
            uv.add(u1); uv.add(1f)

            idx.add(base); idx.add(base + 2); idx.add(base + 1)
        }

        // Bottom cap
        val botCenter = p.size / 3
        p.add(0f); p.add(0f); p.add(0f); n.add(0f); n.add(-1f); n.add(0f); uv.add(0.5f); uv.add(0.5f)
        val botRing = p.size / 3
        for (i in 0..segments) {
            val angle = (i.toFloat() / segments) * 2.0 * PI
            val cx = cos(angle).toFloat()
            val cz = sin(angle).toFloat()
            p.add(cx * r); p.add(0f); p.add(cz * r)
            n.add(0f); n.add(-1f); n.add(0f)
            uv.add(0.5f + cx * 0.5f); uv.add(0.5f + cz * 0.5f)
        }
        for (i in 0 until segments) {
            idx.add(botCenter); idx.add(botRing + i); idx.add(botRing + i + 1)
        }

        return MeshData(
            positions = p.toFloatArray(),
            normals = n.toFloatArray(),
            uvs = uv.toFloatArray(),
            indices = idx.toIntArray(),
            minBounds = Vec3(-r, 0f, -r),
            maxBounds = Vec3(r, 1f, r)
        )
    }

    /** Torus sitting flush on Y=0 */
    fun createTorus(majorSeg: Int = 44, minorSeg: Int = 24, majorR: Float = 0.42f, minorR: Float = 0.16f): MeshData {
        val p = ArrayList<Float>()
        val n = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()

        for (i in 0..majorSeg) {
            val u = i.toFloat() / majorSeg
            val theta = u * 2.0 * PI
            val ct = cos(theta).toFloat()
            val st = sin(theta).toFloat()

            for (j in 0..minorSeg) {
                val v = j.toFloat() / minorSeg
                val phi = v * 2.0 * PI
                val cp = cos(phi).toFloat()
                val sp = sin(phi).toFloat()

                val r = majorR + minorR * cp
                p.add(r * ct)
                p.add(minorR + minorR * sp)
                p.add(r * st)

                n.add(cp * ct); n.add(sp); n.add(cp * st)
                uv.add(u); uv.add(v)
            }
        }

        val stride = minorSeg + 1
        for (i in 0 until majorSeg) {
            for (j in 0 until minorSeg) {
                val a = i * stride + j
                val b = (i + 1) * stride + j
                val c = (i + 1) * stride + (j + 1)
                val d = i * stride + (j + 1)
                idx.add(a); idx.add(b); idx.add(d)
                idx.add(b); idx.add(c); idx.add(d)
            }
        }

        val ext = majorR + minorR
        return MeshData(
            positions = p.toFloatArray(),
            normals = n.toFloatArray(),
            uvs = uv.toFloatArray(),
            indices = idx.toIntArray(),
            minBounds = Vec3(-ext, 0f, -ext),
            maxBounds = Vec3(ext, minorR * 2f, ext)
        )
    }

    /** Ground-level plane */
    fun createPlane(size: Float = 1.6f): MeshData {
        val h = size * 0.5f
        val p = floatArrayOf(
            -h, 0.005f, h,
            h, 0.005f, h,
            h, 0.005f, -h,
            -h, 0.005f, -h
        )
        val n = floatArrayOf(
            0f, 1f, 0f,
            0f, 1f, 0f,
            0f, 1f, 0f,
            0f, 1f, 0f
        )
        val uv = floatArrayOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 0f)
        val idx = intArrayOf(0, 1, 2, 0, 2, 3)
        return MeshData(p, n, uv, idx, Vec3(-h, 0f, -h), Vec3(h, 0.05f, h))
    }

    /** 2D Image quad standing upright with bottom edge strictly flush on Y=0 */
    fun createImageQuad(aspectRatio: Float, height: Float = 1.8f): MeshData {
        val halfW = (height * aspectRatio) * 0.5f
        val p = floatArrayOf(
            -halfW, 0f, 0f,
            halfW, 0f, 0f,
            halfW, height, 0f,
            -halfW, height, 0f
        )
        val n = floatArrayOf(
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f,
            0f, 0f, 1f
        )
        val uv = floatArrayOf(
            0f, 1f,
            1f, 1f,
            1f, 0f,
            0f, 0f
        )
        val idx = intArrayOf(0, 1, 2, 0, 2, 3)
        return MeshData(
            positions = p,
            normals = n,
            uvs = uv,
            indices = idx,
            minBounds = Vec3(-halfW, 0f, -0.05f),
            maxBounds = Vec3(halfW, height, 0.05f)
        )
    }

    /** Natural large organic meadow terrain plane extending to horizon fog */
    fun createNaturalGroundMesh(): MeshData {
        val half = 110f
        val p = floatArrayOf(
            -half, -0.002f, half,
            half, -0.002f, half,
            half, -0.002f, -half,
            -half, -0.002f, -half
        )
        val n = floatArrayOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f)
        val uv = floatArrayOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 0f)
        val idx = intArrayOf(0, 1, 2, 0, 2, 3)
        return MeshData(p, n, uv, idx, Vec3(-half, -0.01f, -half), Vec3(half, 0f, half))
    }

    /** Sky dome sphere for Natural environment */
    fun createSkyDomeMesh(): MeshData {
        return createSphere(rings = 24, sectors = 36)
    }

    /** Visual 3D Cinema Camera mesh facing -Z (body + lens barrel + top handle) */
    fun createCameraRigMesh(): MeshData {
        val parts = mutableListOf<MeshData>()
        // Camera body
        parts += createBoxPart(-0.22f, -0.15f, -0.18f, 0.22f, 0.15f, 0.26f)
        // Lens barrel pointing toward -Z
        parts += createBoxPart(-0.11f, -0.10f, -0.40f, 0.11f, 0.10f, -0.18f)
        // Matte box flare
        parts += createBoxPart(-0.16f, -0.13f, -0.48f, 0.16f, 0.13f, -0.40f)
        // Top handle
        parts += createBoxPart(-0.06f, 0.15f, -0.08f, 0.06f, 0.24f, 0.20f)
        // Viewfinder eyepiece
        parts += createBoxPart(-0.14f, 0.04f, 0.26f, -0.04f, 0.12f, 0.36f)
        return mergeParts(parts)
    }

    /** Multi-blade procedural grass tuft sitting flush on Y=0 (super fast GPU mesh). */
    fun createGrassTuft(blades: Int = 9): MeshData {
        val pos = ArrayList<Float>()
        val norm = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()
        for (i in 0 until blades) {
            val angle = (i.toFloat() / blades) * (2.0 * Math.PI)
            val dist = 0.08f + (i % 3) * 0.14f
            val bx = (kotlin.math.cos(angle) * dist).toFloat()
            val bz = (kotlin.math.sin(angle) * dist).toFloat()
            val h = 0.42f + ((i * 37) % 10) * 0.045f
            val w = 0.055f
            val tx = (-kotlin.math.sin(angle) * w).toFloat()
            val tz = (kotlin.math.cos(angle) * w).toFloat()
            val leanX = (kotlin.math.cos(angle) * 0.16f).toFloat()
            val leanZ = (kotlin.math.sin(angle) * 0.16f).toFloat()
            val base = pos.size / 3
            pos.addAll(listOf(bx - tx, 0f, bz - tz, bx + tx, 0f, bz + tz, bx + leanX, h, bz + leanZ))
            norm.addAll(listOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f))
            uv.addAll(listOf(0f, 0f, 1f, 0f, 0.5f, 1f))
            idx.addAll(listOf(base, base + 1, base + 2))
        }
        return MeshData(pos.toFloatArray(), norm.toFloatArray(), uv.toFloatArray(), idx.toIntArray(), Vec3(-0.55f, 0f, -0.55f), Vec3(0.55f, 0.9f, 0.55f))
    }

    /** Faceted organic stone/boulder sitting flush on Y=0. */
    fun createOrganicStone(): MeshData {
        val base = createSphere(rings = 7, sectors = 10)
        val p = base.positions.clone()
        var i = 0
        while (i < p.size) {
            val x = p[i]
            val y = p[i + 1]
            val z = p[i + 2]
            val ripple = 0.85f + 0.18f * kotlin.math.sin(x * 5.2f + z * 3.8f) + 0.12f * kotlin.math.cos(y * 4.4f)
            p[i] = x * ripple * 1.25f
            p[i + 1] = ((y + 0.5f).coerceAtLeast(0f)) * ripple * 0.72f
            p[i + 2] = z * ripple * 1.05f
            i += 3
        }
        return MeshData(p, base.normals, base.uvs, base.indices, Vec3(-0.75f, 0f, -0.65f), Vec3(0.75f, 0.75f, 0.65f))
    }

    /** Stylized low-poly tree with trunk + two tapered foliage cones sitting flush on Y=0. */
    fun createStylizedTree(): MeshData {
        val pos = ArrayList<Float>()
        val norm = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()
        fun append(m: MeshData, oy: Float, sx: Float, sy: Float, sz: Float) {
            val vOff = pos.size / 3
            var i = 0
            while (i < m.positions.size) {
                pos.add(m.positions[i] * sx)
                pos.add(m.positions[i + 1] * sy + oy)
                pos.add(m.positions[i + 2] * sz)
                norm.add(m.normals[i]); norm.add(m.normals[i + 1]); norm.add(m.normals[i + 2])
                i += 3
            }
            for (u in m.uvs) uv.add(u)
            for (k in m.indices) idx.add(k + vOff)
        }
        append(createCylinder(segments = 10), 0f, 0.28f, 1.15f, 0.28f)
        append(createCone(segments = 12), 0.90f, 1.35f, 1.55f, 1.35f)
        append(createCone(segments = 12), 1.75f, 0.95f, 1.25f, 0.95f)
        return MeshData(pos.toFloatArray(), norm.toFloatArray(), uv.toFloatArray(), idx.toIntArray(), Vec3(-0.9f, 0f, -0.9f), Vec3(0.9f, 3.2f, 0.9f))
    }

    private fun createBoxPart(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float
    ): MeshData {
        val cube = createCube()
        val p = cube.positions.copyOf()
        val sx = maxX - minX
        val sy = maxY - minY
        val sz = maxZ - minZ
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        for (i in p.indices step 3) {
            p[i] = p[i] * sx + cx
            p[i + 1] = p[i + 1] * sy + minY
            p[i + 2] = p[i + 2] * sz + cz
        }
        return cube.copy(positions = p, minBounds = Vec3(minX, minY, minZ), maxBounds = Vec3(maxX, maxY, maxZ))
    }

    fun mergeParts(parts: List<MeshData>): MeshData {
        var totalFloats = 0
        var totalUvs = 0
        var totalIndices = 0
        for (part in parts) {
            totalFloats += part.positions.size
            totalUvs += part.uvs.size
            totalIndices += part.indices.size
        }
        val p = FloatArray(totalFloats)
        val n = FloatArray(totalFloats)
        val uv = FloatArray(totalUvs)
        val idx = IntArray(totalIndices)
        var pOffset = 0
        var uvOffset = 0
        var idxOffset = 0
        var vertexOffset = 0
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (part in parts) {
            System.arraycopy(part.positions, 0, p, pOffset, part.positions.size)
            System.arraycopy(part.normals, 0, n, pOffset, part.normals.size)
            System.arraycopy(part.uvs, 0, uv, uvOffset, part.uvs.size)
            for (i in part.indices.indices) {
                idx[idxOffset + i] = part.indices[i] + vertexOffset
            }
            minX = min(minX, part.minBounds.x)
            minY = min(minY, part.minBounds.y)
            minZ = min(minZ, part.minBounds.z)
            maxX = max(maxX, part.maxBounds.x)
            maxY = max(maxY, part.maxBounds.y)
            maxZ = max(maxZ, part.maxBounds.z)

            vertexOffset += part.vertexCount
            pOffset += part.positions.size
            uvOffset += part.uvs.size
            idxOffset += part.indices.size
        }
        return MeshData(p, n, uv, idx, Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ))
    }
}
