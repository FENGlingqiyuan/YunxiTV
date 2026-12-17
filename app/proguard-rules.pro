# Yunxi TV release rules. The JavaScript bridge is kept explicitly.
-keepclassmembers class com.yunxi.tv.web.YunxiWebBridge {
    @android.webkit.JavascriptInterface <methods>;
}
