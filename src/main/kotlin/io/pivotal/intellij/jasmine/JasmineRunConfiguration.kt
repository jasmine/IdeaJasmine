package io.pivotal.intellij.jasmine

import com.intellij.execution.ExecutionException
import com.intellij.execution.Executor
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.LocatableConfigurationBase
import com.intellij.execution.configurations.RuntimeConfigurationError
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.javascript.nodejs.debug.NodeDebugRunConfiguration
import com.intellij.javascript.nodejs.interpreter.local.NodeJsLocalInterpreter
import com.intellij.javascript.nodejs.util.NodePackage
import com.intellij.openapi.project.Project
import com.intellij.util.PathUtil
import io.pivotal.intellij.jasmine.scope.JasmineScope
import io.pivotal.intellij.jasmine.util.JasmineSerializationUtil
import io.pivotal.intellij.jasmine.util.TestNameUtil
import org.jdom.Element
import java.nio.file.Paths
import kotlin.io.path.isRegularFile


class JasmineRunConfiguration(project: Project, factory: ConfigurationFactory, name: String)
    : LocatableConfigurationBase<Any>(project, factory, name), NodeDebugRunConfiguration {
    var jasmineRunSettings = JasmineRunSettings()
    // One package per runner, so switching runners in the editor keeps each choice
    private val packages = mutableMapOf<JasmineRunner, NodePackage>()

    override fun getConfigurationEditor() = JasmineConfigurationEditor(project)

    override fun getState(executor: Executor, environment: ExecutionEnvironment): JasmineRunProfileState {
        if (jasmineRunSettings.runner == JasmineRunner.BROWSER && executor.id == DefaultDebugExecutor.EXECUTOR_ID) {
            throw ExecutionException(
                "Debugging is not supported with jasmine-browser-runner: the specs run in the browser, not in Node. " +
                        "Run the tests instead, or start 'jasmine-browser-runner serve' and debug them in the browser."
            )
        }
        return JasmineRunProfileState(project, this, executor, environment)
    }

    /** The package of the selected runner: `jasmine` or `jasmine-browser-runner`. */
    fun selectedJasminePackage(): NodePackage = jasminePackage(jasmineRunSettings.runner)

    fun jasminePackage(runner: JasmineRunner): NodePackage = packages.getOrPut(runner) {
        val interpreter = NodeJsLocalInterpreter.tryCast(jasmineRunSettings.nodeJs.resolve(project))
        NodePackage.findPreferredPackage(project, runner.packageName, interpreter)
    }

    fun setJasminePackage(nodePackage: NodePackage) = setJasminePackage(jasmineRunSettings.runner, nodePackage)

    fun setJasminePackage(runner: JasmineRunner, nodePackage: NodePackage) {
        packages[runner] = nodePackage
    }

    override fun checkConfiguration() {
        val scope = jasmineRunSettings.scope

        if (scope.requiresSpecFile()) {
            when {
                jasmineRunSettings.specFile.isBlank() -> throw RuntimeConfigurationError("Unspecified spec file")
                !Paths.get(jasmineRunSettings.specFile).isRegularFile()
                    -> throw RuntimeConfigurationError("No such spec file")
            }
        }

        if (scope.requiresTestNames() && jasmineRunSettings.testNames.isEmpty()) {
            throw RuntimeConfigurationError("Unspecified ${scope.name.lowercase()} name")
        }

        selectedJasminePackage().validateForRunConfiguration(jasmineRunSettings.runner.packageName)
    }

    private fun JasmineScope.requiresSpecFile(): Boolean {
        return this == JasmineScope.SPEC_FILE || this == JasmineScope.SUITE || this == JasmineScope.TEST
    }

    private fun JasmineScope.requiresTestNames(): Boolean {
        return this == JasmineScope.SUITE || this == JasmineScope.TEST
    }

    override fun suggestedName(): String? = when (jasmineRunSettings.scope) {
        JasmineScope.ALL -> "All Tests"
        JasmineScope.SPEC_FILE -> PathUtil.getFileName(jasmineRunSettings.specFile)
        JasmineScope.SUITE, JasmineScope.TEST -> TestNameUtil.getPresentableName(jasmineRunSettings.testNames)
    }

    override fun getActionName(): String? = when (jasmineRunSettings.scope) {
        JasmineScope.SUITE, JasmineScope.TEST -> jasmineRunSettings.testNames.lastOrNull()
        else -> super.getActionName()
    }

    override fun writeExternal(element: Element) {
        super.writeExternal(element)
        JasmineSerializationUtil.writeXml(element, jasmineRunSettings)
    }

    override fun readExternal(element: Element) {
        super.readExternal(element)
        jasmineRunSettings = JasmineSerializationUtil.readXml(element)
    }
}

