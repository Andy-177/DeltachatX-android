# native methods
-keep class com.b44t.messenger.** { * ; }

# Keep metadata needed by the JSON parser
-keep class chat.delta.rpc.** { * ; }
-keepattributes *Annotation*,EnclosingMethod,Signature
-keepnames class com.fasterxml.jackson.** { *; }

# bug with video recoder
-keep class com.coremedia.iso.** { *; }

# unused SealedData constructor needed by JsonUtils
-keep class org.thoughtcrime.securesms.crypto.KeyStoreHelper* { *; }

-dontwarn com.google.firebase.analytics.connector.AnalyticsConnector

# Keep WebRTC classes
-keep class org.webrtc.** { *; }
-keepclassmembers class org.webrtc.** { *; }
-keepattributes InnerClasses

# Keep LuaJ plugin engine classes (referenced via reflection / Class.forName,
# e.g. org.luaj.vm2.lib.Bit32Lib$Bit32LibV, otherwise stripped by R8)
-keep class org.luaj.vm2.** { *; }
-dontwarn org.luaj.**

# DeltaX classes are reached from Lua by reflective method-name lookup:
# CoerceJavaToLua.coerce(page) makes page:title(...) call Class.getMethod("title") at runtime.
# R8 would otherwise rename or strip Java-only-unreferenced methods such as DeltaXPage.title(),
# causing "attempt to call nil" in plugin pages. Keeping the whole package also preserves
# CoreRpcBridge$JsonNodeResultType, whose generic signature Jackson needs for rpc() results.
-keep class org.thoughtcrime.securesms.deltax.** { *; }


# WorkManager-related rules
-keep class * extends androidx.room.RoomDatabase { *; }
