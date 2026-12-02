# Reglas de R8/ProGuard para la compilación Release (minify + shrinkResources activos).
#
# Las librerías que usa la app aportan sus propias reglas "consumer" y no hace falta repetirlas:
#  - Moshi (adaptadores generados por KSP con @JsonClass), Retrofit, OkHttp, Room, WorkManager y DataStore.
# Lo único propio de la app es conservar los números de línea para poder leer los stack traces.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp detecta en tiempo de ejecución proveedores TLS opcionales que no se incluyen en Android.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
