# El código es público: los nombres se dejan para que un cierre se pueda leer.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
# Samba: smbj elige cifrados por nombre y mbassador llama a métodos anotados.
-keep class com.hierynomus.** { *; }
-keep class net.engio.mbassy.** { *; }
-keepclassmembers class * { @net.engio.mbassy.listener.Handler *; }
-keep class org.bouncycastle.jcajce.provider.digest.** { *; }
-keep class org.bouncycastle.jcajce.provider.symmetric.** { *; }
-keep class org.bouncycastle.jce.provider.BouncyCastleProvider { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.el.**
-dontwarn org.ietf.jgss.**
-dontwarn org.slf4j.**
-dontwarn javax.security.auth.**
-dontwarn javax.naming.**

# Filament llama a sus clases desde código nativo.
-keep class com.google.android.filament.** { *; }
