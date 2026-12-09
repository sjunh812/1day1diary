package org.sjhstudio.diary.core.export

import okio.BufferedSink
import okio.FileHandle
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use

/**
 * Android `PdfDocument`(Skia)가 쓴 PDF 묶음을 한 파일로 이어 붙임
 * 객체를 하나씩 번호만 바꿔 옮겨 메모리가 쪽 수와 무관. 묶음마다 쪽 나무만 버리고 쪽은 새 나무 하나에 담음
 * 묶음은 교차 참조 표, 압축 객체 없음, 세대 번호 0, 물려받는 쪽 속성 없음(Skia 출력)
 */
internal class PdfConcat(private val fileSystem: FileSystem) {

    fun write(parts: List<Path>, target: Path) {
        fileSystem.sink(target).buffer().use { sink ->
            val out = Output(sink)
            out.text(HEADER)
            for (part in parts) fileSystem.openReadOnly(part).use { Part(it).copyTo(out) }
            out.finish()
        }
    }

    private class Output(private val sink: BufferedSink) {
        private var position = 0L

        // 새 번호 n의 위치는 offsets[n - 1]. 카탈로그와 쪽 나무는 끝에 씀
        private val offsets = mutableListOf(0L, 0L)
        val pages = mutableListOf<Int>()

        fun reserve(): Int {
            offsets += 0L
            return offsets.size
        }

        fun begin(number: Int) {
            offsets[number - 1] = position
            text("$number 0 obj")
        }

        fun text(value: String) = bytes(value.encodeToByteArray())

        fun bytes(value: ByteArray) {
            sink.write(value)
            position += value.size
        }

        fun raw(handle: FileHandle, from: Long, count: Long) {
            handle.source(from).buffer().use { sink.write(it, count) }
            position += count
        }

        fun finish() {
            begin(PAGES)
            text("\n<</Type /Pages\n/Count ${pages.size}\n/Kids [")
            pages.forEachIndexed { index, page -> text(if (index == 0) "$page 0 R" else " $page 0 R") }
            text("]>>\nendobj\n")
            begin(CATALOG)
            text("\n<</Type /Catalog\n/Pages $PAGES 0 R>>\nendobj\n")
            val xref = position
            text("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
            offsets.forEach { text("${it.toString().padStart(XREF_DIGITS, '0')} 00000 n \n") }
            text("trailer\n<</Size ${offsets.size + 1}\n/Root $CATALOG 0 R>>\nstartxref\n$xref\n%%EOF\n")
        }
    }

    private class Part(private val handle: FileHandle) {
        private val size = handle.size()
        private val xref = startXref()

        // 옛 번호 -> 위치. 쓰는 객체만
        private val offsets: Map<Int, Long>
        private val root: Int
        private val info: Int?

        init {
            val table = read(xref, (size - xref).toInt()).decodeLatin1()
            offsets = xrefEntries(table)
            val trailer = table.substringAfter("trailer", "")
            root = refAfter("Root").find(trailer)?.groupValues?.get(1)?.toInt() ?: throw IOException("no root")
            info = refAfter("Info").find(trailer)?.groupValues?.get(1)?.toInt()
        }

        fun copyTo(out: Output) {
            // 쪽 나무 마디는 새 쪽 나무로, 카탈로그와 정보는 버림
            val renumber = HashMap<Int, Int>(offsets.size)
            val leaves = mutableListOf<Int>()
            collectPages(pagesOf(root), renumber, leaves)
            val dropped = setOfNotNull(root, info) + renumber.keys
            val ordered = offsets.entries.sortedBy { it.value }
            for ((number, _) in ordered) if (number !in dropped) renumber[number] = out.reserve()
            leaves.forEach { out.pages += renumber.getValue(it) }
            ordered.forEachIndexed { index, (number, offset) ->
                if (number in dropped) return@forEachIndexed
                val end = ordered.getOrNull(index + 1)?.value ?: xref
                copyObject(out, renumber.getValue(number), offset, end, renumber)
            }
        }

        private fun pagesOf(catalog: Int): Int =
            refAfter("Pages").find(head(catalog).text)?.groupValues?.get(1)?.toInt() ?: throw IOException("no page tree")

        private fun collectPages(node: Int, renumber: MutableMap<Int, Int>, leaves: MutableList<Int>) {
            val text = head(node).text
            if (!PAGES_TYPE.containsMatchIn(text)) {
                leaves += node
                return
            }
            renumber[node] = PAGES
            val kids = KIDS.find(text)?.groupValues?.get(1) ?: throw IOException("no kids")
            REF.findAll(kids).forEach { collectPages(it.groupValues[1].toInt(), renumber, leaves) }
        }

        private fun copyObject(out: Output, number: Int, start: Long, end: Long, renumber: Map<Int, Int>) {
            val head = head(start, end)
            out.begin(number)
            out.bytes(renumbered(head.text, renumber).encodeLatin1())
            out.raw(handle, start + head.end, end - start - head.end)
        }

        private fun head(number: Int): Head {
            val start = offsets[number] ?: throw IOException("missing object $number")
            return head(start, offsets.values.filter { it > start }.minOrNull() ?: xref)
        }

