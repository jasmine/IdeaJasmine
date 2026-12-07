package io.pivotal.intellij.jasmine

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.pivotal.intellij.jasmine.util.JasmineUtil

class JasmineRunnerTest : BasePlatformTestCase() {

    fun `test default executable follows the runner`() {
        assertEquals("bin/jasmine.js", JasmineRunSettings(runner = JasmineRunner.NODE).effectiveExecutable())
        assertEquals("bin/jasmine-browser-runner", JasmineRunSettings(runner = JasmineRunner.BROWSER).effectiveExecutable())
        assertEquals("bin/jasmine-browser-runner",
            JasmineRunSettings(runner = JasmineRunner.BROWSER, jasmineExecutable = "").effectiveExecutable())
        assertEquals("bin/jasmine.js",
            JasmineRunSettings(runner = JasmineRunner.NODE, jasmineExecutable = "bin\\jasmine-browser-runner").effectiveExecutable())
    }

    fun `test custom executable is kept`() {
        assertEquals("custom/run.js",
            JasmineRunSettings(runner = JasmineRunner.BROWSER, jasmineExecutable = "custom/run.js").effectiveExecutable())
    }

    fun `test browser config file names select the browser runner`() {
        assertEquals(JasmineRunner.BROWSER, JasmineRunner.forConfigFileName("jasmine-browser.mjs"))
        assertEquals(JasmineRunner.BROWSER, JasmineRunner.forConfigFileName("jasmine-browser.json"))
        assertNull(JasmineRunner.forConfigFileName("jasmine.json"))
    }

    fun `test detects browser runner from its config file`() {
        myFixture.addFileToProject("web/package.json", "{}")
        myFixture.addFileToProject("web/spec/support/jasmine-browser.json", "{}")

        assertEquals(JasmineRunner.BROWSER, JasmineUtil.detectRunner(packageRoot("web")))
    }

    fun `test detects browser runner from its installed package`() {
        myFixture.addFileToProject("web/package.json", "{}")
        myFixture.addFileToProject("web/node_modules/jasmine-browser-runner/package.json", "{}")

        assertEquals(JasmineRunner.BROWSER, JasmineUtil.detectRunner(packageRoot("web")))
    }

    fun `test detects node runner`() {
        myFixture.addFileToProject("node/package.json", "{}")
        myFixture.addFileToProject("node/spec/support/jasmine.json", "{}")

        assertEquals(JasmineRunner.NODE, JasmineUtil.detectRunner(packageRoot("node")))
    }

    fun `test detects nothing when both runners are set up`() {
        myFixture.addFileToProject("both/package.json", "{}")
        myFixture.addFileToProject("both/spec/support/jasmine.json", "{}")
        myFixture.addFileToProject("both/spec/support/jasmine-browser.mjs", "export default {}")

        assertNull(JasmineUtil.detectRunner(packageRoot("both")))
    }

    fun `test finds the nearest package root`() {
        myFixture.addFileToProject("app/package.json", "{}")
        val spec = myFixture.addFileToProject("app/spec/deep/App.spec.js", "").virtualFile

        assertEquals(packageRoot("app"), JasmineUtil.findPackageRoot(spec))
    }

    private fun packageRoot(dir: String) = myFixture.findFileInTempDir(dir)!!
}
