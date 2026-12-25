package com.midknight.pixelnotes.domain

import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HapticManagerTest {

    @Test
    fun allHapticMethodsExecuteWithoutThrowing() {
        val manager = HapticManager(ApplicationProvider.getApplicationContext())
        manager.tick()
        manager.click()
        manager.heavyClick()
        manager.selection()
    }
}
