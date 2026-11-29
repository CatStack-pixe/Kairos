package com.infinity.kairos.build

import java.io.File
import java.util.Properties
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class AppVersion(
    val name: String,
    val code: Int,
    val gitHash: String,
    val isDirty: Boolean,
) {
    val gitRevision: String
        get() = if (isDirty) "$gitHash-dirty" else gitHash

    val androidVersionName: String
        get() = "$name+$gitRevision"
}

object VersionManager {
    private const val MAX_CAPTURED_GIT_OUTPUT = 1_048_576

    fun load(projectDir: File, gitHashOverride: String? = null): AppVersion {
        val properties = Properties()
        File(projectDir, "version.properties").inputStream().use(properties::load)

        val versionName = requireNotNull(properties.getProperty("versionName")) {
            "version.properties must define versionName"
        }.trim()
        require(Regex("""\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?""").matches(versionName)) {
            "versionName must use semantic version format, got: $versionName"
        }

        val versionCode = requireNotNull(properties.getProperty("versionCode")) {
            "version.properties must define versionCode"
        }.trim().toInt()
        require(versionCode > 0) { "versionCode must be greater than zero" }

        val override = gitHashOverride?.trim()
        require(override == null || Regex("""[0-9a-fA-F]{7,40}""").matches(override)) {
            "Gradle property gitHash must be a 7-40 character hexadecimal Git hash"
        }

        val gitHash = override?.lowercase()
            ?: runGit(projectDir, "rev-parse", "--short=7", "HEAD")
                ?.takeIf(String::isNotBlank)
                ?.lowercase()
            ?: "nogit"
        val workingTreeStatus = if (override == null && gitHash != "nogit") {
            runGit(projectDir, "status", "--porcelain", "--untracked-files=normal")
        } else {
            null
        }
        val isDirty = override == null &&
            gitHash != "nogit" &&
            (workingTreeStatus == null || workingTreeStatus.isNotBlank())

        return AppVersion(versionName, versionCode, gitHash, isDirty)
    }

    private fun runGit(projectDir: File, vararg arguments: String): String? = try {
        val process = ProcessBuilder("git", *arguments)
            .directory(projectDir)
            .redirectErrorStream(true)
            .start()
        val output = StringBuilder()
        val outputReadFailed = AtomicBoolean(false)
        val outputReader = Thread({
            try {
                process.inputStream.bufferedReader().use { reader ->
                    val buffer = CharArray(8192)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        if (output.length < MAX_CAPTURED_GIT_OUTPUT) {
                            val remaining = MAX_CAPTURED_GIT_OUTPUT - output.length
                            output.append(buffer, 0, minOf(count, remaining))
                        }
                    }
                }
            } catch (_: Exception) {
                outputReadFailed.set(true)
            }
        }, "kairos-version-git-output").apply {
            isDaemon = true
            start()
        }
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            outputReader.join(5_000)
            null
        } else {
            outputReader.join(5_000)
            if (outputReader.isAlive || outputReadFailed.get() || process.exitValue() != 0) {
                null
            } else {
                output.toString().trim()
            }
        }
    } catch (_: Exception) {
        null
    }
}
