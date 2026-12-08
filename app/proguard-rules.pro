# Methods called from the exam pages (window.QPXApp)
-keepclassmembers class com.qpsetter.exam.ExamActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.qpsetter.exam.AdminReceiver
