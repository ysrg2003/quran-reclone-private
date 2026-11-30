package com.example.quranoffline

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSoundTest {
    private val s = listOf("src/main/java/com/example/quranoffline/KhatmaReminders.kt", "app/src/main/java/com/example/quranoffline/KhatmaReminders.kt").map(::File).first { it.isFile }.readText()

    // v25.56: the channel must carry the default notification sound explicitly, under a NEW id (a channel keeps the sound it was created with).
    @Test fun channelSetsDefaultNotificationSoundExplicitly() {
        val ch = s.substring(s.indexOf("NotificationChannel(channelId(hits)"), s.indexOf("nm.createNotificationChannel(ch)"))
        assertTrue(ch.contains("setSound("))
        assertTrue(s.contains("TYPE_NOTIFICATION"))
        assertTrue(ch.contains("soundUri("))
        assertTrue(s.contains("setDefaults("))
        assertTrue(ch.contains("IMPORTANCE_HIGH"))
    }

    @Test fun oldSilentCapableChannelsAreDeleted() {
        assertTrue(s.contains("khatma_reminders_s57_"))
        assertTrue(s.contains("khatma_reminders_system_"))
        assertFalse(s.contains("CHANNEL_PREFIX = \"khatma_reminders_system_\""))
    }
}
