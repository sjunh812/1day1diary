package org.sjhstudio.diary.core.ui.badge

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BadgeSolidTest {
    private val size = 480f

    @Test
    fun faceMatrixPutsCornersWhereThePlaneProjects() {
        listOf(0f, 25f, 60f, 89f, 135f, 180f, 230f).forEach { degrees ->
            val solid = BadgeSolid(size, degrees)
            val z = solid.thickness / 2f
            listOf(false, true).forEach { mirrored ->
                val face = solid.faceMatrix(if (mirrored) -z else z, mirrored)
                listOf(Offset(0f, 0f), Offset(size, 0f), Offset(size, size), Offset(0f, size), Offset(120f, 300f)).forEach { uv ->
                    val x = (if (mirrored) -1f else 1f) * (uv.x - size / 2f)
                    val expected = solid.project(x, uv.y - size / 2f, if (mirrored) -z else z)
                    val actual = face.map(uv)
                    assertClose(expected, actual, "$degrees° mirrored=$mirrored $uv")
                }
            }
        }
    }

    @Test
    fun frontAtRestFillsTheCellAndBackShowsOnlyAfterTheEdge() {
        val rest = BadgeSolid(size, 0f)
        assertTrue(rest.frontVisible)
        assertFalse(rest.backVisible)
        // 앞면은 두께 앞쪽이라 칸보다 아주 조금 크게 보임
        val corner = rest.faceMatrix(rest.thickness / 2f, mirrored = false).map(Offset(size, size))
        assertTrue(corner.x > size && corner.x < size * 1.01f)

        val edgeOn = BadgeSolid(size, 90f)
        assertFalse(edgeOn.frontVisible)
        assertFalse(edgeOn.backVisible)
        assertTrue(BadgeSolid(size, 120f).backVisible)
    }

    @Test
    fun backPlaneSitsBehindTheFrontByTheThickness() {
        // 옆으로 돌리면 뒷면 가운데가 앞면 가운데와 두께만큼 떨어져 보임
        val solid = BadgeSolid(size, 60f)
        val z = solid.thickness / 2f
        val front = solid.project(0f, 0f, z)
        val back = solid.project(0f, 0f, -z)
        assertTrue(front.x - back.x > solid.thickness * 0.8f)
    }

    @Test
    fun rimShowsOnlyWhenTurnedAndComesFarFirst() {
        val circle = circleSilhouette()
        assertTrue(BadgeSolid(size, 0f).rim(circle).isEmpty())
        val pieces = BadgeSolid(size, 50f).rim(circle)
        assertTrue(pieces.isNotEmpty())
        assertEquals(pieces.sortedBy { it.depth }.map { it.depth }, pieces.map { it.depth })
    }

    @Test
    fun silhouetteFindsTheOpaqueEdge() {
        val side = 100
        val pixels =
            IntArray(side * side) { i ->
                val x = i % side - side / 2f
                val y = i / side - side / 2f
                if (x * x + y * y <= 30f * 30f) 0xFF808080.toInt() else 0
            }
        val silhouette = assertNotNull(BadgeSilhouette.of(pixels, side))
        silhouette.points.forEach { p ->
            val r = (p - Offset(0.5f, 0.5f)).getDistance() * side
            assertTrue(abs(r - 30f) < 2.5f, "r=$r")
        }
    }

    @Test
    fun silhouetteKeepsAShieldTip() {
        // 방패처럼 아래가 뾰족한 모양. 옆면이 끝까지 내려와야 앞면이 종이처럼 삐져나오지 않음
        val side = 200
        val tip = 170f
        val pixels =
            IntArray(side * side) { i ->
                val x = i % side + 0.5f
                val y = i / side + 0.5f
                val half = if (y < 100f) 60f else 60f * (tip - y) / (tip - 100f)
                if (y in 40f..tip && abs(x - 100f) <= half) 0xFF808080.toInt() else 0
            }
        val silhouette = assertNotNull(BadgeSilhouette.of(pixels, side))
        val drawnTip = pixels.indices.filter { pixels[it] != 0 }.maxOf { it / side } + 1f
        val lowest = silhouette.points.maxOf { it.y } * side
        assertTrue(abs(lowest - drawnTip) < 1f, "lowest=$lowest drawn=$drawnTip")
    }

    private fun circleSilhouette(): BadgeSilhouette {
        val points = List(64) { i -> 2f * PI.toFloat() * i / 64 }.map { Offset(0.5f + 0.35f * cos(it), 0.5f + 0.35f * sin(it)) }
        val normals = points.map { (it - Offset(0.5f, 0.5f)) / 0.35f }
        return BadgeSilhouette(points, normals, List(points.size) { Color.Gray })
    }

    private fun assertClose(expected: Offset, actual: Offset, message: String) {
        assertTrue(abs(expected.x - actual.x) < 0.5f && abs(expected.y - actual.y) < 0.5f, "$message expected=$expected actual=$actual")
    }
}
