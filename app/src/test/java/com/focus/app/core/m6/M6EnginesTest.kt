package com.focus.app.core.m6

import com.focus.app.core.backup.BackupZipCodec
import com.focus.app.core.backup.FocusBackupPayload
import com.focus.app.core.backup.OnboardingProfileBackup
import com.focus.app.core.notifications.NotificationTagEngine
import com.focus.app.core.onboarding.ExamEntry
import com.focus.app.core.onboarding.ExamSearchEngine
import com.focus.app.core.onboarding.ExamStoryStatsEngine
import com.focus.app.core.widgets.StudyGoalWidgetState
import com.focus.app.core.widgets.StudyGoalWidgetStateEngine
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M6EnginesTest {

    private val notifEngine = NotificationTagEngine()
    private val widgetEngine = StudyGoalWidgetStateEngine()
    private val examSearchEngine = ExamSearchEngine()
    private val examStoryEngine = ExamStoryStatsEngine()

    @Test
    fun `notification tag engine checks C68 suppression exemptions and 6-tier coalesce`() {
        // Call category & ongoing & self package exempt from Focus suppression
        assertFalse(
            notifEngine.shouldSuppressForFocusMode(
                packageName = "com.whatsapp",
                ownPackage = "com.focus.app",
                isClearable = true,
                isOngoing = false,
                category = "call",
                isFocusSessionActive = true,
                isNotificationsBlocked = true,
                isPausedOrOnBreak = false,
                isPkgBlocked = true,
            ),
        )
        assertTrue(
            notifEngine.shouldSuppressForFocusMode(
                packageName = "com.instagram.android",
                ownPackage = "com.focus.app",
                isClearable = true,
                isOngoing = false,
                category = "social",
                isFocusSessionActive = true,
                isNotificationsBlocked = true,
                isPausedOrOnBreak = false,
                isPkgBlocked = true,
            ),
        )

        // WhatsApp silent_notifications -> scheduled; id=4 -> instant
        assertEquals(
            NotificationTagEngine.TAG_SCHEDULED,
            notifEngine.resolveSixTierTag(
                packageName = "com.whatsapp",
                channelId = "silent_notifications",
                notificationKey = "k1",
                notificationId = 99,
                isOngoing = false,
                isSystemNonLauncherApp = false,
                userExactKeyTag = "instant",
                userChannelTag = null,
                userAppTag = null,
                adminChannelWhitelistTag = null,
                adminAppWhitelistTag = null,
            ),
        )
        assertEquals(
            NotificationTagEngine.TAG_INSTANT,
            notifEngine.resolveSixTierTag(
                packageName = "com.whatsapp",
                channelId = "messages",
                notificationKey = "k2",
                notificationId = 4,
                isOngoing = false,
                isSystemNonLauncherApp = false,
                userExactKeyTag = null,
                userChannelTag = null,
                userAppTag = null,
                adminChannelWhitelistTag = null,
                adminAppWhitelistTag = null,
            ),
        )

        // 6-tier fallback order
        assertEquals(
            NotificationTagEngine.TAG_PROTECTED_INSTANT,
            notifEngine.resolveSixTierTag(
                packageName = "com.slack",
                channelId = "dm",
                notificationKey = "k3",
                notificationId = 1,
                isOngoing = false,
                isSystemNonLauncherApp = false,
                userExactKeyTag = null,
                userChannelTag = null,
                userAppTag = null,
                adminChannelWhitelistTag = NotificationTagEngine.TAG_PROTECTED_INSTANT,
                adminAppWhitelistTag = NotificationTagEngine.TAG_SCHEDULED,
            ),
        )

        // Digest slot wraps from night to 09:00 (540) and dead-listener checks 24h window
        assertEquals(780, notifEngine.nextDigestMinutesOfDay(600))
        assertEquals(540, notifEngine.nextDigestMinutesOfDay(1330))
        assertFalse(notifEngine.isListenerLikelyDead(100_000L, 100_000L + 3_600_000L))
        assertTrue(notifEngine.isListenerLikelyDead(100_000L, 100_000L + 90_000_000L))
    }

    @Test
    fun `study goal widget 14-state machine resolves all states accurately`() {
        assertEquals(
            StudyGoalWidgetState.FOCUSING,
            widgetEngine.resolveState(true, 120, 30, 10, true, 0),
        )
        assertEquals(
            StudyGoalWidgetState.NO_GOAL,
            widgetEngine.resolveState(false, 0, 0, 10, false, 0),
        )
        assertEquals(
            StudyGoalWidgetState.GOAL_DONE,
            widgetEngine.resolveState(false, 120, 120, 15, true, 0),
        )
        assertEquals(
            StudyGoalWidgetState.REST_WELL,
            widgetEngine.resolveState(false, 120, 130, 22, true, 0),
        )
        assertEquals(
            StudyGoalWidgetState.FIRST_FOCUS,
            widgetEngine.resolveState(false, 120, 0, 10, false, 0),
        )
        assertEquals(
            StudyGoalWidgetState.MISSED_YOU,
            widgetEngine.resolveState(false, 120, 0, 10, true, 4),
        )
        assertEquals(
            StudyGoalWidgetState.LAST_HOUR,
            widgetEngine.resolveState(false, 120, 0, 23, true, 1),
        )
        assertEquals(
            StudyGoalWidgetState.ALMOST,
            widgetEngine.resolveState(false, 100, 85, 18, true, 0),
        )
        assertEquals(
            StudyGoalWidgetState.HALFWAY,
            widgetEngine.resolveState(false, 100, 50, 18, true, 0),
        )
        assertEquals(
            StudyGoalWidgetState.KEEP_GOING,
            widgetEngine.resolveState(false, 100, 10, 18, true, 0),
        )
    }

    @Test
    fun `exam search ranks matches and story stats computes exact basis points`() {
        val exams = listOf(
            ExamEntry(id = "upsc", name = "UPSC", category = "govt", aliases = listOf("ias"), popularity = 9000, fullName = "Union Public Service Commission"),
            ExamEntry(id = "neet", name = "NEET", category = "medical", aliases = listOf("mbbs entrance"), popularity = 10000, fullName = "National Eligibility cum Entrance Test"),
            ExamEntry(id = "jee", name = "IIT JEE", category = "engineering", aliases = listOf("jee main"), popularity = 9500, fullName = "Joint Entrance Examination"),
        )
        val aliasMatch = examSearchEngine.search("ias", exams)
        assertEquals("upsc", aliasMatch.first().id)

        // NEET 2026: 64121 / 1999895 = 320 bp -> Only 3%
        assertEquals("Only 3%", examStoryEngine.computeChanceLabel(1_999_895, 64_121, 10))
        // UPSC: 958 / 576793 = 16 bp < 100 bp -> Less than 1%
        assertEquals("Less than 1%", examStoryEngine.computeChanceLabel(576_793, 958, 10))
        // > 10% returns null
        assertNull(examStoryEngine.computeChanceLabel(100, 25, 10))

        assertEquals("this year", examStoryEngine.yearWord(2026, 2026))
        assertEquals("last year", examStoryEngine.yearWord(2025, 2026))
        assertNull(examStoryEngine.yearWord(2024, 2026))
    }

    @Test
    fun `backup zip codec round-trips payload json cleanly`() {
        val gson = Gson()
        val payload = FocusBackupPayload(
            exportedAtMs = 123456L,
            onboardingProfile = OnboardingProfileBackup(
                selectedExamId = "neet",
                selectedExamName = "NEET",
                screenBucketKey = "h6_9",
                dailyGoalMins = 180,
            ),
        )
        val zipBytes = BackupZipCodec.encodeBackupZip(
            gson.toJson(payload),
            attachmentsByPath = mapOf("study_snaps/sample.webp" to byteArrayOf(1, 2, 3, 4)),
        )
        val decoded = BackupZipCodec.decodeBackupArchive(zipBytes)
        assertNotNull(decoded)
        assertEquals(4, decoded!!.attachmentsByPath["study_snaps/sample.webp"]?.size)
        val restored = gson.fromJson(decoded.jsonPayload, FocusBackupPayload::class.java)
        assertEquals("neet", restored.onboardingProfile?.selectedExamId)
        assertEquals(180, restored.onboardingProfile?.dailyGoalMins)
        assertEquals(listOf(480, 1200), notifEngine.parseScheduleSlotsCsv("08:00, 20:00"))
    }
}
