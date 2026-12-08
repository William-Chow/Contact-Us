# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# No blanket keep on the app's own classes: Play flagged it ("optimize your app with R8"), and
# nothing here is reached by reflection except what the libraries' consumer rules already keep
# (Room, WorkManager, Glance, UMP, the Ads SDK) and what the manifest names (AAPT keeps those).
# The backup file is written and read with org.json by hand, so no field names need keeping.

# R8 full mode with play-services-ads stripped WorkManager's generated database constructor
# (WorkDatabase_Impl) and the app crashed at launch (seen in Ansuran). Room instantiates every
# generated *_Impl reflectively, so keep their no-argument constructors, ours included.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Keep line numbers for readable Play Console crash reports; the mapping file is uploaded with
# the bundle.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
