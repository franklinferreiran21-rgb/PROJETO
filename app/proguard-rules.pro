# Keep useful debug information in crash reports without disabling obfuscation.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Android components declared in AndroidManifest.xml are kept automatically by
# the Android Gradle Plugin/R8. Do not add broad keep rules for the game or auth
# packages: their implementation should remain eligible for shrinking/obfuscation.
