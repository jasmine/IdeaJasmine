package io.pivotal.intellij.jasmine

/**
 * Which Jasmine runner executes the specs.
 */
enum class JasmineRunner(
    val label: String,
    val packageName: String,
    val defaultExecutable: String
) {
    /** The `jasmine` npm package: specs run in Node. */
    NODE("Node (jasmine)", "jasmine", "bin/jasmine.js"),

    /** The `jasmine-browser-runner` npm package: specs run in a browser driven by Selenium. */
    BROWSER("Browser (jasmine-browser-runner)", "jasmine-browser-runner", "bin/jasmine-browser-runner");

    override fun toString() = label

    companion object {
        private val defaultExecutables = entries.map { it.defaultExecutable }.toSet()

        /** True when [executable] is unset or is one of the runners' default executables. */
        fun isDefaultExecutable(executable: String) =
            executable.isBlank() || executable.replace('\\', '/') in defaultExecutables

        /** Browser-runner config files are named jasmine-browser.{mjs,js,json} by convention. */
        fun forConfigFileName(fileName: String): JasmineRunner? =
            if (fileName.startsWith("jasmine-browser", ignoreCase = true)) BROWSER else null
    }
}
