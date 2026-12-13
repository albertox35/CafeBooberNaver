# BRouter: el motor carga el modelo del perfil por reflexión (---model:btools.router.KinematicModel)
-keep class btools.** { *; }
-dontwarn btools.**
# VTM / Mapsforge: JNI + temas por reflexión
-keep class org.oscim.** { *; }
-dontwarn org.oscim.**
-keep class com.caverock.androidsvg.** { *; }
-dontwarn org.slf4j.**
-dontwarn java.awt.**
-dontwarn javax.**
