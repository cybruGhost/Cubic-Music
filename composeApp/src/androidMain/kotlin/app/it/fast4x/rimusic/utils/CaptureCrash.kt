package app.it.fast4x.rimusic.utils

import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.time.LocalDateTime
import kotlin.system.exitProcess
import android.util.Log

class CaptureCrash(
    private val logPath: String,
    private val processName: String,
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        val fatalHeader = "FATAL EXCEPTION: ${thread.name}\nProcess: $processName, PID: ${android.os.Process.myPid()}"

        // Keep a copy in logcat as well as the private file. This handler terminates the process
        // itself, so AndroidRuntime would otherwise never print its usual fatal-exception block.
        runCatching {
            Log.e("AndroidRuntime", fatalHeader, throwable)
        }
        saveCrashLog(thread, throwable)

        android.os.Process.killProcess(android.os.Process.myPid())
        exitProcess(1)
    }

    private fun saveCrashLog(thread: Thread, throwable: Throwable) {
        try {
            val logFile = File(logPath, "Cubic-Music_crash_log.txt")
            logFile.parentFile?.mkdirs()

            FileWriter(logFile, true).use { writer ->
                writer.appendLine("${LocalDateTime.now()}: FATAL EXCEPTION: ${thread.name}")
                writer.appendLine("Process: $processName, PID: ${android.os.Process.myPid()}")
                val printWriter = PrintWriter(writer)
                throwable.printStackTrace(printWriter)
                printWriter.flush()
                writer.appendLine()
            }
        } catch (e: Exception) {
            Log.e("AndroidRuntime", "Could not persist Cubic's fatal exception log", e)
        }
    }
}
