# 릴리스(R8) 축소·난독화 규칙
#
# release 빌드는 isMinifyEnabled/isShrinkResources가 기본 켜짐이다(app/build.gradle.kts).
# 끄고 빌드해야 할 일이 생기면: ./gradlew assembleRelease -PkkabiReleaseMinify=false

# ---------------------------------------------------------------- 앱 코드
-keep class com.kkabi.translator.** { *; }
-keep interface com.kkabi.translator.** { *; }

# ---------------------------------------------------------------- Android 컴포넌트
-keepnames class * extends android.app.Activity
-keepnames class * extends android.app.Application
-keepnames class * extends android.app.Service
-keepnames class * extends android.content.BroadcastReceiver
-keepnames class * extends android.content.ContentProvider

-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ---------------------------------------------------------------- Kotlin
-keepclassmembers class kotlin.Metadata { public <methods>; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,Exceptions,SourceFile,LineNumberTable

# ---------------------------------------------------------------- Room
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# ---------------------------------------------------------------- ML Kit
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.mlkit.**
