package com.example

import com.example.data.local.DialerSettings
import com.example.data.local.ThemeMode
import com.example.data.local.ThemeScheduleMode
import com.example.data.local.formatMinutesAsClock
import com.example.data.local.isMinutesWindowActive
import com.example.data.local.resolveIsDarkTheme
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.data.model.NumberTagEntity
import com.example.data.repository.PhoneRepository
import com.example.service.ICallScreeningService
import com.example.util.ExportImportHelper
import com.example.util.PhoneNumberHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun formatDisplayNumber_formatsUsTenDigits() {
        assertEquals("(415) 602-8814", PhoneNumberHelper.formatDisplayNumber("4156028814"))
        assertEquals("+1 (415) 602-8814", PhoneNumberHelper.formatDisplayNumber("+14156028814"))
    }

    @Test
    fun findBestMatches_supportsT9NameAndNumberMatching() {
        val clara = ContactEntity(
            id = 1L,
            firstName = "Clara",
            lastName = "Vance",
            phoneNumber = "+1 (415) 602-8814",
        )
        val matchesByName = PhoneNumberHelper.findBestMatches("25272", listOf(clara))
        assertTrue(matchesByName.any { it.id == 1L })

        val matchesByDigits = PhoneNumberHelper.findBestMatches("6028814", listOf(clara))
        assertTrue(matchesByDigits.any { it.id == 1L })
    }

    @Test
    fun smartSearchContacts_searchesCompanyNicknameAndPhone() {
        val alice = ContactEntity(
            id = 2L,
            firstName = "Alice",
            lastName = "Mercer",
            company = "Veridian Labs",
            phoneNumber = "+1 415 555 0199",
        )
        val bob = ContactEntity(
            id = 3L,
            firstName = "Bob",
            lastName = "Stone",
            phoneNumber = "+1 212 555 0100",
        )
        val companyHit = PhoneNumberHelper.smartSearchContacts("veridian", listOf(alice, bob))
        assertEquals(listOf(alice), companyHit)

        val numberHit = PhoneNumberHelper.smartSearchContacts("0100", listOf(alice, bob))
        assertEquals(listOf(bob), numberHit)
    }

    @Test
    fun normalizeComparableDigits_matchesLocalAndE164() {
        assertEquals(
            PhoneNumberHelper.normalizeComparableDigits("+1 (415) 602-8814"),
            PhoneNumberHelper.normalizeComparableDigits("4156028814"),
        )
    }

    @Test
    fun collapseConsecutiveCalls_groupsSameCallerAndDirection() {
        val t = 1_700_000_000_000L
        val records = listOf(
            CallRecordEntity(id = 1, displayName = "Clara", phoneNumber = "4156028814", direction = CallDirection.MISSED.name, timestamp = t),
            CallRecordEntity(id = 2, displayName = "Clara", phoneNumber = "+14156028814", direction = CallDirection.MISSED.name, timestamp = t - 10_000),
            CallRecordEntity(id = 3, displayName = "Clara", phoneNumber = "4156028814", direction = CallDirection.OUTGOING.name, timestamp = t - 20_000),
        )
        val groups = PhoneNumberHelper.collapseConsecutiveCalls(records)
        assertEquals(2, groups.size)
        assertEquals(2, groups[0].count)
        assertEquals(1, groups[1].count)
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("00:05", PhoneNumberHelper.formatDuration(5))
        assertEquals("02:14", PhoneNumberHelper.formatDuration(134))
    }

    @Test
    fun isUssdOrMmiCode_detectsValidCodesOnly() {
        assertTrue(PhoneNumberHelper.isUssdOrMmiCode("*#06#"))
        assertTrue(PhoneNumberHelper.isUssdOrMmiCode("*123#"))
        assertFalse(PhoneNumberHelper.isUssdOrMmiCode("+14156028814"))
        assertFalse(PhoneNumberHelper.isUssdOrMmiCode("*9"))
    }

    @Test
    fun callScreeningRules_supportExactAndWildcardPrefix() {
        val norm = PhoneNumberHelper.normalizeComparableDigits("+11409988770")
        assertTrue(ICallScreeningService.matchesRule("+11409988770", norm, "140*", isPattern = true))
        assertTrue(ICallScreeningService.matchesRule("1408889999", "1408889999", "1408889999", isPattern = false))
        assertFalse(ICallScreeningService.matchesRule("4156028814", "4156028814", "140*", isPattern = true))
    }

    @Test
    fun heuristicSpamScore_flagsTelemarketerPrefixes() {
        assertTrue(ICallScreeningService.evaluateHeuristicSpamScore("1409990000") >= 75)
        assertTrue(ICallScreeningService.evaluateHeuristicSpamScore("4156028814") < 50)
    }

    @Test
    fun vCardRoundTrip_preservesNamePhoneAndOrg() {
        val contact = ContactEntity(
            firstName = "Elena",
            lastName = "Rostova",
            phoneNumber = "+14156028814",
            company = "Aurora",
            email = "elena@example.com",
        )
        val vcf = ExportImportHelper.contactToVCard(contact)
        val parsed = ExportImportHelper.parseVCardContacts(vcf)
        assertEquals(1, parsed.size)
        assertEquals("Elena", parsed[0].firstName)
        assertEquals("Rostova", parsed[0].lastName)
        assertEquals("+14156028814", parsed[0].phoneNumber)
        assertEquals("Aurora", parsed[0].company)
    }

    @Test
    fun computeFrequentlyCalled_countsLast90DaysAndExcludesBlocked() {
        val now = 1_750_000_000_000L
        val oldTs = now - (100L * 86_400_000L)
        val clara = ContactEntity(id = 10L, firstName = "Clara", lastName = "Vance", phoneNumber = "+1 415 602 8814")
        val records = listOf(
            CallRecordEntity(id = 1L, contactId = 10L, displayName = "Clara Vance", phoneNumber = "4156028814", direction = CallDirection.OUTGOING.name, timestamp = now - 10_000L),
            CallRecordEntity(id = 2L, contactId = 10L, displayName = "Clara Vance", phoneNumber = "+14156028814", direction = CallDirection.INCOMING.name, timestamp = now - 20_000L),
            CallRecordEntity(id = 3L, displayName = "Old Caller", phoneNumber = "2125550101", direction = CallDirection.OUTGOING.name, timestamp = oldTs),
            CallRecordEntity(id = 4L, displayName = "Blocked Telemarketer", phoneNumber = "1409990000", direction = CallDirection.BLOCKED.name, timestamp = now - 5_000L),
        )
        val frequent = PhoneRepository.computeFrequentlyCalled(listOf(clara), records, days = 90L, limit = 6, nowMs = now)
        assertEquals(1, frequent.size)
        assertEquals(2, frequent[0].callCount)
        assertEquals("Clara Vance", frequent[0].displayName)
    }

    @Test
    fun themeAndDndWindows_handleOvernightAndDaytimeIntervals() {
        // Overnight window 22:00 (1320) to 07:00 (420)
        assertTrue(isMinutesWindowActive(currentMinutesOfDay = 23 * 60, startMinutes = 22 * 60, endMinutes = 7 * 60))
        assertTrue(isMinutesWindowActive(currentMinutesOfDay = 6 * 60 + 59, startMinutes = 22 * 60, endMinutes = 7 * 60))
        assertFalse(isMinutesWindowActive(currentMinutesOfDay = 12 * 60, startMinutes = 22 * 60, endMinutes = 7 * 60))

        val sunsetSettings = DialerSettings(themeMode = ThemeMode.LIGHT, themeScheduleMode = ThemeScheduleMode.SUNSET)
        assertTrue(resolveIsDarkTheme(sunsetSettings, systemInDarkTheme = false, nowMinutes = 21 * 60))
        assertFalse(resolveIsDarkTheme(sunsetSettings, systemInDarkTheme = true, nowMinutes = 13 * 60))
        assertEquals("6:30 PM", formatMinutesAsClock(18 * 60 + 30))
    }

    @Test
    fun searchAllUnified_matchesContactsTagsNotesAndCallLogs() {
        val contact = ContactEntity(id = 1L, firstName = "Elena", lastName = "Vance", phoneNumber = "4155550100", notes = "Prefers morning meetings")
        val record = CallRecordEntity(id = 2L, displayName = "Courier", phoneNumber = "8005550199", direction = CallDirection.INCOMING.name, aiSummary = "Package arrived at lobby")
        val tag = NumberTagEntity(normalizedNumber = "8005550199", rawNumber = "800-555-0199", tagLabel = "Delivery", note = "BlueDart gate parcel")

        val noteHit = PhoneRepository.searchAllUnified("morning", listOf(contact), listOf(record), listOf(tag))
        assertEquals(1, noteHit.notesMatches.size)

        val tagHit = PhoneRepository.searchAllUnified("Delivery", listOf(contact), listOf(record), listOf(tag))
        assertEquals(1, tagHit.numberTags.size)

        val recHit = PhoneRepository.searchAllUnified("lobby", listOf(contact), listOf(record), listOf(tag))
        assertEquals(1, recHit.callRecords.size)
    }

    @Test
    fun matchesMonthDay_supportsIsoAndMonthDayFormats() {
        assertTrue(PhoneRepository.matchesMonthDay("1995-07-14", month = 7, day = 14))
        assertTrue(PhoneRepository.matchesMonthDay("--07-14", month = 7, day = 14))
        assertTrue(PhoneRepository.matchesMonthDay("07/14", month = 7, day = 14))
        assertFalse(PhoneRepository.matchesMonthDay("1995-07-15", month = 7, day = 14))
    }

    @Test
    fun evaluateOfflineSpamRisk_flagsShortRingBurstsIn24h() {
        val now = 1_750_000_000_000L
        val burstRecords = (1..5).map { idx ->
            CallRecordEntity(
                id = idx.toLong(),
                displayName = "Unknown",
                phoneNumber = "+1 415 555 0199",
                direction = CallDirection.MISSED.name,
                durationSeconds = 2,
                timestamp = now - idx * 60_000L,
            )
        }
        val assessment = ICallScreeningService.evaluateOfflineSpamRisk("4155550199", burstRecords, nowMs = now)
        assertTrue(assessment.score >= 50)
        assertEquals("Robocall", assessment.category)
    }
}
