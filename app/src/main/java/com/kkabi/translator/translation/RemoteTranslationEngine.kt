package com.kkabi.translator.translation

/**
 * 향후 외부 번역 API를 연결할 때 구현하는 확장 계약(2순위).
 *
 * 기본 앱은 [MlKitTranslationEngine]만 사용하며 외부로 아무것도 보내지 않는다.
 * 외부 엔진을 끼우려면 아래를 반드시 지킨다.
 *
 * 1. 사용자 동의 없이 자동으로 외부 서버에 텍스트를 보내지 않는다.
 * 2. 첫 사용 전에 [consentNotice]를 화면에 보여 주고 동의를 받는다.
 * 3. 어떤 API인지([serviceName]), 어떤 데이터가([dataSentDescription]) 전송되는지 안내한다.
 * 4. API 키는 코드에 넣지 않고 local.properties·BuildConfig 또는 서버 프록시로 주입한다.
 */
interface RemoteTranslationEngine : TranslationEngine {

    /** 화면에 밝히는 서비스 이름. */
    val serviceName: String

    /** 외부로 보내는 데이터 설명(예: "입력한 번역 텍스트"). */
    val dataSentDescription: String

    /** 사용자에게 보여 줄 동의 안내 문구. */
    val consentNotice: String
        get() = "외부 번역 서비스를 사용합니다. 입력한 텍스트가 외부 서버로 전송될 수 있습니다."
}
