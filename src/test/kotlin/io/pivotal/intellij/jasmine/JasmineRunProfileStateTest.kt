package io.pivotal.intellij.jasmine

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.openapi.util.io.FileUtil
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.runners.ExecutionEnvironmentBuilder
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.pivotal.intellij.jasmine.scope.JasmineScope
import java.io.File

class JasmineRunProfileStateTest : BasePlatformTestCase() {

    private lateinit var runExecutor: DefaultRunExecutor
    private lateinit var configFactory: ConfigurationFactory

    override fun setUp() {
        super.setUp()

        File(project.basePath).mkdirs()

        runExecutor = DefaultRunExecutor()
        configFactory = JasmineConfigurationType.getInstance().configurationFactories[0]
    }

    fun `test spec file path in command`() {
        val testFilePath = "/path/to/App.spec.js"

        val testFileCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.SPEC_FILE, specFile = testFilePath)
        )
        val suiteCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.SUITE, specFile = testFilePath)
        )
        val testCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.TEST, specFile = testFilePath)
        )

        assertTrue(testFileCommand.endsWith(testFilePath))
        assertTrue(suiteCommand.endsWith(testFilePath))
        assertTrue(testCommand.endsWith(testFilePath))
    }

    fun `test test names added as filter`() {
        val testNames = listOf("App", "spec", "name with spaces")

        val suiteCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.SUITE, testNames = testNames)
        )
        val testCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.TEST, testNames = testNames)
        )

        assertTrue(suiteCommand.endsWith("\"--filter=App spec name with spaces\""))
        assertTrue(testCommand.endsWith("\"--filter=App spec name with spaces\""))
    }

    fun `test filter escapes special regex characters`() {
        val testNames = listOf("suite", "spec with * in it")

        val testCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.TEST, testNames = testNames)
        )

        assertTrue(testCommand.endsWith("\"--filter=suite spec with \\* in it\""))
    }

    fun `test filter not added when empty test names`() {
        val noFilterCommand = commandLineFromSettings(
            JasmineRunSettings(scope = JasmineScope.TEST, testNames = emptyList())
        )

        assertTrue("--filter" !in noFilterCommand)
    }

    fun `test node runner launches the jasmine executable`() {
        val command = commandLineFromSettings(JasmineRunSettings())

        assertTrue(command, command.contains("jasmine.js"))
        assertFalse(command, command.contains("runSpecs"))
        assertTrue(command, command.contains("--reporter="))
    }

    fun `test browser runner launches runSpecs with a generated config`() {
        val command = commandLineFromSettings(JasmineRunSettings(runner = JasmineRunner.BROWSER))

        assertTrue(command, command.contains("jasmine-browser-runner runSpecs"))
        assertFalse(command, command.contains("--reporter="))

        val configFile = generatedConfigFile(command)
        val dir = configFile.parentFile
        assertTrue(configFile.isFile)
        assertTrue(File(dir, "intellij_reporter.cjs").isFile)
        assertEquals("""{"configFile": "", "specFile": ""}""", File(dir, "intellij_browser_config.json").readText())
    }

    fun `test browser runner passes config and spec file to the generated config`() {
        val command = commandLineFromSettings(JasmineRunSettings(
            runner = JasmineRunner.BROWSER,
            scope = JasmineScope.SPEC_FILE,
            jasmineConfigFile = "spec/support/jasmine-browser.mjs",
            specFile = "/path/to/App \"quoted\".spec.js"
        ))

        val params = File(generatedConfigFile(command).parentFile, "intellij_browser_config.json").readText()
        val specFile = FileUtil.toSystemDependentName("/path/to/App \"quoted\".spec.js")
            .replace("\\", "\\\\").replace("\"", "\\\"")
        assertEquals("""{"configFile": "spec/support/jasmine-browser.mjs", "specFile": "$specFile"}""", params)
        assertFalse(command, command.trimEnd('"').endsWith(".spec.js"))
    }

    fun `test browser runner passes test names as a plain text filter`() {
        val command = commandLineFromSettings(JasmineRunSettings(
            runner = JasmineRunner.BROWSER,
            scope = JasmineScope.TEST,
            testNames = listOf("suite", "spec with * in it")
        ))

        assertTrue(command, command.endsWith("\"--filter=suite spec with * in it\""))
    }

    fun `test browser runner places extra options after runSpecs`() {
        val command = commandLineFromSettings(JasmineRunSettings(
            runner = JasmineRunner.BROWSER,
            extraJasmineOptions = "--browser=firefox"
        ))

        assertTrue(command, command.contains("runSpecs --browser=firefox --config="))
    }

    fun `test browser runner cannot be debugged`() {
        val config = JasmineRunConfiguration(project, configFactory, "")
        config.jasmineRunSettings = JasmineRunSettings(runner = JasmineRunner.BROWSER)
        val debugExecutor = DefaultDebugExecutor.getDebugExecutorInstance()
        val environment = ExecutionEnvironmentBuilder.create(debugExecutor, config).build()

        assertThrows(ExecutionException::class.java) { config.getState(debugExecutor, environment) }
    }

    private fun generatedConfigFile(command: String): File {
        val path = Regex("--config=([^ \"]+intellij_browser_config\\.mjs)").find(command)!!.groupValues[1]
        return File(path)
    }

    private fun commandLineFromSettings(runSettings: JasmineRunSettings = JasmineRunSettings()): String {
        val config = JasmineRunConfiguration(project, configFactory, "")
        config.jasmineRunSettings = runSettings.copy()

        val execEnvironment = ExecutionEnvironmentBuilder.create(runExecutor, config).build()
        val runState = JasmineRunProfileState(project, config, runExecutor, execEnvironment)
        return (runState.startProcess() as KillableColoredProcessHandler).commandLine
    }
}
