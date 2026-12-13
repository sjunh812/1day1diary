package org.sjhstudio.diary.core.ui.badge

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 두께가 있는 배지를 Y축으로 돌린 모습
 * 앞면은 두께의 앞쪽, 뒷면은 뒤쪽 평면에 있어 돌리면 뒷면이 두께만큼 뒤에서 나타남
 * 옆면은 앞면 그림의 윤곽을 따라 세운 띠. 각도에 따라 빛을 받음
 * 화면 좌표는 배지 칸 크기([size]) 기준, 가운데가 원점
 */
internal class BadgeSolid(private val size: Float, degrees: Float) {
    private val radians = degrees * PI.toFloat() / HALF_TURN
    private val cos = cos(radians)
    private val sin = sin(radians)
    private val camera = size * CAMERA_RATIO
    private val half = size / 2f

    /** 두께. 앞면은 +half, 뒷면은 -half 깊이. 톱니 장식은 얇은 테라 그림 폭이 아니라 몸체 폭 기준 */
    val thickness = size * BODY_SPAN * THICKNESS_RATIO

    /** 앞면이 보이는지. 원근 때문에 옆으로 거의 선 때는 두 면 모두 안 보이고 옆면만 */
    val frontVisible: Boolean get() = cos * camera > thickness / 2f

    val backVisible: Boolean get() = cos * camera < -thickness / 2f

    /** 회전한 점의 화면 위치. [x], [y]는 가운데 기준 */
    fun project(x: Float, y: Float, z: Float): Offset {
        val rx = x * cos + z * sin
        val rz = -x * sin + z * cos
        val k = camera / (camera - rz)
        return Offset(half + rx * k, half + y * k)
    }

    /** 돌린 깊이. 클수록 눈에 가까움 */
    fun depth(x: Float, z: Float): Float = -x * sin + z * cos

    /**
     * 면 그림(칸 크기 그대로 그린 것)을 화면에 놓는 원근 행렬
     * [mirrored]면 뒷면이라 좌우를 뒤집어 뒤에서 볼 때 바로 읽힘
     */
    fun faceMatrix(z: Float, mirrored: Boolean): Matrix {
        val m = if (mirrored) -1f else 1f
        val w0 = camera - z * cos - sin * m * half
        val values = FloatArray(MATRIX_SIZE)
        values[SCALE_X] = (half * sin + camera * cos) * m
        values[SKEW_Y] = half * sin * m
        values[PERSPECTIVE_0] = sin * m
        values[SCALE_Y] = camera
        values[SCALE_Z] = 1f
        values[TRANSLATE_X] = half * w0 + camera * (z * sin - cos * m * half)
        values[TRANSLATE_Y] = half * w0 - camera * half
        values[PERSPECTIVE_2] = w0
        return Matrix(values)
    }

    /**
     * 보이는 옆면 조각을 먼 것부터
     * 이웃 조각과 0.75px 겹쳐 가장자리 부드럽게 처리할 때 생기는 실금을 덮음
     */
    fun rim(outline: BadgeSilhouette): List<RimPiece> {
        val points = outline.points
        val n = points.size
        if (n < MIN_POINTS) return emptyList()
        val center = Offset(half, half)
        return points.indices
            .mapNotNull { i ->
                piece(points[i] * size - center, points[(i + 1) % n] * size - center, outline.normals[i], outline.colors[i])
            }
            .sortedBy { it.depth }
    }

    /** 윤곽 한 마디 [a]→[b]의 옆면. [normal]은 바깥 법선. 눈에서 등을 돌렸으면 없음 */
    private fun piece(a: Offset, b: Offset, normal: Offset, base: Color): RimPiece? {
        val edge = b - a
        val length = edge.getDistance()
        val mid = (a + b) / 2f
        val nx = normal.x
        val ny = normal.y
        // 돌린 법선과 눈 쪽 방향
        val rnx = nx * cos
        val rnz = -nx * sin
        val toEye = rnx * -(mid.x * cos) + ny * -mid.y + rnz * (camera + mid.x * sin)
        if (length == 0f || toEye <= 0f) return null
        val grow = edge / length * SEAM_PX
        val a2 = a - grow
        val b2 = b + grow
        val front = thickness / 2f
        val quad = listOf(project(a2.x, a2.y, front), project(b2.x, b2.y, front), project(b2.x, b2.y, -front), project(a2.x, a2.y, -front))
        return RimPiece(quad, shade(base, rnx, ny, rnz), depth(mid.x, 0f))
    }

