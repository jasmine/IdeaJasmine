package io.pivotal.intellij.jasmine.util

import com.intellij.lang.javascript.library.JSLibraryUtil
import com.intellij.lang.javascript.psi.JSFile
import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.notification.Notifications
import com.intellij.openapi.vfs.VirtualFile
import io.pivotal.intellij.jasmine.JasmineRunner

object JasmineUtil {
    val runnableFnNames = arrayOf("describe", "fdescribe", "it", "fit")

    /** The config files jasmine-browser-runner looks for, in spec/support, when none is given. */
    val browserConfigFileNames = listOf("jasmine-browser.mjs", "jasmine-browser.js", "jasmine-browser.json")

    fun isJasmineConfigFile(file: VirtualFile?): Boolean {
        return file != null &&
                file.isValid &&
                !file.isDirectory &&
                file.nameSequence.startsWith("jasmine", true) &&
                !JSLibraryUtil.isProbableLibraryFile(file)
    }

    /**
     * Checks if a JavaScript file could be a Jasmine test file by analyzing content for test constructs.
     * This isn't precise: it could return false positives in some cases.
     */
    fun isJasmineTestFile(jsFile: JSFile): Boolean {
        return runnableFnNames.any { fn -> jsFile.text.contains("$fn(") }
    }

    /**
     * The nearest directory at or above [file] that has a package.json: where a Jasmine runner is
     * normally installed and launched from.
     */
    fun findPackageRoot(file: VirtualFile): VirtualFile? {
        var dir: VirtualFile? = if (file.isDirectory) file else file.parent
        while (dir != null) {
            if (dir.findChild("package.json") != null) return dir
            dir = dir.parent
        }
        return null
    }

    /**
     * Guesses which runner a package uses: the browser runner when jasmine-browser-runner is installed or
     * configured there and the Node runner is not. Returns null when there is nothing to go on, or both are set up.
     */
    fun detectRunner(packageRoot: VirtualFile): JasmineRunner? {
        val nodeModules = packageRoot.findChild("node_modules")
        val support = packageRoot.findFileByRelativePath("spec/support")

        val hasBrowserRunner = nodeModules?.findChild(JasmineRunner.BROWSER.packageName) != null ||
                browserConfigFileNames.any { support?.findChild(it) != null }
        val hasNodeRunner = nodeModules?.findChild(JasmineRunner.NODE.packageName) != null ||
                support?.findChild("jasmine.json") != null

        return when {
            hasBrowserRunner && !hasNodeRunner -> JasmineRunner.BROWSER
            hasNodeRunner && !hasBrowserRunner -> JasmineRunner.NODE
            else -> null
        }
    }

    /**
     * This function is here to serve as an aid in troubleshooting during development. It can be used to
     * display information of interest at various points of execution.
     */
    fun notify(message: String) {
        val notification = Notification("Jasmine Plugin", "Jasmine", message, NotificationType.INFORMATION)
        Notifications.Bus.notify(notification)
    }
}
