# Media3 / Hilt ship consumer rules; add app-specific rules here.

# WebView JS bridge used by the YouTube embedded player must survive R8.
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
