// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.i18n

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectraPhrasebookTest {
    private val file = listOf("src/main/assets/i18n/pt-BR.tsv", "app/src/main/assets/i18n/pt-BR.tsv")
        .map(::File).first { it.exists() }
    private val book = file.useLines { SpectraPhrasebook(it) }

    @Test
    fun translatesPlainText() {
        assertEquals("Configurações", book.translate("Settings"))
        assertEquals("Some unknown text", book.translate("Some unknown text"))
    }

    @Test
    fun keepsRuntimeValues() {
        assertEquals("3 de 8 ativos", book.translate("3 of 8 active"))
        assertEquals("Nível 2 / 5", book.translate("Level 2 / 5"))
        assertEquals("Congelar Instagram", book.translate("Freeze Instagram"))
        assertEquals("Custa \$5 {x}", SpectraPhrasebook(sequenceOf("Costs {0}\tCusta {0}")).translate("Costs \$5 {x}"))
    }

    @Test
    fun translatesJoinedText() {
        assertEquals("Pausado · Grande", book.translate("Paused · Large"))
        assertEquals(
            "2/3 proteções ativas • Bloqueio de apps desativado",
            book.translate("2/3 protections active • App Lock off"),
        )
        assertEquals("4 de 9 concluídos (interrompido antes do fim)", book.translate("4 of 9 done (stopped early)"))
        assertEquals("Apps abertos: Chrome, Maps", book.translate("Apps opened: Chrome, Maps"))
    }

    @Test
    fun everyRowIsComplete() {
        val placeholder = Regex("\\{\\d\\}")
        val dir = listOf("src/main/assets/i18n", "app/src/main/assets/i18n")
            .map(::File).first { it.isDirectory }
        val files = dir.listFiles { f -> f.isFile && f.extension == "tsv" && f.name != "ui.tsv" }
            ?.sortedBy { it.name }.orEmpty()
        assertTrue("Expected phrasebook TSV files", files.isNotEmpty())
        for (f in files) {
            f.forEachLine { line ->
                val columns = line.split('\t')
                assertEquals("${f.name}: $line", 2, columns.size)
                assertTrue("${f.name}: $line", columns.all { it.isNotBlank() })
                val (source, target) = columns.map { c -> placeholder.findAll(c).map { it.value }.sorted().toList() }
                assertEquals("${f.name}: $line", source, target)
            }
        }
    }
}
