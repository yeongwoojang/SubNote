package dev.ywjang.subnote.data.catalog

import dev.ywjang.subnote.domain.catalog.CatalogService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogJsonParserTest {

    @Test
    fun `이름과 별칭을 읽는다`() {
        val json = """{"services": [{"name": " 넷플릭스 ", "aliases": ["Netflix", " "]}, {"name": "티빙"}]}"""
        assertEquals(
            listOf(CatalogService("넷플릭스", listOf("Netflix")), CatalogService("티빙")),
            CatalogJsonParser.parse(json),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `이름이 비어 있으면 실패`() {
        CatalogJsonParser.parse("""{"services": [{"name": "  "}]}""")
    }

    @Test
    fun `앱에 포함된 catalog json을 읽을 수 있고 이름이 겹치지 않는다`() {
        // Gradle 단위 테스트의 작업 디렉터리는 모듈(app/)이다.
        val services = CatalogJsonParser.parse(File("src/main/assets/catalog.json").readText())

        assertTrue(services.isNotEmpty())
        val names = services.map { it.name }
        assertEquals(names.size, names.toSet().size)
        assertTrue("넷플릭스" in names)
        assertTrue("유튜브 프리미엄" in names)
    }
}
