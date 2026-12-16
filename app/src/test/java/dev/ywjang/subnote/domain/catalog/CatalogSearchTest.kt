package dev.ywjang.subnote.domain.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogSearchTest {

    private val catalog = listOf(
        CatalogService("넷플릭스", listOf("Netflix")),
        CatalogService("유튜브 프리미엄", listOf("YouTube Premium")),
        CatalogService("유튜브 뮤직", listOf("YouTube Music")),
        CatalogService("애플 뮤직", listOf("Apple Music")),
        CatalogService("디즈니플러스", listOf("Disney+", "디즈니+")),
    )

    private fun suggest(query: String, limit: Int = CatalogSearch.DEFAULT_LIMIT) =
        CatalogSearch.suggest(catalog, query, limit)

    @Test
    fun `빈 입력이면 후보 없음`() {
        assertTrue(suggest("").isEmpty())
        assertTrue(suggest("   ").isEmpty())
    }

    @Test
    fun `이름 앞부분으로 찾는다`() {
        assertEquals(listOf("넷플릭스"), suggest("넷"))
        assertEquals(listOf("유튜브 프리미엄", "유튜브 뮤직"), suggest("유튜브"))
    }

    @Test
    fun `이름 중간 글자로도 찾는다`() {
        assertEquals(listOf("넷플릭스"), suggest("플릭"))
    }

    @Test
    fun `영문 별칭으로 대소문자 구분 없이 찾는다`() {
        assertEquals(listOf("넷플릭스"), suggest("netf"))
        assertEquals(listOf("넷플릭스"), suggest("NETFLIX"))
    }

    @Test
    fun `공백은 무시한다`() {
        assertEquals(listOf("유튜브 프리미엄"), suggest("유튜브프리"))
        assertEquals(listOf("유튜브 프리미엄"), suggest("youtube prem"))
    }

    @Test
    fun `순위가 같으면 카탈로그 순서이고 별칭 앞부분도 일치로 본다`() {
        // 둘 다 이름 중간 일치라 순위가 같으면 카탈로그 순서
        assertEquals(listOf("유튜브 뮤직", "애플 뮤직"), suggest("뮤직"))
        // 별칭 앞부분 일치
        assertEquals(listOf("애플 뮤직"), suggest("apple"))
        assertEquals(listOf("디즈니플러스"), suggest("디즈니+"))
    }

    @Test
    fun `앞부분 일치가 중간 일치보다 먼저 온다`() {
        val catalog = listOf(CatalogService("슈퍼 웨이브"), CatalogService("웨이브"))
        assertEquals(listOf("웨이브", "슈퍼 웨이브"), CatalogSearch.suggest(catalog, "웨이"))
    }

    @Test
    fun `일치하는 후보가 없으면 빈 목록`() {
        assertTrue(suggest("목록에없는서비스").isEmpty())
    }

    @Test
    fun `서비스 이름과 정확히 같으면 후보를 보여주지 않는다`() {
        assertTrue(suggest("넷플릭스").isEmpty())
        assertTrue(suggest(" 유튜브 프리미엄 ").isEmpty())
    }

    @Test
    fun `후보 수를 제한한다`() {
        assertEquals(listOf("유튜브 프리미엄"), suggest("유튜브", limit = 1))
    }
}
