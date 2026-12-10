# Reguły R8 dla wersji release.
# kotlinx.serialization – zachowanie serializerów klas DTO i kopii zapasowej
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keepclassmembers @kotlinx.serialization.Serializable class pl.portfel.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
# Retrofit – interfejsy API
-keep,allowobfuscation interface pl.portfel.data.remote.NbpApi
