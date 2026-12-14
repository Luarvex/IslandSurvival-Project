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
    fun roomNamesGoThroughTheNameFilter() {
        // The same list as 暱稱 / 島名 (the server's name_ok); its answer has its own message.
        assertFalse(com.islandsurvival.app.domain.NameFilter.isClean("期末靠北"))
        assertTrue(com.islandsurvival.app.domain.NameFilter.isClean("期末衝刺"))
        assertEquals("這個名稱不能用，換一個吧", StudyRooms.error("bad_room_name"))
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

/** 1.0.0: 讀書室 from the focus page: the room, who is focusing, leaving. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class StudyRoomFlowTest : FlowTestBase("room_") {

    @Test
    fun theRoomShowsWhoIsFocusing() {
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
        waitText("這不是孤島求生的邀請連結")
    }
}
