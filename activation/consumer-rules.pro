# Conscrypt ships pre-Lollipop socket adapters referencing private framework types.
# Neither adapter is used on API 30+. Keep the library's own JNI rules intact.
-dontwarn com.android.org.conscrypt.SSLParametersImpl
-dontwarn org.apache.harmony.xnet.provider.jsse.SSLParametersImpl
