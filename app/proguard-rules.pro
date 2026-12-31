# Keep app data models, Room entities/DAOs, and Media3 service safe while letting R8 fully optimize Compose & AndroidX
-keep class com.classical.clone.data.** { *; }
-keep class com.classical.clone.service.** { *; }
-keep class com.classical.clone.ClassicalRoute** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room & Media3
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.media3.session.** { *; }

# Suppress benign warnings from optional transitive references
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
