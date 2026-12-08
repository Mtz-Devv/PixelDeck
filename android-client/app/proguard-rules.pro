-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class dev.pixeldeck.client.model.**$$serializer { *; }
-keepclassmembers class dev.pixeldeck.client.model.** {
    *** Companion;
}
-keep,includedescriptorclasses class dev.pixeldeck.client.data.**$$serializer { *; }
-keepclassmembers class dev.pixeldeck.client.data.** {
    *** Companion;
}

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
