# MangaDost R8 rules.
# Coil, OkHttp and org.json are the only reflection-sensitive libraries the app uses.

-keepattributes *Annotation*, InnerClasses, Signature, Exceptions, EnclosingMethod

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-dontwarn coil.**


# kotatsu-parsers + jsoup (release minify)
-keep class org.koitharu.kotatsu.parsers.** { *; }
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
-dontwarn org.koitharu.kotatsu.parsers.**
-dontwarn org.json.**
