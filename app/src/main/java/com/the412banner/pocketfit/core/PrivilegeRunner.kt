package com.the412banner.pocketfit.core

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * Runs privileged commands the same way the konkr root scripts do.
 *
 * On a stock AYANEO Pocket FIT there is NO Magisk/`su` yet, but the vendor ships
 * `/product/bin/xsu` — a pre-root privilege helper (the "OKEY" method). That is what
 * lets this app patch init_boot before root even exists. Once Magisk is installed,
 * normal `su` is preferred.
 */
object PrivilegeRunner {

    enum class Backend { ROOT, XSU, NONE }

    const val XSU_PATH = "/product/bin/xsu"

    data class ExecResult(val code: Int, val output: String) {
        val ok get() = code == 0
    }

    /** Detect, in priority order, which privilege backend is usable right now. */
    fun detect(): Backend {
        // Already rooted? (e.g. user re-runs after installing Magisk)
        runRaw(listOf("su", "-c", "id -u")).let {
            if (it.output.trim() == "0") return Backend.ROOT
        }
        // Vendor pre-root helper present and functional?
        if (File(XSU_PATH).exists()) {
            runRaw(listOf(XSU_PATH, "id", "-u")).let {
                if (it.output.trim() == "0") return Backend.XSU
            }
        }
        return Backend.NONE
    }

    /** Build the argv that wraps [argv] so it runs with the given [backend]'s privilege. */
    fun wrap(backend: Backend, argv: List<String>): List<String> = when (backend) {
        Backend.ROOT -> listOf("su", "-c") + listOf(argv.joinToString(" ") { shellQuote(it) })
        Backend.XSU -> listOf(XSU_PATH) + argv
        Backend.NONE -> argv
    }

    /** One-shot privileged command, capturing combined output. */
    fun runPrivileged(backend: Backend, argv: List<String>): ExecResult =
        runRaw(wrap(backend, argv))

    /**
     * Run a privileged script file and stream each output line to [onLine].
     * Returns the exit code.
     */
    fun streamScript(
        backend: Backend,
        scriptPath: String,
        args: List<String> = emptyList(),
        onLine: (String) -> Unit,
    ): Int {
        val argv = wrap(backend, listOf("sh", scriptPath) + args)
        return stream(argv, onLine)
    }

    // --- low level ---

    private fun stream(argv: List<String>, onLine: (String) -> Unit): Int {
        return try {
            val proc = ProcessBuilder(argv).redirectErrorStream(true).start()
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    onLine(line)
                    line = reader.readLine()
                }
            }
            proc.waitFor()
        } catch (e: Exception) {
            onLine("ERROR: ${e.message}")
            -1
        }
    }

    private fun runRaw(argv: List<String>): ExecResult {
        return try {
            val proc = ProcessBuilder(argv).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            ExecResult(code, out)
        } catch (e: Exception) {
            ExecResult(-1, e.message ?: "exec failed")
        }
    }

    private fun shellQuote(s: String): String =
        if (s.isEmpty()) "''" else "'" + s.replace("'", "'\\''") + "'"
}
