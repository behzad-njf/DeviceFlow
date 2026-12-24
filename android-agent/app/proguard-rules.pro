# Project-specific R8 rules.
# Manifest components (activities, services, receivers) are kept by AAPT rules.
# The code uses org.json only, with no reflection or Gson.

# Keep line numbers and source file name for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep metadata that libraries and the Kotlin runtime can read.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# WorkManager creates the worker by class name.
-keep class ir.behzaaad.deviceflow.agent.service.KeepAliveWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
