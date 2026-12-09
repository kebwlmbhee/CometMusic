package com.example.cometmusic.utils.buildversion

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class BuildVersionImplTest {

    @Test
    fun BuildVersionImpl_IsTiramisuOrAbove_ReturnsTrue() {
        val buildVersionImpl = BuildVersionImpl(Build.VERSION_CODES.TIRAMISU)
        assertTrue(buildVersionImpl.isTiramisuOrAbove())
    }

    @Test
    fun BuildVersionImpl_IsNotTiramisuOrAbove_ReturnsFalse() {
        val buildVersionImpl = BuildVersionImpl(Build.VERSION_CODES.S)
        assertFalse(buildVersionImpl.isTiramisuOrAbove())
    }
}
