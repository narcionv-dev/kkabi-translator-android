package com.kkabi.translator.ocr

import android.graphics.Bitmap
import com.kkabi.translator.domain.model.AppLanguage

/**
 * 사진 속 글자를 읽는 OCR 엔진 계약.
 *
 * 호출자는 [recognize]가 끝나자마자(성공·실패와 관계없이) 넘긴 Bitmap을 recycle 해야 한다.
 */
interface OcrEngine {
    fun isLanguageSupported(language: AppLanguage): Boolean

    suspend fun recognize(bitmap: Bitmap, language: AppLanguage): OcrResult
}
