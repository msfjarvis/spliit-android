# Add application-specific R8 rules here.

# ML Kit discovers its registrars by the class names recorded in its bundled metadata, then
# instantiates them reflectively. Renaming or stripping them breaks scanning with a warning
# rather than a crash, so the names and no-arg constructors have to survive minification.
-keep class com.google.mlkit.** { *; }
