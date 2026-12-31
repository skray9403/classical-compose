# Keep app data models, Room entities/DAOs, and Media3 service safe while letting R8 fully optimize Compose & AndroidX
-keep class com.classical.clone.data.** { *; }
-keep class com.classical.clone.service.** { *; }
-keep class com.classical.clone.ClassicalRoute** { *; }
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# Room & Media3
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.media3.session.** { *; }

# NewPipeExtractor + Rhino JS player deciphering + nanojson/jsoup (from Laya)
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-keep class org.schabi.newpipe.** { *; }
-keep class com.grack.nanojson.** { *; }
-keep class org.jsoup.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# Suppress benign warnings from optional/JVM-only transitive references
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.mozilla.javascript.tools.**
-dontwarn java.beans.**
-dontwarn java.lang.management.**
-dontwarn javax.el.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
-dontwarn org.ietf.jgss.**
-dontwarn org.jspecify.annotations.**
