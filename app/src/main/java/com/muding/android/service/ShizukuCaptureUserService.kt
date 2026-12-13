package com.muding.android.service

import android.os.ParcelFileDescriptor
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * 运行在 Shizuku shell 进程中的截屏 UserService。
 * 通过 ParcelFileDescriptor 管道直接流式回传截屏数据，不受 Binder 1MB 限制且无需落地临时文件。
 */
class ShizukuCaptureUserService : IShizukuCaptureService.Stub() {

    override fun captureScreen(usePng: Boolean): ParcelFileDescriptor? {
        return try {
            val pipe = ParcelFileDescriptor.createPipe()
            val readEnd = pipe[0]
            val writeEnd = pipe[1]
            thread(name = "muding-shizuku-screencap", isDaemon = true) {
                var process: Process? = null
                try {
                    val cmd = if (usePng) arrayOf("screencap", "-p") else arrayOf("screencap")
                    process = ProcessBuilder(*cmd).start()
                    ParcelFileDescriptor.AutoCloseOutputStream(writeEnd).use { output ->
                        process.inputStream.use { input ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                        output.flush()
                    }
                    process.waitFor()
                } catch (_: Exception) {
                    runCatching { writeEnd.close() }
                } finally {
                    process?.destroy()
                }
            }
            readEnd
        } catch (_: Exception) {
            null
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
