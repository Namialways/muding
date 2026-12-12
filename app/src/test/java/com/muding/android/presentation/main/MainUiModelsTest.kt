package com.muding.android.presentation.main

import com.muding.android.domain.usecase.CaptureResultAction
import com.muding.android.domain.usecase.FloatingBallClickAction
import com.muding.android.domain.usecase.PinHistoryRecord
import com.muding.android.domain.usecase.PinHistorySourceType
import com.muding.android.domain.usecase.PinScaleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class MainUiModelsTest {

    @Test
    fun captureSettingsSummary_returnsDirectPinLabelWhenReady() {
        val summary = captureSettingsSummary(
            action = CaptureResultAction.PIN_DIRECTLY,
            permissionGranted = true
        )

        assertEquals("截图后直接贴图", summary)
    }

    @Test
    fun captureSettingsSummary_returnsPermissionStateWhenMissingPermission() {
        val summary = captureSettingsSummary(
            action = CaptureResultAction.OPEN_EDITOR,
            permissionGranted = false
        )

        assertEquals("等待悬浮窗授权", summary)
    }

    @Test
    fun pinInteractionSettingsSummary_returnsSelectedScaleModeLabel() {
        val summary = pinInteractionSettingsSummary(PinScaleMode.LOCK_ASPECT)

        assertEquals("等比缩放", summary)
    }

    @Test
    fun storageSettingsSummary_returnsEnabledRetentionState() {
        val summary = storageSettingsSummary(pinHistoryEnabled = true)

        assertEquals("自动清理开启", summary)
    }

    @Test
    fun recordsCriteriaSummary_returnsDefaultSummaryForDefaultState() {
        val summary = recordsCriteriaSummary(
            filter = RecordsFilter.ALL,
            sort = RecordsSortOrder.NEWEST,
            query = ""
        )

        assertEquals("分类：全部 · 排序：最新", summary)
    }

    @Test
    fun recordsCriteriaSummary_includesFilterAndQueryWhenActive() {
        val summary = recordsCriteriaSummary(
            filter = RecordsFilter.TEXT,
            sort = RecordsSortOrder.NEWEST,
            query = "ocr"
        )

        assertTrue(summary.contains(RecordsFilter.TEXT.title))
        assertTrue(summary.contains("ocr"))
    }

    @Test
    fun recordsFilterButtonLabel_returnsFixedCategoryLabel() {
        assertEquals("分类", recordsFilterButtonLabel(RecordsFilter.ALL))
        assertEquals("分类", recordsFilterButtonLabel(RecordsFilter.TEXT))
    }

    @Test
    fun recordsSortButtonLabel_returnsFixedSortLabel() {
        assertEquals("排序", recordsSortButtonLabel(RecordsSortOrder.NEWEST))
        assertEquals("排序", recordsSortButtonLabel(RecordsSortOrder.FAVORITE_FIRST))
    }

    @Test
    fun settingsSections_includeStandaloneAboutEntryAtTheEnd() {
        assertEquals("关于", SettingsSection.ABOUT.title)
        assertEquals(SettingsSection.ABOUT, SettingsSection.entries.last())
    }

    @Test
    fun floatingBallClickActionLabel_returnsUserFacingActionName() {
        assertEquals("截图", floatingBallClickActionLabel(FloatingBallClickAction.SCREENSHOT))
        assertEquals("翻译", floatingBallClickActionLabel(FloatingBallClickAction.TRANSLATE))
    }

    @Test
    fun recordDateGrouping_splitsTodayYesterdayAndEarlierWithCompactTimes() {
        val zone = ZoneOffset.UTC
        val now = LocalDateTime.of(2026, 12, 11, 18, 0).toInstant(zone).toEpochMilli()
        val todayTs = LocalDateTime.of(2026, 12, 11, 17, 46).toInstant(zone).toEpochMilli()
        val yesterdayTs = LocalDateTime.of(2026, 12, 10, 9, 15).toInstant(zone).toEpochMilli()
        val earlierTs = LocalDateTime.of(2026, 12, 8, 21, 5).toInstant(zone).toEpochMilli()

        assertEquals(RecordDateBucket.TODAY, resolveRecordDateBucket(todayTs, now, zone))
        assertEquals(RecordDateBucket.YESTERDAY, resolveRecordDateBucket(yesterdayTs, now, zone))
        assertEquals(RecordDateBucket.EARLIER, resolveRecordDateBucket(earlierTs, now, zone))

        assertEquals("17:46", formatCompactRecordTime(todayTs, RecordDateBucket.TODAY, zone))
        assertEquals("09:15", formatCompactRecordTime(yesterdayTs, RecordDateBucket.YESTERDAY, zone))
        assertEquals("12-08", formatCompactRecordTime(earlierTs, RecordDateBucket.EARLIER, zone))

        val records = listOf(
            PinHistoryRecord(
                id = "1",
                imageUri = "file:///1.png",
                annotationSessionId = null,
                createdAt = todayTs,
                sourceType = PinHistorySourceType.SCREENSHOT,
                displayName = null,
                textPreview = null,
                widthPx = null,
                heightPx = null
            ),
            PinHistoryRecord(
                id = "2",
                imageUri = "file:///2.png",
                annotationSessionId = null,
                createdAt = yesterdayTs,
                sourceType = PinHistorySourceType.SCREENSHOT,
                displayName = null,
                textPreview = null,
                widthPx = null,
                heightPx = null
            ),
            PinHistoryRecord(
                id = "3",
                imageUri = "file:///3.png",
                annotationSessionId = null,
                createdAt = earlierTs,
                sourceType = PinHistorySourceType.SCREENSHOT,
                displayName = null,
                textPreview = null,
                widthPx = null,
                heightPx = null
            )
        )
        val computed = buildRecordsComputedState(records, RecordsFilter.ALL, RecordsSortOrder.NEWEST, "")
        val sections = groupRecordsByDate(computed.filteredRecords, nowMillis = now, zoneId = zone)

        assertEquals(listOf(RecordDateBucket.TODAY, RecordDateBucket.YESTERDAY, RecordDateBucket.EARLIER), sections.map { it.bucket })
        assertEquals(listOf("1"), sections[0].items.map { it.id })
        assertEquals(listOf("2"), sections[1].items.map { it.id })
        assertEquals(listOf("3"), sections[2].items.map { it.id })
    }

    @Test
    fun favoriteFilterAndFavoriteFirstSort_workAsExpected() {
        val records = listOf(
            PinHistoryRecord(
                id = "old_fav",
                imageUri = "file:///1.png",
                annotationSessionId = null,
                createdAt = 100L,
                sourceType = PinHistorySourceType.SCREENSHOT,
                displayName = null,
                textPreview = null,
                widthPx = null,
                heightPx = null,
                favorite = true
            ),
            PinHistoryRecord(
                id = "new_normal",
                imageUri = "file:///2.png",
                annotationSessionId = null,
                createdAt = 300L,
                sourceType = PinHistorySourceType.SCREENSHOT,
                displayName = null,
                textPreview = null,
                widthPx = null,
                heightPx = null,
                favorite = false
            ),
            PinHistoryRecord(
                id = "mid_fav",
                imageUri = "file:///3.png",
                annotationSessionId = null,
                createdAt = 200L,
                sourceType = PinHistorySourceType.SCREENSHOT,
                displayName = null,
                textPreview = null,
                widthPx = null,
                heightPx = null,
                favorite = true
            )
        )

        val favOnly = buildRecordsComputedState(records, RecordsFilter.FAVORITES, RecordsSortOrder.NEWEST, "")
        assertEquals(listOf("mid_fav", "old_fav"), favOnly.filteredRecords.map { it.id })

        val favFirst = buildRecordsComputedState(records, RecordsFilter.ALL, RecordsSortOrder.FAVORITE_FIRST, "")
        assertEquals(listOf("mid_fav", "old_fav", "new_normal"), favFirst.filteredRecords.map { it.id })
    }
}
