package io.github.overlayunblock.hooks

import io.github.libxposed.api.XposedModule

object StealthHook {

    private val blockedKeywords = arrayOf(
        "LSPHooker_",
        "io.github.libxposed",
        "de.robv.android.xposed",
        "io.github.overlayunblock"
    )

    fun install(module: XposedModule) {
        // تنظيف StackTrace لإخفاء إطارات الجسر المولّدة من محرك LSPlant
        runCatching {
            val getStackTrace = Throwable::class.java.getDeclaredMethod("getStackTrace")
            module.hook(getStackTrace).intercept { chain ->
                val original = chain.proceed() as? Array<*> ?: return@intercept chain.proceed()
                val filtered = original
                    .filterIsInstance<StackTraceElement>()
                    .filterNot { element ->
                        val cls = element.className
                        blockedKeywords.any { cls.contains(it, ignoreCase = false) }
                    }
                filtered.toTypedArray()
            }
        }
    }
}
