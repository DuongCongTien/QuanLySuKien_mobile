package com.group29.eventapp

import com.group29.eventapp.data.model.*
import com.group29.eventapp.data.remote.*
import com.group29.eventapp.data.remote.RemoteMappers.toModel
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteMappersTest {

    @Test
    fun `map EventSummaryDto preserves fields and enum status`() {
        val futureStart = System.currentTimeMillis() + 3_600_000L
        val futureEnd = futureStart + 7_200_000L
        val dto = EventSummaryDto(
            id = "11111111-1111-1111-1111-111111111111",
            legacyCode = "event_2",
            title = "AI Vietnam Hackathon 2026",
            description = "Mô tả",
            category = "Công nghệ",
            location = "Đà Nẵng",
            isOnline = false,
            startTimeMillis = futureStart,
            endTimeMillis = futureEnd,
            capacity = 200,
            registeredCount = 120,
            status = "REGISTRATION_CLOSED",
            organizerName = "Ban tổ chức",
            isFeatured = true
        )

        val model = dto.toModel()
        assertEquals(EventStatus.RegistrationClosed, model.status)
        assertEquals("AI Vietnam Hackathon 2026", model.title)
        assertEquals(true, model.isFeatured)
    }

    @Test
    fun `resolveEffectiveEventStatus syncs with startTime and endTime`() {
        val now = 2_000_000_000_000L
        // Đến giờ bắt đầu -> tự động chuyển Ongoing
        assertEquals(
            EventStatus.Ongoing,
            RemoteMappers.resolveEffectiveEventStatus("PUBLISHED", now - 60_000L, now + 3_600_000L, now)
        )
        // Quá giờ kết thúc -> tự động chuyển Completed (ENDED)
        assertEquals(
            EventStatus.Completed,
            RemoteMappers.resolveEffectiveEventStatus("ONGOING", now - 7_200_000L, now, now)
        )
        assertEquals(
            EventStatus.Completed,
            RemoteMappers.resolveEffectiveEventStatus("PUBLISHED", now - 7_200_000L, now - 1_000L, now)
        )
        // Chưa tới giờ bắt đầu -> giữ Published
        assertEquals(
            EventStatus.Published,
            RemoteMappers.resolveEffectiveEventStatus("PUBLISHED", now + 60_000L, now + 3_600_000L, now)
        )
        // Draft và Cancelled không tự đổi
        assertEquals(
            EventStatus.Draft,
            RemoteMappers.resolveEffectiveEventStatus("DRAFT", now - 60_000L, now + 3_600_000L, now)
        )
        assertEquals(
            EventStatus.Cancelled,
            RemoteMappers.resolveEffectiveEventStatus("CANCELLED", now - 60_000L, now + 3_600_000L, now)
        )
    }

    @Test
    fun `map SecretMissionDto and TimeCapsuleDto preserve statuses`() {
        val missionDto = SecretMissionDto(
            id = "m-1",
            eventId = "e-1",
            title = "Mật vụ",
            description = "Desc",
            hints = listOf("Gợi ý 1"),
            unlockedHintsCount = 1,
            totalHintsCount = 3,
            targetAction = "Quét QR",
            rewardPoints = 200,
            badgeName = "Thám tử AI",
            assignmentStatus = "PENDING_VERIFICATION",
            expiresAtMillis = 1_800_000_000_000L
        )
        assertEquals(MissionAssignmentStatus.PendingVerification, missionDto.toModel().assignmentStatus)

        val capsuleDto = TimeCapsuleDto(
            id = "c-1",
            eventId = "e-1",
            creatorId = "u-1",
            creatorName = "An",
            recipientName = "Bình",
            title = "Lời nhắn",
            message = "Đã niêm phong",
            type = "COMMUNITY",
            status = "AVAILABLE_TO_OPEN",
            createdAtMillis = 1_700_000_000_000L,
            unlockAtMillis = 1_700_010_000_000L,
            isPublic = true,
            isLocked = false
        )
        val capsule = capsuleDto.toModel()
        assertEquals(TimeCapsuleType.Community, capsule.type)
        assertEquals(TimeCapsuleStatus.AvailableToOpen, capsule.status)
    }

    @Test
    fun `map NotificationDto, MapMarkerDto and EventMemoryDto accurately`() {
        val notif = NotificationDto(
            id = "n-1",
            title = "Thông báo",
            summary = "Nội dung",
            type = "SEAT_OFFER",
            timestampMillis = 1_700_000_000_000L,
            isRead = false
        ).toModel()
        assertEquals(NotificationType.SeatOffer, notif.type)

        val marker = MapMarkerDto(
            id = "m-1",
            eventId = "e-1",
            title = "Sân khấu",
            markerType = "STAGE",
            category = "SanKhau",
            xPercent = 0.5f,
            yPercent = 0.25f,
            currentActivity = "Khai mạc"
        ).toModel()
        assertEquals("SanKhau", marker.category)
        assertEquals(0.5f, marker.xPercent)

        val memory = EventMemoryDto(
            id = "mem-1",
            eventId = "e-5",
            eventTitle = "Tech Summit",
            checkInTimeMillis = 1_700_000_000_000L,
            completedQuestsCount = 5,
            earnedPoints = 420,
            badgeName = "Người tiên phong",
            certificateTitle = "Chứng nhận",
            connectedUsers = listOf("Ngọc", "Khang"),
            isPublic = true
        ).toModel()
        assertEquals(420, memory.earnedPoints)
        assertEquals(2, memory.connectedUsers.size)
    }
}
