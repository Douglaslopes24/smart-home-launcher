# kotlinx.serialization já embarca regras próprias; estas garantem os modelos persistidos.
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class br.smarthome.launcher.model.**$$serializer { *; }
-keepclassmembers class br.smarthome.launcher.model.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class br.smarthome.launcher.ha.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
