package app.yoinks.android.downloader.engine

import java.io.File

/**
 * youtubedl-android stops the Python process on cancel but its child-process
 * cleanup relies on `pstree`, which Android does not ship. A merge in
 * progress would keep FFmpeg running. Our own processes are visible in /proc,
 * and every command for a task mentions that task's private work directory,
 * so we can find and stop exactly those processes.
 */
object ProcessReaper {

    fun killProcessesMentioning(marker: String): Int {
        val myPid = android.os.Process.myPid()
        var killed = 0
        File("/proc").listFiles()?.forEach { dir ->
            val pid = dir.name.toIntOrNull() ?: return@forEach
            if (pid == myPid) return@forEach
            val cmdline = try {
                File(dir, "cmdline").readBytes().toString(Charsets.UTF_8).replace('\u0000', ' ')
            } catch (_: Exception) {
                return@forEach
            }
            if (cmdline.contains(marker)) {
                android.os.Process.killProcess(pid)
                killed++
            }
        }
        return killed
    }
}
