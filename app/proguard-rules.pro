# youtubedl-android uses Jackson reflection on its mapper classes and
# loads resources/natives by name.
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn java.beans.**
-dontwarn org.w3c.dom.bootstrap.DOMImplementationRegistry

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers @kotlinx.serialization.Serializable class app.yoinks.android.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# youtubedl-android unzips its Python/FFmpeg packages with Apache Commons Compress,
# which instantiates ZIP extra-field classes reflectively (ExtraFieldUtils).
# Without this, release builds crash on first launch ("class ... is not a concrete class").
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-dontwarn org.apache.commons.compress.**
