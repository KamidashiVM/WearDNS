package ru.wear.dns

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

class ResourcesTest {
    private fun strings(locale: String): Map<String,List<String>> {
        val path = File("src/main/res/values$locale/strings.xml")
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(path).getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filterNot { it.getAttribute("translatable") == "false" }.associate { item ->
            val name = item.getAttribute("name")
            assertTrue(name,item.textContent.isNotBlank())
            name to Regex("%[0-9]+[$][a-z]").findAll(item.textContent).map { it.value }.sorted().toList()
        }
    }

    @Test fun englishAndRussianHaveSameKeysAndPlaceholders() {
        assertEquals(strings(""),strings("-ru"))
    }
}
