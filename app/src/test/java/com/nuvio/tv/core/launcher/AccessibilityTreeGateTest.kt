package com.nuvio.tv.core.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityTreeGateTest {
    private val own = "com.nuvio.tv.launcher.test"
    private val override = "com.nuvio.tv.core.launcher.LauncherAccessibilityService"

    @Test fun homeButtonOverrideOfAnyCopyReadsNothing() {
        assertTrue(readsNothing(own, override, own))
        assertTrue(readsNothing("com.nuvio.tv.launcher", override, own))
        assertTrue(readsNothing("com.spocky.projengmenu", "some.Service", own))
    }

    @Test fun anyOtherServiceMayRead() {
        assertFalse(readsNothing("com.google.android.marvin.talkback", "com.google.android.marvin.talkback.TalkBackService", own))
        assertFalse(readsNothing("com.nuvio.tv.launcher", "some.other.Service", own))
        assertFalse(readsNothing(null, null, own))
    }
}
