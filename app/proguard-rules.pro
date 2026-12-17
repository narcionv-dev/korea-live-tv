# 릴리스(R8) 축소·난독화 규칙 — 3단계
#
# release 빌드는 `isMinifyEnabled`/`isShrinkResources`가 기본 켜짐이다(app/build.gradle.kts).
# 이 앱은 리플렉션을 쓰지 않지만(직접 확인: Class.forName·getDeclared*/Gson/Moshi/Java 직렬화 0건),
# 난독화가 액티비티 복원·Compose 람다·Media3 내부를 건드리지 않도록 아래를 명시한다.
#
# 끄고 빌드해야 할 일이 생기면: ./gradlew assembleRelease -PkkabiReleaseMinify=false

# ---------------------------------------------------------------- 앱 코드
# 앱 코드는 작고(수십 KB), 이름이 바뀌면 스택 트레이스·deeplink·인텐트 복원이 읽기 어려워진다.
# 크기 이득은 라이브러리·리소스 축소에서 나오므로 앱 패키지는 그대로 보존한다.
-keep class com.kkabi.korealivetv.** { *; }
-keep interface com.kkabi.korealivetv.** { *; }

# ---------------------------------------------------------------- Android 컴포넌트
# 매니페스트에 선언한 컴포넌트·Application은 AGP가 자동으로 keep 하지만, 이름 변경 방지도 명시한다.
-keepnames class * extends android.app.Activity
-keepnames class * extends android.app.Application
-keepnames class * extends android.app.Service
-keepnames class * extends android.content.BroadcastReceiver
-keepnames class * extends android.content.ContentProvider

# 인텐트 엑스트라·Parcelable 등 프레임워크가 리플렉션으로 접근하는 멤버
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ---------------------------------------------------------------- Kotlin
-keepclassmembers class kotlin.Metadata { public <methods>; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,Exceptions,SourceFile,LineNumberTable

# ---------------------------------------------------------------- Media3 / ExoPlayer
# Media3 AAR이 자체 consumer 규칙을 포함하지만, HLS 재생·코덱 선택 경로가 이름/구조에 의존하는
# 공개 API는 남겨 둔다(라이브러리 자체 축소는 그대로 허용).
-keep class androidx.media3.exoplayer.** { public protected *; }
-keep class androidx.media3.extractor.** { public protected *; }
-keep class androidx.media3.common.** { public protected *; }
-dontwarn androidx.media3.**

# ExoPlayer가 선택적으로 참조하는 어노테이션·선택 의존성
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**

# ---------------------------------------------------------------- WebView
# JS 브리지(addJavascriptInterface)를 쓰지 않는다. WebView가 리플렉션으로 부르는 콜백만 남긴다.
-keepclassmembers class * extends android.webkit.WebViewClient { *; }
-keepclassmembers class * extends android.webkit.WebChromeClient { *; }

# ---------------------------------------------------------------- JSON
# org.json은 안드로이드 프레임워크 구현을 그대로 쓴다(리플렉션 없음). 단위 테스트용 org.json:json은
# 테스트 클래스패스에만 있어 릴리스 dex에 들어가지 않는다.
-keep class org.json.** { *; }
-dontwarn org.json.**

# ---------------------------------------------------------------- Compose
# Compose 런타임·UI는 자체 consumer 규칙을 포함한다. @Composable 람다의 합성 클래스 이름에 의존하는
# 부분(재구성 시그니처)이 있어, 합성 클래스·메타데이터를 이름 그대로 남긴다.
-keep class androidx.compose.runtime.** { *; }
-keepclassmembers class **$$Lambda$* { *; }
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations
