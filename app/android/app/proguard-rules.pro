# Flutter 引擎与入口类由 Flutter Gradle 插件及 AAPT 自动保留；此处只补本应用显式引用的类与第三方告警
-keep class com.kermond.ebook2tts.MainActivity { *; }
-keep class com.kermond.ebook2tts.EngineBridgePlugin { *; }

-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
