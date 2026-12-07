package io.pivotal.intellij.jasmine

import com.intellij.execution.Executor
import com.intellij.execution.configurations.CommandLineState
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.execution.testframework.sm.SMTestRunnerConnectionUtil
import com.intellij.execution.testframework.sm.runner.SMTRunnerConsoleProperties
import com.intellij.execution.ui.ConsoleView
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.FileUtil
import com.intellij.util.execution.ParametersListUtil
import io.pivotal.intellij.jasmine.util.JsRegexUtil
import io.pivotal.intellij.jasmine.util.TestNameUtil
import java.io.File
import java.nio.file.Paths

class JasmineRunProfileState(
    private val project: Project,
    private val runConfig: JasmineRunConfiguration,
    private val executor: Executor,
    environment: ExecutionEnvironment
) : CommandLineState(environment) {

    public override fun startProcess(): ProcessHandler {
        val runSettings = runConfig.jasmineRunSettings
        val interpreter = runSettings.nodeJs.resolveAsLocal(project)
        val commandLine = GeneralCommandLine()

        val workingDir = runSettings.workingDir.takeIf { it.isNotBlank() } ?: project.basePath
        commandLine.withWorkDirectory(workingDir)

        commandLine.exePath = interpreter.interpreterSystemDependentPath
        runSettings.envData.configureCommandLine(commandLine, true)

        // Add debug options if we're in debug mode
        val isDebug = executor.id == DefaultDebugExecutor.EXECUTOR_ID
        if (isDebug) {
            // Add Node.js debug options
            commandLine.addParameter("--inspect-brk")
        }
        
        // Add user-specified node options
        val nodeOptionsList = ParametersListUtil.parse(runSettings.nodeOptions.trim())
        commandLine.addParameters(nodeOptionsList)

        commandLine.addParameter(jasminePath(runConfig))

        when (runSettings.runner) {
            JasmineRunner.NODE -> addNodeRunnerParameters(commandLine, runSettings)
            JasmineRunner.BROWSER -> addBrowserRunnerParameters(commandLine, runSettings)
        }

        val processHandler = KillableColoredProcessHandler(commandLine)
        ProcessTerminatedListener.attach(processHandler)
        return processHandler
    }

    override fun createConsole(executor: Executor): ConsoleView? {
        val props = JasmineConsoleProperties(runConfig, this.executor)
        return SMTestRunnerConnectionUtil.createConsole("Jasmine", props)
    }

    private fun addNodeRunnerParameters(commandLine: GeneralCommandLine, runSettings: JasmineRunSettings) {
        commandLine.addParameters(ParametersListUtil.parse(runSettings.extraJasmineOptions.trim()))

        if (runSettings.jasmineConfigFile.isNotBlank()) {
            commandLine.addParameter("--config=${runSettings.jasmineConfigFile}")
        }

        commandLine.addParameter("--reporter=${findReporterPath()}")

        if (runSettings.specFile.isNotBlank()) {
            commandLine.addParameter(runSettings.specFile)
        }

        if (runSettings.testNames.isNotEmpty()) {
            // The Node runner treats --filter as a regular expression
            val name = runSettings.testNames.joinToString(" ")
            commandLine.addParameter("--filter=${JsRegexUtil.escape(name)}")
        }
    }

    /**
     * jasmine-browser-runner has neither a --reporter option nor a spec file argument, so the reporter and
     * the spec file go into a generated config file that wraps the user's own (see intellij_browser_config.mjs).
     */
    private fun addBrowserRunnerParameters(commandLine: GeneralCommandLine, runSettings: JasmineRunSettings) {
        commandLine.addParameter("runSpecs")
        commandLine.addParameters(ParametersListUtil.parse(runSettings.extraJasmineOptions.trim()))
        commandLine.addParameter("--config=${writeBrowserConfig(runSettings)}")

        if (runSettings.testNames.isNotEmpty()) {
            // The browser runner matches --filter as plain text against the spec's full name
            commandLine.addParameter("--filter=${runSettings.testNames.joinToString(" ")}")
        }
    }

    private fun jasminePath(runConfig: JasmineRunConfiguration): String {
        val jasminePath = Paths.get(runConfig.selectedJasminePackage().systemDependentPath)
            .resolve(runConfig.jasmineRunSettings.effectiveExecutable())
        return jasminePath.toAbsolutePath().toString()
    }

    private fun findReporterPath(): String {
        val tempFile = File.createTempFile("intellij_reporter", ".js")
        tempFile.deleteOnExit()
        copyResource("intellij_reporter.js", tempFile)
        return tempFile.absolutePath
    }

    private fun writeBrowserConfig(runSettings: JasmineRunSettings): String {
        val dir = FileUtil.createTempDirectory("intellij_jasmine_browser", null, true)

        // .cjs: the reporter is a CommonJS module, whatever "type" a package.json above the temp dir declares
        copyResource("intellij_reporter.js", File(dir, "intellij_reporter.cjs"))
        val configFile = File(dir, "intellij_browser_config.mjs")
        copyResource("intellij_browser_config.mjs", configFile)

        val params = File(dir, "intellij_browser_config.json")
        params.writeText(browserConfigParams(runSettings))

        return configFile.absolutePath
    }

    private fun copyResource(name: String, target: File) {
        val inputStream = javaClass.classLoader.getResourceAsStream(name)
            ?: error("Cannot find $name in resources")

        inputStream.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        }
    }


    companion object {
        /** The parameters read by intellij_browser_config.mjs, as JSON. */
        fun browserConfigParams(runSettings: JasmineRunSettings): String {
            val specFile = if (runSettings.specFile.isNotBlank()) FileUtil.toSystemDependentName(runSettings.specFile) else ""
            return "{\"configFile\": ${jsonString(runSettings.jasmineConfigFile)}, \"specFile\": ${jsonString(specFile)}}"
        }

        private fun jsonString(value: String): String {
            val escaped = buildString {
                for (c in value) {
                    when {
                        c == '"' -> append("\\\"")
                        c == '\\' -> append("\\\\")
                        c < ' ' -> append(String.format("\\u%04x", c.code))
                        else -> append(c)
                    }
                }
            }
            return "\"$escaped\""
        }
    }

    private class JasmineConsoleProperties(
        configuration: JasmineRunConfiguration,
        executor: Executor
    ) : SMTRunnerConsoleProperties(configuration, "Jasmine", executor) {

        init {
            isUsePredefinedMessageFilter = true
            setIfUndefined(HIDE_PASSED_TESTS, false)
            setIfUndefined(HIDE_IGNORED_TEST, true)
            setIfUndefined(SCROLL_TO_SOURCE, true)
            setIfUndefined(SELECT_FIRST_DEFECT, true)
            isIdBasedTestTree = true
            isPrintTestingStartedTime = false
        }
    }
}
