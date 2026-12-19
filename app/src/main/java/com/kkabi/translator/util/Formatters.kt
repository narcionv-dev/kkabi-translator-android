package com.kkabi.translator.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 대화 기록에 보여 줄 날짜/시간: "2026-12-19 23:10" */
fun formatTimestamp(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA).format(Date(epochMillis))
