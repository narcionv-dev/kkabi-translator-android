package com.kkabi.translator.speech

/**
 * TTS 엔진 객체의 생성·초기화·해제 순서를 관리하는 순수 상태 기계.
 *
 * · [release]로 해제된 뒤에도 다음 [onCreateRequested]가 새 generation을 발급해 다시 만들 수 있다.
 *   (Activity가 최근 앱에서 파괴된 채 프로세스가 살아 있어도 다음 화면 진입·발화 때 재초기화)
 * · 해제 직전에 만들어진 TTS의 `onInit` 콜백이 늦게 도착해도 generation이 달라 무시한다.
 * · 초기화 실패(status != SUCCESS) 뒤에는 다시 만들 수 있는 상태로 돌아간다.
 */
internal class TtsLifecycle {

    enum class Phase {
        /** 아직 만들지 않았거나 해제됨 — 다음 요청 때 새로 만들어야 한다. */
        UNINITIALIZED,

        /** TextToSpeech 생성 후 onInit 콜백을 기다리는 중. */
        INITIALIZING,

        /** 초기화 완료 — speak 가능. */
        READY,
    }

    var phase: Phase = Phase.UNINITIALIZED
        private set

    private var generation = 0

    /** 지금 generation. 테스트·디버그용. */
    val currentGeneration: Int get() = generation

    /** 초기화 완료(발화 가능) 상태인지. */
    val isUsable: Boolean get() = phase == Phase.READY

    /**
     * 새 TextToSpeech를 만들어야 하면 새 generation을 돌려주고 [Phase.INITIALIZING]으로 바꾼다.
     * 이미 만들었거나 초기화 진행 중이면 null.
     */
    fun onCreateRequested(): Int? {
        if (phase == Phase.INITIALIZING || phase == Phase.READY) return null
        generation += 1
        phase = Phase.INITIALIZING
        return generation
    }

    /**
     * `onInit` 콜백을 반영한다.
     * 현재 진행 중인 초기화의 generation이 아니거나 이미 초기화 중이 아니면 false(무시).
     */
    fun onInitResult(generation: Int, success: Boolean): Boolean {
        if (generation != this.generation || phase != Phase.INITIALIZING) return false
        phase = if (success) Phase.READY else Phase.UNINITIALIZED
        return true
    }

    /** release — 진행 중이던 onInit 콜백을 무효화하고 다시 만들 수 있는 상태로 돌린다. */
    fun onReleased() {
        generation += 1
        phase = Phase.UNINITIALIZED
    }
}
