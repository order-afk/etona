package com.orderafk.sadetv.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Nothing else notices a text that exists in one language only: the app would show the Turkish one. */
class StringsTest {
    private val turkish = texts("values")
    private val english = texts("values-en")

    @Test
    fun everyTextExistsInBothLanguages() = assertEquals(turkish.keys, english.keys)

    @Test
    fun placeholdersAreTheSame() {
        val placeholder = Regex("""%\d\$\w""")
        for ((name, text) in turkish) {
            assertEquals(name, placeholder.findAll(text).map { it.value }.toList(),
                placeholder.findAll(english.getValue(name)).map { it.value }.toList())
        }
    }

    @Test
    fun englishHasNoTurkishLetters() {
        val left = english.filterValues { text -> text.any { it in "çğıöşüÇĞİÖŞÜ" } }
        assertTrue("$left", left.isEmpty())
    }

    private fun texts(folder: String): Map<String, String> {
        val file = File("src/main/res/$folder/strings.xml")
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }
}
