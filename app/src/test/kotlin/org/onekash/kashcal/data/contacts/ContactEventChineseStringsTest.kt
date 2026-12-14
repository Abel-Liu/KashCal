package org.onekash.kashcal.data.contacts

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test

/** The localized ordinal already includes 第; its title template must not add it again. */
class ContactEventChineseStringsTest {
    @Test fun `simplified birthday and anniversary titles contain one ordinal prefix`() {
        assertTitles("values-zh-rCN", "个", "周年纪念日")
    }

    @Test fun `traditional birthday and anniversary titles contain one ordinal prefix`() {
        assertTitles("values-zh-rTW", "個", "週年紀念日")
    }

    private fun assertTitles(directory: String, birthdayUnit: String, anniversaryLabel: String) {
        val relative = "src/main/res/$directory/strings.xml"
        val file = listOf(File(relative), File("app/$relative")).first { it.isFile }
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(file).getElementsByTagName("string")
        val strings = (0 until nodes.length).associate { index ->
            val node = nodes.item(index)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
        val ordinals = listOf(
            1 to "st", 2 to "nd", 3 to "rd", 4 to "th",
            11 to "th", 12 to "th", 13 to "th",
            21 to "st", 22 to "nd", 23 to "rd", 30 to "th", 149 to "th",
        )
        for ((age, suffix) in ordinals) {
            val ordinal = String.format(Locale.ROOT, strings.getValue("ordinal_suffix_$suffix"), age)
            val birthday = String.format(Locale.ROOT, strings.getValue("contact_birthday_with_age"), "小明", ordinal)
            val anniversary = String.format(Locale.ROOT, strings.getValue("contact_anniversary_with_age"), "小明", ordinal)
            assertEquals("$directory birthday at $age", "小明的第${age}${birthdayUnit}生日", birthday)
            assertEquals("$directory anniversary at $age", "小明的第${age}${anniversaryLabel}", anniversary)
        }
    }
}