    /** 금속 옆면 빛: 왼쪽 위 앞에서 오는 빛의 확산과 반짝임 */
    private fun shade(base: Color, nx: Float, ny: Float, nz: Float): Color {
        val diffuse = (nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z).coerceAtLeast(0f)
        val hx = LIGHT_X
        val hy = LIGHT_Y
        val hz = LIGHT_Z + 1f
        val hl = sqrt(hx * hx + hy * hy + hz * hz)
        val spec = ((nx * hx + ny * hy + nz * hz) / hl).coerceAtLeast(0f).pow(SHININESS) * SPECULAR
        val k = AMBIENT + DIFFUSE * diffuse
        return Color(
            red = (base.red * k + spec).coerceIn(0f, 1f),
            green = (base.green * k + spec).coerceIn(0f, 1f),
            blue = (base.blue * k + spec).coerceIn(0f, 1f)
        )
    }

    private companion object {
        const val HALF_TURN = 180f

        /** 눈과 배지 사이. 칸 폭의 5.5배(살짝 원근) */
        const val CAMERA_RATIO = 5.5f

        /** 몸체 폭의 6.5%. Blender 모델 몸체(약 6%), 동전(약 7%) 사이 */
        const val THICKNESS_RATIO = 0.065f

        /** 메달 몸체 폭(칸 대비) */
        const val BODY_SPAN = 0.72f
        const val SEAM_PX = 0.75f
        const val MIN_POINTS = 3

        // 빛 방향(정규화): 왼쪽 위 앞
        const val LIGHT_X = -0.36f
        const val LIGHT_Y = -0.55f
        const val LIGHT_Z = 0.75f
        const val AMBIENT = 0.5f
        const val DIFFUSE = 0.62f
        const val SPECULAR = 0.45f
        const val SHININESS = 18f

        // Compose Matrix(4x4, 열 우선) 자리
        const val MATRIX_SIZE = 16
        const val SCALE_X = 0
        const val SKEW_Y = 1
        const val PERSPECTIVE_0 = 3
        const val SCALE_Y = 5
        const val SCALE_Z = 10
        const val TRANSLATE_X = 12
        const val TRANSLATE_Y = 13
        const val PERSPECTIVE_2 = 15
    }
}

/** 옆면 한 조각: 화면의 네 점, 빛 받은 색, 깊이 */
internal class RimPiece(val corners: List<Offset>, val color: Color, val depth: Float)

/**
 * 앞면 그림의 윤곽(칸에 대한 비율 0..1), 마디별 바깥 법선, 윤곽 바로 안쪽 금속 색
 * 가운데에서 바깥으로 뻗은 선마다 불투명한 끝을 찾음. 배지 모양은 모두 가운데에서 보이는 별 모양이라 맞음
 * 점은 고르지 않아 뾰족한 끝까지 앞면과 맞고, 빛에 쓰는 법선만 고름
 */
