# R8 rules for Mamad Craft Mobile.

# jsch (SSH/SFTP) uses reflection internally for algorithm negotiation.
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn org.ietf.jgss.**

# kotlinx.serialization: models persisted into DataStore as JSON.
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keepclassmembers class com.mamadcraft.mobile.** {
    *** Companion;
}
-keepclasseswithmembers class com.mamadcraft.mobile.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mamadcraft.mobile.**$$serializer { *; }

# Keep enum values referenced by serialization and UI switches.
-keepclassmembers enum com.mamadcraft.mobile.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
