package com.muding.android.service

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.IBinder
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume

enum class ShizukuStatus {
    GRANTED,
    NEED_PERMISSION,
    NOT_RUNNING
}

sealed interface ShizukuCaptureResult {
    data class Success(val bitmap: Bitmap) : ShizukuCaptureResult
    data object Unavailable : ShizukuCaptureResult
    data class Failed(val message: String) : ShizukuCaptureResult
}

/**
 * Shizuku 极客截屏控制器：负责检测状态、申请授权、按需绑定 UserService 并解码 raw/PNG 截屏流。
 */
object ShizukuScreenshotController {

    private const val REQUEST_CODE_SHIZUKU_PERMISSION = 3001
    private const val BIND_TIMEOUT_MS = 3_500L
    private const val PIXEL_FORMAT_RGBA_8888 = 1
    private const val PIXEL_FORMAT_RGBX_8888 = 2

    private val _statusFlow = MutableStateFlow(ShizukuStatus.NOT_RUNNING)
    val statusFlow: StateFlow<ShizukuStatus> = _statusFlow.asStateFlow()

    @Volatile
    private var listenersRegistered = false

    @Volatile
    private var boundService: IShizukuCaptureService? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        boundService = null
        _statusFlow.value = ShizukuStatus.NOT_RUNNING
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU_PERMISSION) {
                _statusFlow.value = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    ShizukuStatus.GRANTED
                } else {
                    refreshStatus()
                }
            }
        }

    fun ensureListenersRegistered() {
        if (listenersRegistered) {
            refreshStatus()
            return
        }
        synchronized(this) {
            if (!listenersRegistered) {
                runCatching {
                    Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                    Shizuku.addBinderDeadListener(binderDeadListener)
                    Shizuku.addRequestPermissionResultListener(permissionResultListener)
                    listenersRegistered = true
                }
            }
        }
        refreshStatus()
    }

    fun refreshStatus(): ShizukuStatus {
        val status = runCatching {
            if (!Shizuku.pingBinder()) {
                ShizukuStatus.NOT_RUNNING
            } else if (Shizuku.isPreV11()) {
                ShizukuStatus.NOT_RUNNING
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                ShizukuStatus.GRANTED
            } else {
                ShizukuStatus.NEED_PERMISSION
            }
        }.getOrDefault(ShizukuStatus.NOT_RUNNING)
        _statusFlow.value = status
        return status
    }

    fun isReady(): Boolean = refreshStatus() == ShizukuStatus.GRANTED

    fun requestPermission(): Boolean {
        ensureListenersRegistered()
        if (refreshStatus() != ShizukuStatus.NEED_PERMISSION) {
            return false
        }
        return runCatching {
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU_PERMISSION)
            true
        }.getOrDefault(false)
    }

    suspend fun captureScreen(context: Context): ShizukuCaptureResult = withContext(Dispatchers.IO) {
        if (!isReady()) {
            return@withContext ShizukuCaptureResult.Unavailable
        }
        val service = getOrBindService(context)
            ?: return@withContext ShizukuCaptureResult.Failed("Shizuku 截屏服务连接超时")

        // 优先使用 raw 像素流（~100ms 极速出图），不兼容时自动回退 PNG
        val rawAttempt = runCatching {
            val fd = service.captureScreen(false) ?: return@runCatching null
            val bytes = readAllBytes(fd)
            decodeScreencapRaw(bytes)
        }.getOrNull()
        if (rawAttempt != null) {
            return@withContext ShizukuCaptureResult.Success(rawAttempt)
        }

        val pngAttempt = runCatching {
            val fd = service.captureScreen(true) ?: return@runCatching null
            val bytes = readAllBytes(fd)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
        if (pngAttempt != null) {
            return@withContext ShizukuCaptureResult.Success(pngAttempt)
        }

        // 若服务连接已失效，清掉缓存方便下次重连
        boundService = null
        ShizukuCaptureResult.Failed("Shizuku 截屏未能读取画面")
    }

    private suspend fun getOrBindService(context: Context): IShizukuCaptureService? {
        val cached = boundService
        if (cached != null && cached.asBinder().isBinderAlive) {
            return cached
        }
        boundService = null
        val userServiceArgs = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuCaptureUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_capture")
            .debuggable(false)
            .version(1)

        return withTimeoutOrNull(BIND_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        val service = IShizukuCaptureService.Stub.asInterface(binder)
                        boundService = service
                        if (continuation.isActive) {
                            continuation.resume(service)
                        }
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        boundService = null
                    }
                }
                try {
                    Shizuku.bindUserService(userServiceArgs, connection)
                } catch (_: Exception) {
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        }
    }

    private fun readAllBytes(pfd: ParcelFileDescriptor): ByteArray {
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
            val output = ByteArrayOutputStream(256 * 1024)
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }
    }

    /**
     * 解析 `screencap` 无参输出的原始像素流（兼容 Android 11~16 的 12 字节与 16 字节头部）。
     */
    internal fun decodeScreencapRaw(bytes: ByteArray): Bitmap? {
        val header = parseScreencapRawHeader(bytes) ?: return null
        val bitmap = Bitmap.createBitmap(header.width, header.height, Bitmap.Config.ARGB_8888)
        val pixelBuffer = ByteBuffer.wrap(bytes, header.headerBytes, header.pixelBytes)
        bitmap.copyPixelsFromBuffer(pixelBuffer)
        return bitmap
    }

    internal data class ScreencapRawHeader(
        val width: Int,
        val height: Int,
        val format: Int,
        val headerBytes: Int,
        val pixelBytes: Int
    )

    internal fun parseScreencapRawHeader(bytes: ByteArray): ScreencapRawHeader? {
        if (bytes.size < 16) return null
        val headerBuf = ByteBuffer.wrap(bytes, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        val width = headerBuf.int
        val height = headerBuf.int
        val format = headerBuf.int
        if (width <= 0 || height <= 0 || width > 16384 || height > 16384) {
            return null
        }
        if (format != PIXEL_FORMAT_RGBA_8888 && format != PIXEL_FORMAT_RGBX_8888) {
            return null
        }
        val expectedPixelsLong = width.toLong() * height.toLong() * 4L
        if (expectedPixelsLong <= 0L || expectedPixelsLong > Int.MAX_VALUE) {
            return null
        }
        val expectedPixels = expectedPixelsLong.toInt()
        val headerBytes = bytes.size - expectedPixels
        if (headerBytes != 12 && headerBytes != 16) {
            return null
        }
        return ScreencapRawHeader(
            width = width,
            height = height,
            format = format,
            headerBytes = headerBytes,
            pixelBytes = expectedPixels
        )
    }
}
