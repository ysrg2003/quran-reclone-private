package com.example.quranoffline

import com.example.quranoffline.data.RecognizerForms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The merge rule and the alignment check, on their own: no Android, no files. */
class RecognizerFormsTest {
    @Test
    fun marksAndAnnotationSignsAreDropped() {
        assertEquals("ذلك", RecognizerForms.stripMarks("ذَٰلِكَ"))
        assertEquals("يأيها", RecognizerForms.stripMarks("يَٰٓأَيُّهَا"))
        assertEquals("ٱلرحمن", RecognizerForms.stripMarks("ٱلرَّحْمَٰن"))
        assertEquals(" ", RecognizerForms.stripMarks("ۛ ۚ"))
    }

    @Test
    fun aStandaloneParticleIsJoinedToTheWordAfterIt() {
        // Their plain text has three tokens; the app has two words.
        assertEquals(listOf("يا أيها", "الناس"), RecognizerForms.buildForms("يا أيها الناس", 2))
        assertEquals(listOf("ها أنتم", "هؤلاء"), RecognizerForms.buildForms("ها أنتم هؤلاء", 2))
    }

    @Test
    fun aCountThatAlreadyMatchesIsLeftAlone() {
        assertEquals(listOf("بسم", "الله"), RecognizerForms.buildForms("بسم الله", 2))
    }

    @Test
    fun anAyahThatCannotBeAlignedGivesNothing() {
        // Two tokens where the app has three words, and no particle to join: no guess is made.
        assertNull(RecognizerForms.buildForms("بسم الله", 3))
        assertNull(RecognizerForms.buildForms("", 1))
    }

    @Test
    fun onlyAyahsWithAWordCountAndAnAlignmentAreBuilt() {
        val counts = mapOf("1:1" to 2, "2:1" to 3)
        val built = RecognizerForms.buildAll(
            mapOf("1:1" to listOf("بسم", "الله"), "2:1" to listOf("بسم", "الله"), "3:1" to listOf("الم")),
            counts,
        )
        assertEquals(setOf("1:1"), built.keys)
        assertEquals(listOf("بسم", "الله"), built["1:1"])
    }

    @Test
    fun joinedFormsAreTheOnesTheRecogniserNeeds() {
        val forms = RecognizerForms.buildAll(mapOf("1:1" to listOf("يا", "أيها", "الناس")), mapOf("1:1" to 2))
        assertTrue(forms.values.flatten().any { it.contains(' ') })
    }
}
