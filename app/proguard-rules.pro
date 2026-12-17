# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.bandpilot.app.data.remote.**$$serializer { *; }
-keepclassmembers class com.bandpilot.app.data.remote.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.bandpilot.app.data.prompts.**$$serializer { *; }
-keepclassmembers class com.bandpilot.app.data.prompts.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.bandpilot.app.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.bandpilot.app.ui.navigation.** {
    *** Companion;
}

# Ktor / OkHttp
-dontwarn io.ktor.**
-dontwarn org.slf4j.**

# RevenueCat Purchases
-keep class com.revenuecat.purchases.** { *; }
-dontwarn com.revenuecat.purchases.**
