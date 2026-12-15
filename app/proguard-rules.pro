-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault
-keep class app.clienty.vpn.data.model.** { *; }
-keepclassmembers class app.clienty.vpn.data.model.** { *; }
-keep,includedescriptorclasses class app.clienty.vpn.data.model.**$$serializer { *; }
-keepclassmembers class app.clienty.vpn.data.model.**$Companion {
    kotlinx.serialization.KSerializer serializer();
}
-keep class libv2ray.** { *; }
-keep class go.** { *; }
-keep class org.amnezia.awg.GoBackend { *; }
-dontwarn kotlinx.serialization.**
