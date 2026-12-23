# Anthropic SDK donosi sopstvena pravila (META-INF/proguard). Ovde su samo klase koje na Androidu ne postoje,
# a SDK i njegove biblioteke ih koriste opciono.
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn java.beans.**
-dontwarn org.joda.time.**

# Citljiv opis greske posle pada (imena klasa i brojevi redova).
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
