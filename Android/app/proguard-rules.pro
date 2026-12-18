# kotlinx.serialization: keep generated serializers for the model classes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.spapinwar.parity.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.spapinwar.parity.** {
    kotlinx.serialization.KSerializer serializer(...);
}
