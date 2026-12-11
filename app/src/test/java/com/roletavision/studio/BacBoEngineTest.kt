package com.roletavision.studio

import com.roletavision.studio.engine.BacBoSelfTests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BacBoEngineTest {
    @Test
    fun all31SelfTestsPass() {
        val report = BacBoSelfTests.runAllBacBoTests()
        val failures = report.cases.filter { !it.passed }.joinToString("\n") { "${it.name}: ${it.details}" }
        assertTrue("Expected at least 31 tests, got ${report.total}", report.total >= 31)
        assertEquals("Failed tests:\n$failures", 0, report.failed)
    }
}
