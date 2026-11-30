# kotlinx.serialization ships its own consumer rules; keep our models' generated serializers explicitly too
# (settings and roll notes).
-keep,includedescriptorclasses class app.obtura.**$$serializer { *; }
-keepclassmembers class app.obtura.** {
    *** Companion;
}
-keepclasseswithmembers class app.obtura.** {
    kotlinx.serialization.KSerializer serializer(...);
}
