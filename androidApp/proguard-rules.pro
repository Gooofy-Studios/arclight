# libsodium is called through JNA, which finds classes and methods by name at run time.
-dontwarn java.awt.**
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
