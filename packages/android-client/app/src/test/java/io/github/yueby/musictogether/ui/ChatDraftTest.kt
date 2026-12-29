package io.github.yueby.musictogether.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatDraftTest {
    @Test
    fun `accepted send clears draft`() {
        val result = chatDraftAfterSend("你好", accepted = true)
        assertEquals("", result.draft)
        assertNull(result.error)
    }

    @Test
    fun `rejected send keeps draft and reports inline error`() {
        val result = chatDraftAfterSend("  断线草稿  ", accepted = false)
        assertEquals("  断线草稿  ", result.draft)
        assertEquals("消息未发送，请检查连接后重试", result.error)
    }
}
