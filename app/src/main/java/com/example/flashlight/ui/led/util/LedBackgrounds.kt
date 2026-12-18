package com.example.flashlight.ui.led.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Ảnh nền cho bảng LED.
 *  - Ảnh có sẵn: đặt file vào app/src/main/assets/led_backgrounds/ (xuất từ section "background" trong Figma).
 *    Đọc bằng assets.list() nên THÊM/BỚT ảnh không phải sửa code, và chưa có ảnh nào thì app vẫn build được.
 *  - Ảnh người dùng chọn từ thư viện: copy vào bộ nhớ riêng của app (filesDir), vì quyền đọc ảnh
 *    mà Photo Picker cấp chỉ là tạm thời – mở lại app sau sẽ mất quyền.
 */
object LedBackgrounds {

    private const val ASSET_DIR = "led_backgrounds"
    private const val USER_DIR = "led_backgrounds"
    private const val ASSET_PREFIX = "asset:"
    private const val FILE_PREFIX = "file:"

    suspend fun list(context: Context): List<String> = withContext(Dispatchers.IO) {
        val assets = context.assets.list(ASSET_DIR).orEmpty().sorted().map { "$ASSET_PREFIX$ASSET_DIR/$it" }
        val user = File(context.filesDir, USER_DIR).listFiles().orEmpty()
            .sortedByDescending { it.lastModified() }
            .map { FILE_PREFIX + it.absolutePath }
        user + assets
    }

    /** Copy ảnh người dùng chọn vào filesDir, trả về đường dẫn để lưu vào cấu hình. */
    suspend fun import(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, USER_DIR).apply { mkdirs() }
            val target = File(dir, "user_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)!!.use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
            FILE_PREFIX + target.absolutePath
        }.getOrNull()
    }

    /**
     * Đọc ảnh và thu nhỏ vừa đủ chiều rộng cần hiển thị (inSampleSize) → không tốn RAM.
     * Ảnh 2000px mà chỉ hiện ô 86dp thì không cần đọc nguyên ảnh.
     */
    suspend fun decode(context: Context, path: String, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open(context, path).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetWidthPx) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            open(context, path).use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
    }

    private fun open(context: Context, path: String): InputStream = when {
        path.startsWith(ASSET_PREFIX) -> context.assets.open(path.removePrefix(ASSET_PREFIX))
        path.startsWith(FILE_PREFIX) -> File(path.removePrefix(FILE_PREFIX)).inputStream()
        else -> error("Unknown background path: $path")
    }
}
