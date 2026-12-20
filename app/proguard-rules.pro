# Firestore maps documents manually (no reflection-based toObject), so no keep rules are needed for models.

# --- Crashlytics: readable release stack traces ---
# Keep line numbers and collapse file names to "SourceFile"; the Crashlytics
# Gradle plugin uploads the R8 mapping file so the console de-obfuscates them.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# Keep custom exception class names readable in non-fatal reports.
-keep public class * extends java.lang.Exception
# Crashlytics' own consumer rules ship with the SDK (no extra rules needed).
