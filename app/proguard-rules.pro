# Keep app data models and UI state safe while letting R8 fully optimize Compose & AndroidX
-keep class com.classical.clone.data.** { *; }
-keep class com.classical.clone.ClassicalRoute** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Suppress benign warnings from optional transitive references
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
