package fr.auborddulit.widgetconso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LineColorTest {
    @Test
    fun lesAnciensAccentsDonnentCeluiQuiLesRemplace() {
        assertEquals(LineColor.TORRENT, LineColor.fromKey("sarcelle"))
        assertEquals(LineColor.GENTIANE, LineColor.fromKey("bleu"))
        assertEquals(LineColor.GRENAT, LineColor.fromKey("prune"))
        assertEquals(LineColor.ABRICOT, LineColor.fromKey("cuivre"))
        assertEquals(LineColor.GENET, LineColor.fromKey("ocre"))
        assertEquals(LineColor.SAPIN, LineColor.fromKey("vert"))
    }

    @Test
    fun lesValeursActuellesSontGardees() {
        LineColor.entries.forEach { assertEquals(it, LineColor.fromKey(it.key)) }
        assertNull(LineColor.fromKey(null))
        assertNull(LineColor.fromKey("inconnu"))
    }
}
