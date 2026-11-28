# Android launcher resources

Copy the contents of this folder into `app/src/main/res/` while preserving folder names.

The resources include adaptive launcher icons for Android 8.0+ (`mipmap-anydpi-v26`),
a monochrome layer for supported themed icons, and density-specific legacy PNGs.
The app module manifest should reference `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`.
The foreground artwork is kept inside the adaptive icon safe area.
