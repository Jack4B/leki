# Reguły R8/ProGuard dla Asystenta leków (release / obok)

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Most WebView dla modułu Cykl (CyklScreen.kt -> LekiHost): bez tego R8 usunąłby metody wywoływane z JS
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Widżet i komponenty aplikacji (dodatkowe zabezpieczenie obok reguł AAPT2 z manifestu)
-keep class pl.asystent.leki.widget.** { *; }

# ML Kit Text Recognition (używa refleksji i komponentów GMS)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.auto.value.**

# kotlinx.serialization (używamy ręcznego API JsonObject/buildJsonObject; zachowaj bezpiecznie w razie refleksji wewnętrznej)
-dontwarn kotlinx.serialization.**

# Coroutines / AndroidX
-dontwarn kotlinx.coroutines.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
