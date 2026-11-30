package com.infinity.kairos.domain.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AvatarRemoteAddressTest {
    @Test
    fun qqAvatarAddressRequiresAsciiDigits() {
        assertTrue(AvatarRemoteAddress.isValidQqNumber("10000"))
        assertTrue(AvatarRemoteAddress.isValidQqNumber("123456789012"))
        assertFalse(AvatarRemoteAddress.isValidQqNumber("1234"))
        assertFalse(AvatarRemoteAddress.isValidQqNumber("1234567890123"))
        assertFalse(AvatarRemoteAddress.isValidQqNumber("１２３４５"))
        assertFalse(AvatarRemoteAddress.isValidQqNumber("1234a"))
    }

    @Test
    fun qqAvatarAddressUsesHttpsQlogoEndpoint() {
        assertEquals(
            "https://q1.qlogo.cn/g?b=qq&nk=10000&s=640",
            AvatarRemoteAddress.qqAvatarUrl("10000"),
        )
    }

    @Test
    fun wechatAvatarAddressAllowsOnlyHttpsQlogoHosts() {
        assertTrue(
            AvatarRemoteAddress.isAllowedWechatAvatarUrl(
                "https://thirdwx.qlogo.cn/mmopen/avatar.png",
            ),
        )
        assertFalse(AvatarRemoteAddress.isAllowedWechatAvatarUrl("http://wx.qlogo.cn/avatar.png"))
        assertFalse(AvatarRemoteAddress.isAllowedWechatAvatarUrl("https://example.com/avatar.png"))
        assertFalse(
            AvatarRemoteAddress.isAllowedWechatAvatarUrl(
                "https://wx.qlogo.cn.evil.example/avatar.png",
            ),
        )
        assertFalse(
            AvatarRemoteAddress.isAllowedWechatAvatarUrl(
                "https://wx.qlogo.cn@evil.example/avatar.png",
            ),
        )
        assertFalse(
            AvatarRemoteAddress.isAllowedWechatAvatarUrl(
                "https://wx.qlogo.cn:8443/avatar.png",
            ),
        )
    }
}
