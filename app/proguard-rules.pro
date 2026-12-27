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
