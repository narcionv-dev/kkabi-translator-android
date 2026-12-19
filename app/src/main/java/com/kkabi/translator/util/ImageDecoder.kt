package com.kkabi.translator.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * 촬영한 사진 파일을 OCR용 Bitmap으로 읽는다.
 *
 * · 긴 변이 [maxDimension]을 넘으면 표본 추출(inSampleSize)로 줄여 메모리 사용을 묶는다.
 * · 원본 사진 파일은 호출자가 바로 지운다(사진을 기기에 남기지 않음).
 */
fun decodeSampledBitmap(file: java.io.File, maxDimension: Int = 2048): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    var longest = maxOf(bounds.outWidth, bounds.outHeight)
    while (longest / 2 >= maxDimension) {
        sampleSize *= 2
        longest /= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return try {
        BitmapFactory.decodeFile(file.absolutePath, options)
    } catch (e: OutOfMemoryError) {
        null
    }
}
