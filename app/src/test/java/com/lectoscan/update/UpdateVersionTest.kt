package com.lectoscan.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionTest {

    @Test
    fun newerPatchVersionIsNewer() {
        assertTrue(UpdateVersion.isNewer("v1.0.1", "1.0"))
    }

    @Test
    fun newerMinorVersionIsNewer() {
        assertTrue(UpdateVersion.isNewer("v1.1", "1.0.9"))
    }

    @Test
    fun sameVersionIsNotNewer() {
        assertFalse(UpdateVersion.isNewer("v1.0", "1.0"))
    }

    @Test
    fun zeroPaddedEqualVersionsAreNotNewer() {
        assertFalse(UpdateVersion.isNewer("v1.0.0", "1.0"))
    }

    @Test
    fun olderVersionIsNotNewer() {
        assertFalse(UpdateVersion.isNewer("v0.9", "1.0"))
    }

    @Test
    fun suffixAfterDashIsIgnored() {
        assertTrue(UpdateVersion.isNewer("v2.0-beta", "1.9.9"))
    }

    @Test
    fun shortRemoteVersionComparesByPadding() {
        assertTrue(UpdateVersion.isNewer("2", "1.9"))
        assertFalse(UpdateVersion.isNewer("1", "1.9"))
    }
}
