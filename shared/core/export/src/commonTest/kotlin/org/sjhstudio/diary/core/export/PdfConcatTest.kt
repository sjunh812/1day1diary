package org.sjhstudio.diary.core.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import okio.Buffer
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class PdfConcatTest {
    private val fileSystem = FakeFileSystem()
    private val target = "/out.pdf".toPath()

    @Test
    fun keepsPagesInOrderAcrossParts() {
        val parts = listOf(part("a", pages = 3), part("b", pages = 9), part("c", pages = 1))

        PdfConcat(fileSystem).write(parts, target)

        val pdf = ParsedPdf(fileSystem.read(target) { readByteArray() })
        assertEquals(List(3) { "a$it" } + List(9) { "b$it" } + List(1) { "c$it" }, pdf.pageMarks())
    }

    @Test
    fun everyReferenceResolvesAndPagesPointToNewTree() {
        PdfConcat(fileSystem).write(listOf(part("a", pages = 9), part("b", pages = 2)), target)

        val pdf = ParsedPdf(fileSystem.read(target) { readByteArray() })
        pdf.objects.forEach { (number, body) ->
            REF.findAll(body.head).forEach { assertTrue(it.groupValues[1].toInt() in pdf.objects, "$number → ${it.value}") }
        }
        pdf.pages().forEach { assertTrue(Regex("""/Parent ${pdf.pagesRoot} 0 R""").containsMatchIn(pdf.objects.getValue(it).head)) }
    }

    @Test
    fun copiesStreamBytesAndStringsUnchanged() {
        PdfConcat(fileSystem).write(listOf(part("a", pages = 2), part("b", pages = 2)), target)

        val pdf = ParsedPdf(fileSystem.read(target) { readByteArray() })
        val streams = pdf.objects.values.mapNotNull { it.stream }
        assertEquals(4, streams.count { it.contentEquals(BINARY) })
        assertEquals(4, pdf.objects.values.count { "(fake 3 0 R \\) (nested) endobj)" in it.head })
    }

    @Test
    fun rejectsReferenceToDroppedObject() {
        val bad = part("a", pages = 1, extra = "<</Back 1 0 R>>")

        assertFailsWith<IOException> { PdfConcat(fileSystem).write(listOf(bad), target) }
    }

    // Skia 출력 꼴: 정보 1, 쪽 나무는 8개씩 묶은 두 단, 쪽마다 내용 흐름과 이진 그림 흐름
    private fun part(name: String, pages: Int, extra: String? = null): Path {
        val objects = mutableMapOf<Int, ByteArray>()
        objects[1] = "<</Producer (Skia/PDF m148)>>".encodeToByteArray()
        var next = 2
        val leaves = (0 until pages).map { index ->
            val content = next++
            val image = next++
            val page = next++
            objects[content] = stream("<</Length %d>>", "BT (page $name$index) Tj ET".encodeToByteArray())
            objects[image] = stream("<</Type /XObject\n/Subtype /Image\n/Name (fake 3 0 R \\) (nested) endobj)\n/Length %d>>", BINARY)
            objects[page] = "<</Type /Page\n/Parent PARENT 0 R\n/Contents $content 0 R\n/Resources <</XObject <</X1 $image 0 R>>>>>>"
                .encodeToByteArray()
            page
        }
        val groups = leaves.chunked(8)
        val nodes = groups.map { next++ }
        val root = next++
        val catalog = next++
        groups.forEachIndexed { i, kids ->
            kids.forEach { objects[it] = objects.getValue(it).decodeToString().replace("PARENT", "${nodes[i]}").encodeToByteArray() }
            objects[nodes[i]] = "<</Type /Pages\n/Count ${kids.size}\n/Kids [${kids.joinToString(" ") { "$it 0 R" }}]\n/Parent $root 0 R>>"
                .encodeToByteArray()
        }
        objects[root] = "<</Type /Pages\n/Count $pages\n/Kids [${nodes.joinToString(" ") { "$it 0 R" }}]>>".encodeToByteArray()
        objects[catalog] = "<</Type /Catalog\n/Pages $root 0 R>>".encodeToByteArray()
        extra?.let { objects[next++] = it.encodeToByteArray() }

        val buffer = Buffer().writeUtf8("%PDF-1.4\n%âã\n")
        val offsets = mutableMapOf<Int, Long>()
        // Skia처럼 번호 순서가 아닌 차례로 씀
        for (number in objects.keys.sortedDescending()) {
            offsets[number] = buffer.size
            buffer.writeUtf8("$number 0 obj\n").write(objects.getValue(number)).writeUtf8("\nendobj\n")
        }
        val xref = buffer.size
        val size = objects.keys.max() + 1
        buffer.writeUtf8("xref\n0 $size\n0000000000 65535 f \n")
        (1 until size).forEach { buffer.writeUtf8("${offsets.getValue(it).toString().padStart(10, '0')} 00000 n \n") }
        buffer.writeUtf8("trailer\n<</Size $size\n/Root $catalog 0 R\n/Info 1 0 R>>\nstartxref\n$xref\n%%EOF")
        val path = "/$name.pdf".toPath()
        fileSystem.write(path) { write(buffer, buffer.size) }
        return path
    }

    private fun stream(dictionary: String, data: ByteArray): ByteArray = Buffer()
        .writeUtf8(dictionary.replace("%d", "${data.size}")).writeUtf8(" stream\n").write(data).writeUtf8("\nendstream")
        .readByteArray()

    private class Body(val head: String, val stream: ByteArray?)

    // 교차 참조 표로만 객체를 찾아 위치가 맞는지까지 봄
    private class ParsedPdf(private val bytes: ByteArray) {
        val objects: Map<Int, Body>
        val pagesRoot: Int

        init {
            val text = latin1(bytes)
            val xref = Regex("""startxref\s+(\d+)""").findAll(text).last().groupValues[1].toInt()
            val lines = text.substring(xref).substringBefore("trailer").trim().lines()
            val count = lines[1].split(' ')[1].toInt()
            objects = (1 until count).associateWith { number ->
                val offset = lines[2 + number].substring(0, 10).toInt()
                assertTrue(text.startsWith("$number 0 obj", offset), "xref $number")
                body(text, offset)
            }
            val root = Regex("""/Root (\d+) 0 R""").find(text.substring(xref))!!.groupValues[1].toInt()
            pagesRoot = Regex("""/Pages (\d+) 0 R""").find(objects.getValue(root).head)!!.groupValues[1].toInt()
        }

        fun pages(): List<Int> = REF.findAll(Regex("""/Kids \[([^\]]*)]""").find(objects.getValue(pagesRoot).head)!!.groupValues[1])
            .map { it.groupValues[1].toInt() }.toList()

        fun pageMarks(): List<String> = pages().map { page ->
            val content = Regex("""/Contents (\d+) 0 R""").find(objects.getValue(page).head)!!.groupValues[1].toInt()
            Regex("""\(page (\w+)\)""").find(latin1(objects.getValue(content).stream!!))!!.groupValues[1]
        }

        private fun body(text: String, offset: Int): Body {
            val start = text.indexOf("obj", offset) + 3
            val streamAt = text.indexOf(" stream\n", start)
            val end = text.indexOf("\nendobj", start)
            if (streamAt < 0 || streamAt > end) return Body(text.substring(start, end), null)
            val head = text.substring(start, streamAt)
            val length = Regex("""/Length (\d+)""").find(head)!!.groupValues[1].toInt()
            val from = streamAt + " stream\n".length
            return Body(head, bytes.copyOfRange(from, from + length))
        }

        private fun latin1(value: ByteArray) = CharArray(value.size) { (value[it].toInt() and 0xFF).toChar() }.concatToString()
    }

    private companion object {
        val REF = Regex("""(\d+) 0 R""")

        // 흐름 안의 참조·낱말 모양은 바꾸면 안 됨
        val BINARY = byteArrayOf(0, -1, 10, 13) + "3 0 R endobj stream (x".encodeToByteArray() + byteArrayOf(-128, 127)
    }
}