internal class BadgeSilhouette(val points: List<Offset>, val normals: List<Offset>, val colors: List<Color>) {
    /** 윤곽을 감싼 상자(칸 대비) */
    val bounds: Rect = Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })

    companion object {
        /** [pixels]는 ARGB, 한 변 [side] */
        fun of(pixels: IntArray, side: Int, rays: Int = RAYS): BadgeSilhouette? {
            val center = side / 2f
            val points = ArrayList<Offset>(rays)
            val samples = ArrayList<Color>(rays)
            for (i in 0 until rays) {
                val angle = 2f * PI.toFloat() * i / rays
                val dx = cos(angle)
                val dy = sin(angle)
                var r = center - 1f
                while (r > 0f && alpha(pixels, side, center + dx * r, center + dy * r) < EDGE_ALPHA) r -= 1f
                if (r <= 0f) return null
                r = refine(pixels, side, center, dx, dy, r)
                points += Offset((center + dx * r) / side, (center + dy * r) / side)
                // 테 안쪽 몇 화소의 평균. 한 화소만 쓰면 구운 반짝임이 옆면에 줄무늬로 남음
                samples += mean(SAMPLE_DEPTHS.map { d -> sample(pixels, side, center + dx * (r - d), center + dy * (r - d)) })
            }
            // 화소 계단이 법선을 흔들어 옆면에 줄이 생기지 않게 이웃 법선과 섞음
            val raw = points.indices.map { i -> outward(points[i], points[(i + 1) % rays], center / side) }
            val normals = raw.indices.map { i -> unit(mean2(List(NORMAL_SMOOTH * 2 + 1) { raw[(i + it - NORMAL_SMOOTH + rays) % rays] })) }
            // 이웃 조각끼리 부드럽게 잇고, 구운 빛이 두 번 먹지 않게 고른 금속 색 쪽으로 당김
            val mean = mean(samples)
            val colors = samples.indices.map { i ->
                lerp(mean(List(SMOOTH * 2 + 1) { samples[(i + it - SMOOTH + rays) % rays] }), mean, MEAN_PULL)
            }
            return BadgeSilhouette(points, normals, colors)
        }

        /** 불투명 끝을 화소 사이까지: 이웃 두 화소의 알파로 경계 위치를 보간 */
        private fun refine(pixels: IntArray, side: Int, center: Float, dx: Float, dy: Float, r: Float): Float {
            val inside = bilinearAlpha(pixels, side, center + dx * r, center + dy * r)
            val outside = bilinearAlpha(pixels, side, center + dx * (r + 1f), center + dy * (r + 1f))
            if (inside <= outside) return r
            return r + ((inside - EDGE_ALPHA) / (inside - outside)).coerceIn(0f, 1f)
        }

        private fun bilinearAlpha(pixels: IntArray, side: Int, x: Float, y: Float): Float {
            val x0 = x.toInt().coerceIn(0, side - 2)
            val y0 = y.toInt().coerceIn(0, side - 2)
            val fx = (x - x0).coerceIn(0f, 1f)
            val fy = (y - y0).coerceIn(0f, 1f)
            fun a(xi: Int, yi: Int) = (pixels[yi * side + xi] ushr ALPHA_SHIFT).toFloat()
            val top = a(x0, y0) * (1 - fx) + a(x0 + 1, y0) * fx
            val bottom = a(x0, y0 + 1) * (1 - fx) + a(x0 + 1, y0 + 1) * fx
            return top * (1 - fy) + bottom * fy
        }

        private fun outward(a: Offset, b: Offset, center: Float): Offset {
            val edge = b - a
            val mid = (a + b) / 2f - Offset(center, center)
            val flip = if (edge.y * mid.x - edge.x * mid.y < 0f) -1f else 1f
            return unit(Offset(flip * edge.y, -flip * edge.x))
        }

        private fun unit(v: Offset): Offset {
            val length = v.getDistance()
            return if (length == 0f) v else v / length
        }

        private fun mean2(points: List<Offset>): Offset = Offset(
            points.sumOf { it.x.toDouble() }.toFloat() / points.size,
            points.sumOf { it.y.toDouble() }.toFloat() / points.size
        )

        private fun alpha(pixels: IntArray, side: Int, x: Float, y: Float): Int {
            val xi = x.toInt().coerceIn(0, side - 1)
            val yi = y.toInt().coerceIn(0, side - 1)
            return pixels[yi * side + xi] ushr ALPHA_SHIFT
        }

        private fun sample(pixels: IntArray, side: Int, x: Float, y: Float): Color {
            val xi = x.toInt().coerceIn(0, side - 1)
            val yi = y.toInt().coerceIn(0, side - 1)
            return Color(pixels[yi * side + xi]).copy(alpha = 1f)
        }

        private fun mean(colors: List<Color>): Color = Color(
            red = colors.sumOf { it.red.toDouble() }.toFloat() / colors.size,
            green = colors.sumOf { it.green.toDouble() }.toFloat() / colors.size,
            blue = colors.sumOf { it.blue.toDouble() }.toFloat() / colors.size
        )

        private fun lerp(a: Color, b: Color, t: Float) = Color(
            red = a.red + (b.red - a.red) * t,
            green = a.green + (b.green - a.green) * t,
            blue = a.blue + (b.blue - a.blue) * t
        )

        /** 1도 간격. 마디 사이로 뾰족한 끝이 잘려 나가지 않게 */
        private const val RAYS = 360
        private const val EDGE_ALPHA = 128
        private val SAMPLE_DEPTHS = listOf(3f, 5f, 7f, 9f)

        /** 법선을 양옆 몇 마디까지 섞을지 */
        private const val NORMAL_SMOOTH = 4

        /** 색을 양옆 몇 조각까지 섞을지 */
        private const val SMOOTH = 14
        private const val MEAN_PULL = 0.6f
        private const val ALPHA_SHIFT = 24
    }
}
