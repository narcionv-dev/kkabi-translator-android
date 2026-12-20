package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection

/**
 * 메인 화면 세로 배치의 고정 규격.
 *
 * 사용자 실기기 피드백(2026-12-20)으로 조작부를 슬림하게 줄이고 두 번역 창(위 상대방 · 아래 내가 보는 창)을
 * 최대한 크게 쓰도록 바꾼 값을 한 곳에 모아 두고 단위 테스트로 지킨다.
 * 같은 날 후속 피드백(양방향 말하기)으로 상단 상대방 창 안에 180° 회전된 상대 언어 말하기 버튼을 더한다.
 */
internal object MainLayoutSpec {

    /** 이 높이 미만이면 세로 스크롤 컴팩트 배치를 쓴다. */
    const val COMPACT_HEIGHT_THRESHOLD_DP = 620

    /** 가운데 말하기 버튼 높이(작게). 터치 타깃 최소 48dp 이상을 유지한다. */
    const val MIC_BUTTON_HEIGHT_DP = 54
    const val MIC_BUTTON_MIN_TOUCH_DP = 48

    /** 상단 상대방 창 안의 180° 회전 말하기 버튼 높이(컴팩트, 터치 최소 48dp 유지). */
    const val PARTNER_MIC_BUTTON_HEIGHT_DP = 48
    const val PARTNER_MIC_BUTTON_MIN_TOUCH_DP = 48

    /** 번역 창에서 버튼(다시 듣기·상대방 말하기)이 가리지 않게 비워 두는 위·아래 여백. */
    const val PANEL_BUTTON_RESERVED_DP = 48

    /** 한 줄 `자동 | 수동` 세그먼트 토글 높이. */
    const val MODE_TOGGLE_HEIGHT_DP = 54

    /** 하단 액션 바(3버튼) 높이. */
    const val ACTION_BAR_BUTTON_HEIGHT_DP = 48

    /** 컴팩트(스크롤) 모드에서 각 번역 창의 고정 높이. */
    const val COMPACT_PANEL_HEIGHT_DP = 150

    /** 하단 액션 바 3버튼 — `자주 쓰는 말`은 빼고 `텍스트 입력`을 넣는다. */
    val ACTION_BAR_LABELS: List<String> = listOf("카메라", "기록", "텍스트 입력")

    /** 가운데 한 줄 토글의 두 항목(2줄 설명문 없음). */
    val MODE_LABELS: List<String> = listOf("자동", "수동")

    /** 메인 화면에서 없앤 버튼 라벨(자주 쓰는 말 화면 자체는 유지). */
    const val REMOVED_MAIN_ACTION = "자주 쓰는 말"

    /** 상단 상대방 창 안의 180° 회전 버튼 문구. 상대가 누르면 그 언어로 바로 인식한다. */
    fun partnerMicLabel(partner: AppLanguage, listening: Boolean): String =
        if (listening) "■ 중지" else "🎤 ${partner.nativeName} 말하기"

    /**
     * 가운데 `🎤 말하기` 버튼 문구.
     * 자동 모드에서는 `🎤 말하기`, 수동 모드에서는 선택한 방향의 말할 언어를 바로 보여 준다.
     * [listening]은 듣는 중 또는 연속 대화(자동 턴 교대) 진행 중을 뜻하며, 그동안에는 `■ 중지`로 표시한다.
     */
    fun centerMicLabel(
        mode: InputMode,
        direction: TranslationDirection,
        partner: AppLanguage,
        listening: Boolean,
    ): String = when {
        listening -> "■ 중지"
        mode != InputMode.MANUAL -> "🎤 말하기"
        direction == TranslationDirection.KOREAN_TO_PARTNER -> "🎤 한국어"
        else -> "🎤 ${partner.nativeName}"
    }
}
