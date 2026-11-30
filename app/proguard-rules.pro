# Hilt, Room (later), Compose and Coil ship consumer rules. Add keeps here only when R8 breaks something.
-keepattributes *Annotation*, Signature, InnerClasses
-dontwarn org.jspecify.annotations.**
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
-dontwarn com.google.mlkit.**
