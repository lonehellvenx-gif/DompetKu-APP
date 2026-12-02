# Keep WebView JavascriptInterface bridge methods intact under R8
-keepattributes *Annotation*
-keepclassmembers class com.dompetku.app.MainActivity$AndroidBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep domain, security, reminder, export, and backup classes
-keep class com.dompetku.app.domain.** { *; }
-keep class com.dompetku.app.security.** { *; }
-keep class com.dompetku.app.reminder.** { *; }
-keep class com.dompetku.app.export.** { *; }
-keep class com.dompetku.app.backup.** { *; }

# Keep BroadcastReceivers declared in AndroidManifest
-keep public class com.dompetku.app.reminder.ReminderReceiver
-keep public class com.dompetku.app.reminder.BootAndTimeChangeReceiver

# Google Play Services Auth / Identity
-keep class com.google.android.gms.auth.api.identity.** { *; }
-keep class com.google.android.gms.auth.GoogleAuthUtil { *; }
-keep class com.google.android.gms.auth.UserRecoverableAuthException { *; }
-dontwarn com.google.android.gms.**
