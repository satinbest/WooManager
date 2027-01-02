package com.example

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifies Gradle passes the configured Robolectric Maven Central endpoint directly into the
 * test worker JVM so runtime SDK resolution does not fall back to the default repo1 host.
 */
class RobolectricConfigTest {

    @Test
    fun robolectricDependencyRepoUrl_isConfiguredOnTestWorkerJvm() {
        assertEquals(
            "https://repo.maven.apache.org/maven2",
            System.getProperty("robolectric.dependency.repo.url"),
        )
    }
}
