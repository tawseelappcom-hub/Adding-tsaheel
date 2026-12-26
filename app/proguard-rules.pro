# قواعد libxposed API 102 الرسمية:
# تحافظ على فئة الدخول وتسمح بتعميتها وتحدّث java_init.list تلقائياً
-dontwarn io.github.libxposed.annotation.**
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep,allowoptimization,allowobfuscation public class * extends io.github.libxposed.api.XposedModule {
    public <init>();
}

# تجاهل تحذيرات واجهات أندرويد المخفية أثناء التجميع
-dontwarn sun.misc.Unsafe
-dontwarn dalvik.system.VMRuntime

# إزالة أي بقايا متبقية لـ Kotlin Intrinsics
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNullParameter(...);
    public static void checkNotNullExpressionValue(...);
    public static void checkExpressionValueIsNotNull(...);
    public static void checkParameterIsNotNull(...);
}

# حذف سجلات التصحيح في نسخة Release
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}

-repackageclasses 'a'
-allowaccessmodification
