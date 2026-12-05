# Replix release rules, R8 full mode.
#
# Nothing in this app uses reflection, Gson or kotlinx.serialization: state is written and
# read by hand through org.json (part of the platform) and through the app's own helpers.
# So the only things that must survive shrinking are the classes Android itself looks up
# by name from the manifest, and their no-argument constructors.

# Activities, services and receivers named in AndroidManifest.xml: the system builds them
# from their class name, so keep the name and the constructor.
-keep class com.mybot.igreply.MainActivity { public <init>(); }
-keep class com.mybot.igreply.ReplyService { public <init>(); }
-keep class com.mybot.igreply.Boot { public <init>(); }
-keep class com.mybot.igreply.Read { public <init>(); }
-keep class com.mybot.igreply.BridgeService { public <init>(); }

# Anything else the manifest names (accessibility service, providers) is kept by the rules
# the Android Gradle plugin generates from the manifest itself; these cover the cases
# where R8 would still strip a constructor.
-keepclassmembers class * extends android.app.Activity { public <init>(...); }
-keepclassmembers class * extends android.app.Service { public <init>(...); }
-keepclassmembers class * extends android.content.BroadcastReceiver { public <init>(...); }
-keepclassmembers class * extends android.accessibilityservice.AccessibilityService { public <init>(...); }

# Compose reads some of its own state through annotations and generic signatures.
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod

# No logging ships in release: the calls stay in the bytecode but do nothing.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
    public static *** println(...);
}

# Keep the line numbers in crash reports readable, but hide the original file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
