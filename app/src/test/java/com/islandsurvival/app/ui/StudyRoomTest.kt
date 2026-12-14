package com.islandsurvival.app.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.islandsurvival.app.domain.JoinLink
import com.islandsurvival.app.domain.RoomMember
import com.islandsurvival.app.domain.RoomState
import com.islandsurvival.app.domain.StudyRoom
import com.islandsurvival.app.domain.StudyRooms
import com.islandsurvival.app.platform.CloudClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class StudyRoomRulesTest {
    private val m = 60_000L

    @Test
    fun togetherCountsTheUnionOfOthersSessionsInsideMine() {
        // Mine: 0–60 min. Others: 10–30 and 20–40 (overlapping) and 50–90.
        val others = listOf(10 * m to 30 * m, 20 * m to 40 * m, 50 * m to 90 * m)
        assertEquals(40 * m, StudyRooms.togetherMs(others, 0, 60 * m))
        assertTrue(StudyRooms.earned(others, 0, 60 * m))
        assertFalse(StudyRooms.earned(listOf(0L to 29 * m), 0, 60 * m))
        assertTrue(StudyRooms.earned(listOf(0L to 30 * m), 0, 60 * m))
        assertFalse(StudyRooms.earned(emptyList(), 0, 60 * m))
    }

    @Test
    fun codesAndLinks() {
        assertEquals("ABC234", StudyRooms.normalize(" abc 234 "))
        assertTrue(StudyRooms.isCode("abc-234"))
        assertFalse(StudyRooms.isCode("ABC231")) // 1 isn't used
        assertFalse(StudyRooms.isCode("ABCD"))
        assertEquals(JoinLink.Room("K7PX2M"), JoinLink.parse(JoinLink.roomUrl("k7px2m")))
        assertEquals(JoinLink.Room("K7PX2M"), JoinLink.parse("k7px2m"))
        assertEquals(JoinLink.Room("K7PX2M"), JoinLink.parse("islandsurvival://join?room=K7PX2M"))
        assertEquals(JoinLink.Friend("amy.lin"), JoinLink.parse(JoinLink.friendUrl("Amy.Lin")))
        assertNull(JoinLink.parse("https://example.com/?room=K7PX2M"))
        assertNull(JoinLink.parse("https://luarvex.com/products/islandsurvival/join/?friend=a"))
        assertNull(JoinLink.parse("hello"))
    }

    @Test
    fun theQrCodeReadsBackAsTheLink() {
        val url = JoinLink.roomUrl("K7PX2M")
        val small = com.islandsurvival.app.platform.QrCode.bitmap(url)
        val b = android.graphics.Bitmap.createScaledBitmap(small, small.width * 8, small.height * 8, false)
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        val source = com.google.zxing.RGBLuminanceSource(b.width, b.height, px)
        val read = com.google.zxing.qrcode.QRCodeReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source)))
        assertEquals(url, read.text)
        assertEquals(JoinLink.Room("K7PX2M"), JoinLink.parse(read.text))
    }

    @Test
    fun readsTheServersRoom() {
        val r = CloudClient.parseStudyRoom(
            """{"code":"K7PX2M","name":"期末衝刺","mine":true,"members":[
              {"id":"u1","name":"Amy","username":"amy","me":true,"owner":true,"state":"focus","started":1000,"until":2000000,"today":40,"seen":3},
              {"id":"u2","name":"Bob","username":null,"me":false,"owner":false,"state":"idle","started":null,"until":null,"today":0,"seen":500}]}""",
        )!!
        assertEquals("K7PX2M", r.code)
        assertEquals(RoomState.FOCUS, r.members[0].state)
        assertNull(r.members[1].username)
        assertTrue(r.members[1].away)
        assertEquals(1, r.focusingCount(1500))
        assertNull(CloudClient.parseStudyRoom("null"))
    }
}

/** 1.0.0: 讀書室 from the focus page: the room, who is focusing, the QR code, leaving. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class StudyRoomFlowTest : FlowTestBase("room_") {

    @Test
    fun theRoomShowsWhoIsFocusingAndItsQrCode() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        val now = System.currentTimeMillis()
        val room = StudyRoom(
            "K7PX2M", "期末衝刺", true,
            listOf(
                RoomMember("u1", "Amy", "amy", me = true, owner = true, state = RoomState.IDLE, startedMs = null, untilMs = null, todayMinutes = 25, seenSec = 0),
                RoomMember("u2", "Bob", "bob", me = false, owner = false, state = RoomState.FOCUS, startedMs = now - 5 * 60_000, untilMs = now + 20 * 60_000, todayMinutes = 70, seenSec = 400),
                RoomMember("u3", "Cat", "cat", me = false, owner = false, state = RoomState.IDLE, startedMs = null, untilMs = null, todayMinutes = 0, seenSec = 900),
            ),
        )
        tab("focus")
        rule.onNodeWithTag("study-room-card").performScrollTo()
        waitText("開或加入讀書室")
        rule.runOnUiThread { vm.setStudyRoomForTest(room) }
        waitText("進入讀書室")
        rule.onNodeWithTag("study-room-open").performClick()
        waitTag("study-room")
        waitText("K7P X2M")
        // Bob's screen is off (no check-in for minutes) but his session still runs: focusing.
        waitText("專注中・剩 20 分")
        waitText("離開了")
        shot("room")
        rule.onNodeWithTag("room-qr").performClick()
        waitTag("qr-image")
        shot("qr")
        rule.onNodeWithTag("qr-close").performClick()
        rule.onNodeWithTag("room-focus").performScrollTo().performClick()
        waitTag("focus-list")
    }

    @Test
    fun withoutARoomYouOpenOneOrJoinByCode() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.setStudyRoomForTest(null); vm.route = Route.StudyRoom }
        waitTag("room-join")
        rule.onNodeWithTag("room-join-go").assertIsNotEnabled()
        rule.onNodeWithTag("room-code").performTextInput("k7p x2m")
        rule.onNodeWithTag("room-join-go").assertIsEnabled()
        waitTag("room-create")
        shot("empty")
    }

    @Test
    fun aScannedCodeThatIsntOursSaysSo() {
        waitTag("island-map")
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[GameViewModel::class.java]
        rule.runOnUiThread { vm.handleJoinText("https://example.com") }
        waitText("這不是孤島求生的 QR code")
    }
}
