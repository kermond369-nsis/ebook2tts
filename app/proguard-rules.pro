# 保留 Android 四大组件入口类，其余业务与 media3 冗余代码由 R8 全量裁剪优化
-keep class com.kermond.ebook2tts.MainActivity { *; }
-keep class com.kermond.ebook2tts.ui.DiagnosticsActivity { *; }
-keep class com.kermond.ebook2tts.ui.DisclaimerActivity { *; }
-keep class com.kermond.ebook2tts.engine.EngineApp { *; }
-keep class com.kermond.ebook2tts.engine.LocalTextToSpeechService { *; }
-keep class com.kermond.ebook2tts.engine.SystemTtsBackend { *; }
-keep class com.kermond.ebook2tts.engine.CheckTtsDataActivity { *; }
-keep class com.kermond.ebook2tts.engine.GetSampleTextActivity { *; }
-keep class com.kermond.ebook2tts.engine.InstallTtsDataActivity { *; }

# media3-common 引入的编译期注解与 Guava 可选类警告抑制
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.**
-dontwarn org.checkerframework.**
-dontwarn com.google.j2objc.**
-dontwarn org.codehaus.mojo.**
