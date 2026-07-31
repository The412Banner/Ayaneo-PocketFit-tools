package com.the412banner.pocketfit.core

import android.content.Context
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import java.io.File

/**
 * Reproduces the konkr root scripts (sunflower2333 / kancy.life, mirrored by The412Banner)
 * as in-app flows, driven through [PrivilegeRunner].
 *
 * Difference from the shell scripts: this app does NOT auto-reboot. The patched image is
 * flashed, then the UI asks the user to reboot deliberately so they can read the log first.
 */
object RootFlow {

    /** Payload source, mirroring konkr-root.sh / -alt.sh / -offline.sh. */
    enum class Source(val label: String) {
        OFFLINE("Offline – bundled payload (no internet)"),
        MIRROR("GitHub mirror (The412Banner)"),
        ORIGINAL("Original source (kancy.life)"),
    }

    const val MIRROR_URL =
        "https://github.com/The412Banner/Ayaneo-PocketFit-tools/releases/download/Root-payload/magisk29.tgz"
    const val ORIGINAL_URL = "https://kancy.life/2025/11/04/APS_OKEY_ROOT/magisk29.tgz"

    /** Back up boot_a/boot_b AND init_boot_a/init_boot_b to /sdcard/bootbackup. */
    private fun backupScript(): String = """
        SLOT=${'$'}(getprop ro.boot.slot_suffix)
        echo "[*] Active boot slot: ${'$'}{SLOT:-(none)}"
        DIR=/sdcard/bootbackup
        mkdir -p "${'$'}DIR"
        TS=${'$'}(date +%F-%H%M%S)
        for P in boot_a boot_b init_boot_a init_boot_b; do
            SRC=/dev/block/by-name/${'$'}P
            if [ -e "${'$'}SRC" ]; then
                echo "[*] Backing up ${'$'}P ..."
                dd if="${'$'}SRC" of="${'$'}DIR/${'$'}P-backup-${'$'}TS.img"
            fi
        done
        echo "[*] Backups saved to ${'$'}DIR"
        ls -la "${'$'}DIR"
        echo DONE
    """.trimIndent()

    /**
     * Root install. Faithful to konkr-root-offline.sh but parameterized:
     *  $1 = local payload path (empty if downloading)
     *  $2 = download URL       (empty if using local payload)
     */
    private fun rootScript(): String = """
        PAYLOAD="${'$'}1"
        DL_URL="${'$'}2"
        SLOT=${'$'}(getprop ro.boot.slot_suffix)
        echo "[*] Active boot slot: ${'$'}{SLOT:-(none)}"

        echo "[*] Creating temp dir..."
        mkdir -p /dev/roottmp/

        if [ -n "${'$'}PAYLOAD" ]; then
            echo "[*] Using local payload: ${'$'}PAYLOAD"
            cp "${'$'}PAYLOAD" /dev/roottmp/magisk.tar.gz || { echo "FAILED: copy payload"; exit 1; }
        else
            echo "[*] Downloading payload: ${'$'}DL_URL"
            curl -L "${'$'}DL_URL" -o /dev/roottmp/magisk.tar.gz || { echo "FAILED: download"; exit 1; }
        fi

        echo "[*] Extracting payload..."
        tar -xvzf /dev/roottmp/magisk.tar.gz -C /dev/roottmp/ || { echo "FAILED: extract"; exit 1; }
        chmod +x -R /dev/roottmp/
        MAGISKDIR=/dev/roottmp/magisk

        echo "[*] Backing up current init_boot${'$'}{SLOT} for Magisk restore..."
        gzip -k -c /dev/block/by-name/init_boot${'$'}{SLOT} > /dev/roottmp/boot.img.gz
        SHA1=${'$'}(cat ${'$'}(${'$'}MAGISKDIR/magisk --path)/.magisk/config 2>/dev/null | grep SHA1 | cut -d '=' -f 2)
        BK=/data/magisk_backup_${'$'}{SHA1}
        mkdir -p "${'$'}BK"
        mv /dev/roottmp/boot.img.gz "${'$'}BK/boot.img.gz"
        chmod -R 755 "${'$'}BK"
        chown -R root:root "${'$'}BK"

        echo "[*] Patching boot image (magiskboot)..."
        cd "${'$'}MAGISKDIR" && sh "${'$'}MAGISKDIR/boot_patch.sh" /dev/block/by-name/init_boot${'$'}{SLOT} \
            || { echo "FAILED: boot_patch"; exit 1; }

        if [ ! -f "${'$'}MAGISKDIR/new-boot.img" ]; then
            echo "FAILED: patched image not produced"; exit 1
        fi

        echo "[*] Flashing patched init_boot${'$'}{SLOT}..."
        dd if="${'$'}MAGISKDIR/new-boot.img" of=/dev/block/by-name/init_boot${'$'}{SLOT} \
            || { echo "FAILED: flash"; exit 1; }

        echo "[*] Cleaning up..."
        rm -rf /dev/roottmp/
        echo "DONE"
    """.trimIndent()

    fun runBackup(ctx: Context, backend: Backend, onLine: (String) -> Unit): Int {
        val script = AssetTools.writeScript(ctx, "backup_boot.sh", backupScript())
        return PrivilegeRunner.streamScript(backend, script.absolutePath, onLine = onLine)
    }

    fun runRoot(
        ctx: Context,
        backend: Backend,
        source: Source,
        onLine: (String) -> Unit,
    ): Int {
        val script = AssetTools.writeScript(ctx, "root_install.sh", rootScript())
        val args: List<String> = when (source) {
            Source.OFFLINE -> {
                onLine("[*] Extracting bundled magisk29.tgz...")
                val payload: File = AssetTools.extract(ctx, Bundled.MAGISK_PAYLOAD)
                listOf(payload.absolutePath, "")
            }
            Source.MIRROR -> listOf("", MIRROR_URL)
            Source.ORIGINAL -> listOf("", ORIGINAL_URL)
        }
        return PrivilegeRunner.streamScript(backend, script.absolutePath, args, onLine)
    }

    fun reboot(backend: Backend): PrivilegeRunner.ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("reboot"))

    // --- Magisk modules ---

    private fun moduleScript(): String = """
        MOD="${'$'}1"
        echo "[*] Flashing module: ${'$'}MOD"
        magisk --install-module "${'$'}MOD" || { echo "FAILED: magisk --install-module"; exit 1; }
        echo "[*] Module installed. Reboot to apply."
        echo DONE
    """.trimIndent()

    /** Flash a bundled Magisk module zip via `magisk --install-module`. */
    fun runModuleInstall(ctx: Context, backend: Backend, assetName: String, onLine: (String) -> Unit): Int {
        onLine("[*] Extracting $assetName ...")
        val zip = AssetTools.extract(ctx, assetName)
        val script = AssetTools.writeScript(ctx, "install_module.sh", moduleScript())
        return PrivilegeRunner.streamScript(backend, script.absolutePath, listOf(zip.absolutePath), onLine)
    }

    /** Copy a bundled asset to /sdcard/Download via root (for manual flashing). */
    fun exportToDownloads(ctx: Context, backend: Backend, assetName: String, onLine: (String) -> Unit): Int {
        val f = AssetTools.extract(ctx, assetName)
        val dest = "/sdcard/Download/$assetName"
        val r = PrivilegeRunner.runPrivileged(backend, listOf("cp", f.absolutePath, dest))
        onLine(if (r.ok) "[*] Saved to $dest" else "FAILED: ${r.output.trim()}")
        return if (r.ok) 0 else 1
    }
}
