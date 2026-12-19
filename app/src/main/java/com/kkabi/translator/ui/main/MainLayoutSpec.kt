package com.kkabi.translator.ui.main

/**
 * 메인 화면 세로 배치의 고정 규격.
 *
 * 사용자 실기기 피드백(2026-12-20)으로 조작부를 슬림하게 줄이고 두 번역 창(위 상대방 · 아래 내가 보는 창)을
 * 최대한 크게 쓰도록 바꾼 값을 한 곳에 모아 두고 단위 테스트로 지킨다.
 */
internal object MainLayoutSpec {

    /** 이 높이 미만이면 세로 스크롤 컴팩트 배치를 쓴다. */
    const val COMPACT_HEIGHT_THRESHOLD_DP = 620

    /** 가운데 말하기 버튼 높이(작게). 터치 타깃 최소 48dp 이상을 유지한다. */
    const val MIC_BUTTON_HEIGHT_DP = 54
    const val MIC_BUTTON_MIN_TOUCH_DP = 48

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
}
