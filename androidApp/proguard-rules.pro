# R8 rules for the release build.
# Most libraries (Compose, Room, Koin, Ktor, Coil, kotlinx.serialization, Play Services)
# ship their own consumer rules; only app-specific needs go here.

# Keep line numbers in crash stack traces (deobfuscate with the generated mapping.txt).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: keep @Serializable classes' generated serializers (DTOs, Room JSON,
# navigation routes). The library's rules cover most cases; this is belt-and-braces for
# classes looked up via serializer<T>() / companion objects.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class com.example.teasteassement.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.example.teasteassement.** {
    kotlinx.serialization.KSerializer serializer(...);
}
