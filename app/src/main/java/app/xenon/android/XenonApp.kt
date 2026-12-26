package app.xenon.android

import android.app.Application
import android.graphics.Bitmap
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache

class XenonApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader {
        val lowMem = BuildConfig.LOW_MEMORY_MODE
        val memFraction = BuildConfig.COIL_MEM_PERCENT / 100.0
        val diskBytes = BuildConfig.COIL_DISK_MB.toLong() * 1024L * 1024L

        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memFraction)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_cache"))
                    .maxSizeBytes(diskBytes)
                    .build()
            }
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .bitmapConfig(if (lowMem) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .allowRgb565(lowMem)
            .crossfade(!lowMem)
            .build()
    }
}
