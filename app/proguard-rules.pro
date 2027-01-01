# Retrofit and Gson model annotations are retained by their consumer rules.
-keepattributes Signature
-keepattributes *Annotation*
# Gson reads and writes these classes by field name.
-keep class com.zapps.store.data.** { *; }
