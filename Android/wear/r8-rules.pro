# Keep Glance Wear widget annotations and subclasses under R8 Full Mode so
# GlanceWearWidgetManager can track and push updates via triggerUpdateAll().
-keepattributes RuntimeVisibleAnnotations
-keep @interface androidx.glance.wear.AssociateWithGlanceWearWidget { *; }
-keep @androidx.glance.wear.AssociateWithGlanceWearWidget class *
-keep class * extends androidx.glance.wear.GlanceWearWidget {
  <init>(...);
}
