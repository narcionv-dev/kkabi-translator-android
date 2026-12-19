package com.kkabi.translator.domain.model

/** 내장 '자주 쓰는 말' 한 줄과 5개 외국어의 검수된 고정 번역. */
data class BuiltInPhrase(
    val key: String,
    val korean: String,
    val translations: Map<AppLanguage, String>,
)

/**
 * 앱 설치 시 기본으로 제공하는 자주 쓰는 말 15개.
 *
 * [Muse] 의견 반영: 기본 15개는 번역 엔진을 거치지 않고 검수된 고정 문장으로 보여 주어
 * 오프라인·모델 미설치 상태에서도 바로 말할 수 있게 한다.
 */
object BuiltInPhrases {

    val all: List<BuiltInPhrase> = listOf(
        BuiltInPhrase(
            key = "hello",
            korean = "안녕하세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "こんにちは",
                AppLanguage.RUSSIAN to "Здравствуйте",
                AppLanguage.SPANISH to "Hola",
                AppLanguage.ITALIAN to "Buongiorno",
                AppLanguage.CHINESE to "你好",
            ),
        ),
        BuiltInPhrase(
            key = "thank_you",
            korean = "감사합니다",
            translations = mapOf(
                AppLanguage.JAPANESE to "ありがとうございます",
                AppLanguage.RUSSIAN to "Спасибо",
                AppLanguage.SPANISH to "Gracias",
                AppLanguage.ITALIAN to "Grazie",
                AppLanguage.CHINESE to "谢谢",
            ),
        ),
        BuiltInPhrase(
            key = "wait_a_moment",
            korean = "잠시만 기다려 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "少々お待ちください",
                AppLanguage.RUSSIAN to "Пожалуйста, подождите немного",
                AppLanguage.SPANISH to "Espere un momento, por favor",
                AppLanguage.ITALIAN to "Aspetti un momento, per favore",
                AppLanguage.CHINESE to "请稍等一下",
            ),
        ),
        BuiltInPhrase(
            key = "speak_slowly",
            korean = "천천히 말씀해 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "ゆっくり話してください",
                AppLanguage.RUSSIAN to "Говорите, пожалуйста, медленнее",
                AppLanguage.SPANISH to "Hable más despacio, por favor",
                AppLanguage.ITALIAN to "Parli più lentamente, per favore",
                AppLanguage.CHINESE to "请说慢一点",
            ),
        ),
        BuiltInPhrase(
            key = "say_again",
            korean = "다시 말씀해 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "もう一度言ってください",
                AppLanguage.RUSSIAN to "Повторите, пожалуйста, ещё раз",
                AppLanguage.SPANISH to "Dígalo otra vez, por favor",
                AppLanguage.ITALIAN to "Me lo ripeta, per favore",
                AppLanguage.CHINESE to "请再说一遍",
            ),
        ),
        BuiltInPhrase(
            key = "do_not_understand",
            korean = "잘 모르겠습니다",
            translations = mapOf(
                AppLanguage.JAPANESE to "よくわかりません",
                AppLanguage.RUSSIAN to "Я не понимаю",
                AppLanguage.SPANISH to "No entiendo bien",
                AppLanguage.ITALIAN to "Non capisco bene",
                AppLanguage.CHINESE to "我不太明白",
            ),
        ),
        BuiltInPhrase(
            key = "how_much",
            korean = "얼마인가요?",
            translations = mapOf(
                AppLanguage.JAPANESE to "いくらですか？",
                AppLanguage.RUSSIAN to "Сколько это стоит?",
                AppLanguage.SPANISH to "¿Cuánto cuesta?",
                AppLanguage.ITALIAN to "Quanto costa?",
                AppLanguage.CHINESE to "多少钱？",
            ),
        ),
        BuiltInPhrase(
            key = "what_is_this",
            korean = "이것은 무엇인가요?",
            translations = mapOf(
                AppLanguage.JAPANESE to "これは何ですか？",
                AppLanguage.RUSSIAN to "Что это?",
                AppLanguage.SPANISH to "¿Qué es esto?",
                AppLanguage.ITALIAN to "Che cos'è questo?",
                AppLanguage.CHINESE to "这是什么？",
            ),
        ),
        BuiltInPhrase(
            key = "where_is_toilet",
            korean = "화장실이 어디인가요?",
            translations = mapOf(
                AppLanguage.JAPANESE to "トイレはどこですか？",
                AppLanguage.RUSSIAN to "Где находится туалет?",
                AppLanguage.SPANISH to "¿Dónde está el baño?",
                AppLanguage.ITALIAN to "Dov'è il bagno?",
                AppLanguage.CHINESE to "洗手间在哪里？",
            ),
        ),
        BuiltInPhrase(
            key = "help_me",
            korean = "도와주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "助けてください",
                AppLanguage.RUSSIAN to "Помогите, пожалуйста",
                AppLanguage.SPANISH to "Ayúdeme, por favor",
                AppLanguage.ITALIAN to "Mi aiuti, per favore",
                AppLanguage.CHINESE to "请帮帮我",
            ),
        ),
        BuiltInPhrase(
            key = "it_is_okay",
            korean = "괜찮습니다",
            translations = mapOf(
                AppLanguage.JAPANESE to "大丈夫です",
                AppLanguage.RUSSIAN to "Всё в порядке",
                AppLanguage.SPANISH to "Está bien",
                AppLanguage.ITALIAN to "Va bene",
                AppLanguage.CHINESE to "没关系",
            ),
        ),
        BuiltInPhrase(
            key = "wait_a_bit",
            korean = "잠시 기다려 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "ちょっと待ってください",
                AppLanguage.RUSSIAN to "Подождите, пожалуйста",
                AppLanguage.SPANISH to "Espere un momento",
                AppLanguage.ITALIAN to "Aspetti un attimo",
                AppLanguage.CHINESE to "请等一下",
            ),
        ),
        BuiltInPhrase(
            key = "show_photo",
            korean = "사진을 보여 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "写真を見せてください",
                AppLanguage.RUSSIAN to "Покажите, пожалуйста, фото",
                AppLanguage.SPANISH to "Muéstreme la foto, por favor",
                AppLanguage.ITALIAN to "Mi mostri la foto, per favore",
                AppLanguage.CHINESE to "请给我看照片",
            ),
        ),
        BuiltInPhrase(
            key = "come_here",
            korean = "여기로 와 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "こちらへ来てください",
                AppLanguage.RUSSIAN to "Подойдите сюда, пожалуйста",
                AppLanguage.SPANISH to "Venga aquí, por favor",
                AppLanguage.ITALIAN to "Venga qui, per favore",
                AppLanguage.CHINESE to "请到这里来",
            ),
        ),
        BuiltInPhrase(
            key = "once_more",
            korean = "다시 한번 말씀해 주세요",
            translations = mapOf(
                AppLanguage.JAPANESE to "もう一度お願いします",
                AppLanguage.RUSSIAN to "Скажите ещё раз, пожалуйста",
                AppLanguage.SPANISH to "Repítalo una vez más, por favor",
                AppLanguage.ITALIAN to "Me lo ripeta ancora una volta, per favore",
                AppLanguage.CHINESE to "请再说一次",
            ),
        ),
    )

    private val byKey: Map<String, BuiltInPhrase> = all.associateBy { it.key }

    fun translation(key: String, language: AppLanguage): String? = byKey[key]?.translations?.get(language)
}