        // "n 0 obj" 뒤부터 stream 또는 endobj 앞까지. 사전이 길면 더 읽음
        private fun head(start: Long, end: Long): Head {
            var length = minOf(HEAD_CHUNK.toLong(), end - start).toInt()
            while (true) {
                val bytes = read(start, length)
                val open = OBJ.find(bytes.decodeLatin1())?.range?.last?.plus(1) ?: throw IOException("bad object at $start")
                val close = headEnd(bytes, open)
                if (close >= 0) return Head(bytes.copyOfRange(open, close).decodeLatin1(), close)
                if (length.toLong() == end - start) throw IOException("unterminated object at $start")
                length = minOf(length * 2L, end - start).toInt()
            }
        }

        private fun startXref(): Long {
            val tail = read(maxOf(0L, size - TAIL), minOf(TAIL, size).toInt()).decodeLatin1()
            return STARTXREF.findAll(tail).lastOrNull()?.groupValues?.get(1)?.toLong() ?: throw IOException("no startxref")
        }

        private fun read(from: Long, count: Int): ByteArray {
            val bytes = ByteArray(count)
            var done = 0
            while (done < count) {
                val n = handle.read(from + done, bytes, done, count - done)
                if (n <= 0) throw IOException("unexpected end")
                done += n
            }
            return bytes
        }
    }

    private class Head(val text: String, val end: Int)

    private companion object {
        const val CATALOG = 1
        const val PAGES = 2
        const val XREF_DIGITS = 10
        const val TAIL = 1024L
        const val HEAD_CHUNK = 4096

        // 두 번째 줄은 이진 파일임을 알리는 관례
        const val HEADER = "%PDF-1.4\n%âãÏÓ\n"

        val OBJ = Regex("""^\s*\d+\s+\d+\s+obj""")
        val STARTXREF = Regex("""startxref\s+(\d+)""")
        val REF = Regex("""(\d+)\s+0\s+R""")
        val KIDS = Regex("""/Kids\s*\[([^\]]*)]""")
        val PAGES_TYPE = Regex("""/Type\s*/Pages(?![A-Za-z])""")
        val REF_IN_CODE = Regex("""(?<![\d.+\-])(\d+)\s+(\d+)\s+R(?![A-Za-z0-9])""")
        val SUBSECTION = Regex("""(\d+) (\d+)""")

        fun refAfter(key: String) = Regex("""/$key\s+(\d+)\s+0\s+R""")

        fun xrefEntries(table: String): Map<Int, Long> {
            val lines = table.substringBefore("trailer").lines().map(String::trim).filter(String::isNotEmpty)
            if (lines.firstOrNull() != "xref") throw IOException("no xref table")
            val entries = HashMap<Int, Long>()
            var i = 1
            while (i < lines.size) {
                val (first, count) = SUBSECTION.matchEntire(lines[i])?.destructured ?: throw IOException("bad xref")
                repeat(count.toInt()) { k ->
                    val fields = lines[i + 1 + k].split(' ')
                    if (fields.getOrNull(2) == "n") entries[first.toInt() + k] = fields[0].toLong()
                }
                i += 1 + count.toInt()
            }
            return entries
        }

        // 글자열 밖의 참조만 새 번호로
        fun renumbered(head: String, renumber: Map<Int, Int>): String = buildString {
            var i = 0
            while (i < head.length) {
                val stringEnd = stringEnd(head, i)
                if (stringEnd > i) {
                    append(head, i, stringEnd)
                    i = stringEnd
                    continue
                }
                var j = i
                while (j < head.length && stringEnd(head, j) == j) j++
                append(
                    REF_IN_CODE.replace(head.substring(i, j)) {
                        val number = it.groupValues[1].toInt()
                        "${renumber[number] ?: throw IOException("reference to dropped object $number")} 0 R"
                    }
                )
                i = j
            }
        }

        // [at]에서 시작하는 글자열의 끝. 글자열이 아니면 [at]
        fun stringEnd(text: String, at: Int): Int = when {
            text[at] == '(' -> {
                var depth = 0
                var i = at
                while (i < text.length) {
                    when (text[i]) {
                        '\\' -> i++
                        '(' -> depth++
                        ')' -> if (--depth == 0) return i + 1
                    }
                    i++
                }
                throw IOException("unterminated string")
            }

            text[at] == '<' && text.getOrNull(at + 1) != '<' && text.getOrNull(at - 1) != '<' ->
                text.indexOf('>', at).takeIf { it >= 0 }?.plus(1) ?: throw IOException("unterminated hex string")

            else -> at
        }

        // 글자열 밖에서 처음 나오는 stream 또는 endobj 낱말의 자리. 없으면 -1
        fun headEnd(bytes: ByteArray, from: Int): Int {
            val text = bytes.decodeLatin1()
            var i = from
            while (i < text.length) {
                val stringEnd = stringEnd(text, i)
                if (stringEnd > i) {
                    i = stringEnd
                    continue
                }
                if (keywordAt(text, i, "stream") || keywordAt(text, i, "endobj")) return i
                i++
            }
            return -1
        }

        fun keywordAt(text: String, at: Int, word: String): Boolean = text.startsWith(word, at) &&
            // 앞이 / 이면 이름
            (at == 0 || text[at - 1].isWhitespace() || text[at - 1] in "()<>[]{}") &&
            (at + word.length == text.length || text[at + word.length].isPdfDelimiter())

        fun Char.isPdfDelimiter() = isWhitespace() || this in "()<>[]{}/%"

        fun ByteArray.decodeLatin1(): String = CharArray(size) { this[it].toUByte().toInt().toChar() }.concatToString()

        fun String.encodeLatin1(): ByteArray = ByteArray(length) { this[it].code.toByte() }
    }
}
