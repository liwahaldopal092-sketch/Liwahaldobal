# 1V1 CLUB Release / R8 ProGuard Rules

# Preserve Firestore POJOs and serialization reflection
-keepclassmembers class com.example.data.remote.** {
    <fields>;
    <init>();
    public *;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations

# Preserve Room entities and TypeConverters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Preserve WebRTC native JNI bindings
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Preserve Google Credential Manager & Identity classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
