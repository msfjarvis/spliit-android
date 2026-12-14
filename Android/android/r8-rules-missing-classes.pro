# Add missing-class suppression rules here when required by a dependency.

# androidx.window reaches OEM extension types that exist only on the device's own framework.
# The library probes for them reflectively, so their absence at compile/link time is expected.
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**
