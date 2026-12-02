# 1.0.10: behaviour must equal 1.0.9, only smaller. Same rules as the 1.0.9-r8test build the owner approved.
# Line numbers and annotations are kept so a crash report still reads.
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# The app's own classes are kept by name. The app is small next to the libraries, and this removes any
# chance that a name-based lookup inside a library loses a class it expects. Unused library code and the
# ~11k unused icon classes are still removed, which is where the size is.
-keep,allowoptimization class com.example.quranoffline.** { *; }

# AndroidX, Compose and DataStore ship their own consumer rules; these only silence optional bits.
-dontwarn kotlin.**
-dontwarn org.jetbrains.annotations.**
-dontwarn javax.annotation.**
