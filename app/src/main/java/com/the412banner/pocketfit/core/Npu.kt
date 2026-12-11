package com.the412banner.pocketfit.core

import android.content.Context
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import java.io.File

/**
 * Pocket FIT NPU (Hexagon CDSP) switch-on, boot module and checks.
 * Files live in assets/npu. Kernel module source: yantalibal-null/Nexagon-sm8750 (GPL-2.0).
 */
object Npu {
    const val MODEL_OK = "Pocket FIT"
    const val KERNEL_OK = "6.1.75-android14-11-maybe-dirty"
    const val MODULE_ZIP = "fitnpu-magisk-v1.0.0.zip"

    private val FILES = listOf(
        MODULE_ZIP, "npu_enable.ko", "npu-on.sh", "npu_ping", "npu_check", "npu_check_unsigned",
        "status.sh", "on.sh", "module_on.sh", "module_off.sh", "tool.sh", "probe.sh",
    )

    enum class ModuleState(val label: String) {
        NONE("No"), ON("Yes"), OFF("Switched off"), REMOVING("Removed at next restart"), PENDING("Yes, from the next restart"),
    }

    data class Status(
        val model: String = "",
        val kernel: String = "",
        val npu: String = "unknown",
        val rpcd: String = "",
        val module: ModuleState = ModuleState.NONE,
        val bootLog: String = "",
        val loaded: Boolean = false,
    ) {
        val supported get() = model == MODEL_OK && kernel == KERNEL_OK
        val running get() = npu == "running"
        /** NPU already on without our kernel module (e.g. Pocket FIT Elite: on from the factory). */
        val builtIn get() = running && !loaded && module == ModuleState.NONE && !supported
    }

    data class Result(val code: Int, val lines: List<String>) {
        val ok get() = code == 0
        val text get() = lines.joinToString("\n")
    }

    /** Copies assets/npu to filesDir/npu once per installed build. */
    fun dir(ctx: Context): File {
        val d = File(ctx.filesDir, "npu")
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        val want = "${info.lastUpdateTime}"
        val stamp = File(d, ".stamp")
        if (stamp.exists() && stamp.readText() == want) return d
        d.deleteRecursively()
        d.mkdirs()
        FILES.forEach { name ->
            val f = File(d, name)
            ctx.assets.open("npu/$name").use { i -> f.outputStream().use { i.copyTo(it) } }
            f.setReadable(true, false)
        }
        d.setReadable(true, false)
        d.setExecutable(true, false)
        ctx.filesDir.setExecutable(true, false)
        stamp.writeText(want)
        return d
    }

    fun run(ctx: Context, backend: Backend, script: String, args: List<String> = emptyList(), onLine: (String) -> Unit = {}): Result {
        val lines = ArrayList<String>()
        val code = PrivilegeRunner.streamScript(backend, File(dir(ctx), script).absolutePath, args) {
            lines.add(it)
            onLine(it)
        }
        return Result(code, lines)
    }

    fun status(ctx: Context, backend: Backend): Status {
        val kv = run(ctx, backend, "status.sh").lines.mapNotNull {
            val i = it.indexOf('=')
            if (i > 0) it.substring(0, i) to it.substring(i + 1).trim() else null
        }.toMap()
        return Status(
            model = kv["model"].orEmpty(),
            kernel = kv["kernel"].orEmpty(),
            npu = kv["npu"] ?: "unknown",
            rpcd = kv["rpcd"].orEmpty(),
            module = when (kv["module"]) {
                "on" -> ModuleState.ON
                "off" -> ModuleState.OFF
                "removing" -> ModuleState.REMOVING
                "pending" -> ModuleState.PENDING
                else -> ModuleState.NONE
            },
            bootLog = kv["bootlog"].orEmpty(),
            loaded = (kv["loaded"]?.toIntOrNull() ?: 0) > 0,
        )
    }

    fun turnOn(ctx: Context, backend: Backend, onLine: (String) -> Unit): Int =
        run(ctx, backend, "on.sh", listOf(dir(ctx).absolutePath), onLine).code

    fun moduleOn(ctx: Context, backend: Backend, onLine: (String) -> Unit): Int =
        run(ctx, backend, "module_on.sh", listOf(File(dir(ctx), MODULE_ZIP).absolutePath), onLine).code

    fun moduleOff(ctx: Context, backend: Backend, onLine: (String) -> Unit): Int =
        run(ctx, backend, "module_off.sh", onLine = onLine).code

    fun tool(ctx: Context, backend: Backend, name: String): Result =
        run(ctx, backend, "tool.sh", listOf(dir(ctx).absolutePath, name))

    fun probe(ctx: Context, backend: Backend, what: String): Result =
        run(ctx, backend, "probe.sh", listOf(what))

    /** Values from npu_check lines like "  ARCH_VER   rc=0 value=35957 (0x8c75)". */
    fun parseCaps(out: String): Map<String, Long> {
        val re = Regex("""^\s*([A-Z0-9_]+)\s+rc=0 value=(\d+)""")
        return out.lines().mapNotNull { l -> re.find(l)?.let { it.groupValues[1] to it.groupValues[2].toLong() } }.toMap()
    }
}
