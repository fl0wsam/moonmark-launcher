# Keep custom launcher, wallpaper, keyboard services and receivers
-keep class dev.moonmark.launcher.service.** { *; }
-keep class dev.moonmark.launcher.wallpaper.** { *; }
-keep class dev.moonmark.launcher.keyboard.** { *; }
-keep class dev.moonmark.launcher.MoonmarkApplication { *; }
-keep class dev.moonmark.launcher.MoonmarkConfigBridgeActivity { *; }
-keep class dev.moonmark.launcher.PinShortcutActivity { *; }

# Keep enum names used by DataStore and JSON backup/restore
-keepclassmembers enum dev.moonmark.launcher.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
