package io.github.overlayunblock.hooks

import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule

object OverlayTouchHook {

    // MotionEvent.FLAG_WINDOW_IS_OBSCURED (0x1) | FLAG_WINDOW_IS_PARTIALLY_OBSCURED (0x2) | FLAG_IS_ACCESSIBILITY_EVENT (0x800)
    private const val MOTION_STRIP_MASK = 0x1 or 0x2 or 0x800

    // WindowManager.LayoutParams.PRIVATE_FLAG_HIDE_NON_SYSTEM_OVERLAY_WINDOWS (@hide)
    private const val PRIVATE_FLAG_HIDE_OVERLAY = 0x00080000

    fun install(module: XposedModule) {
        hookWindowOverlayAndSecure(module)
        hookViewTouchFiltering(module)
        hookMotionEventFlags(module)
    }

    private fun hookWindowOverlayAndSecure(module: XposedModule) {
        // 1. منع Android 12+ من إخفاء أزرار الأوتو كلكر العائمة فوق التطبيق
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val m = Window::class.java.getDeclaredMethod("setHideOverlayWindows", Boolean::class.javaPrimitiveType)
                module.hook(m)
                    .setPriority(XposedInterface.PRIORITY_HIGHEST)
                    .intercept { chain ->
                        val args = chain.args.toTypedArray()
                        args[0] = false
                        chain.proceed(args)
                    }
            }
        }

        // 2. إزالة FLAG_SECURE من Window.setFlags و addFlags لتمكين الأوتو كلكر البصري
        runCatching {
            val setFlags = Window::class.java.getDeclaredMethod(
                "setFlags",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            module.hook(setFlags).intercept { chain ->
                val args = chain.args.toTypedArray()
                val flags = args[0] as Int
                val mask = args[1] as Int
                args[0] = flags and WindowManager.LayoutParams.FLAG_SECURE.inv()
                args[1] = mask and WindowManager.LayoutParams.FLAG_SECURE.inv()
                chain.proceed(args)
            }
        }

        runCatching {
            val addFlags = Window::class.java.getDeclaredMethod("addFlags", Int::class.javaPrimitiveType)
            module.hook(addFlags).intercept { chain ->
                val args = chain.args.toTypedArray()
                val flags = args[0] as Int
                args[0] = flags and WindowManager.LayoutParams.FLAG_SECURE.inv()
                chain.proceed(args)
            }
        }

        // 3. تطهير LayoutParams عند تمريرها عبر Window.setAttributes
        runCatching {
            val privateFlagsField = runCatching {
                WindowManager.LayoutParams::class.java.getDeclaredField("privateFlags").apply {
                    isAccessible = true
                }
            }.getOrNull()

            val setAttrs = Window::class.java.getDeclaredMethod(
                "setAttributes",
                WindowManager.LayoutParams::class.java
            )
            module.hook(setAttrs).intercept { chain ->
                val lp = chain.args.firstOrNull() as? WindowManager.LayoutParams
                if (lp != null) {
                    lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_SECURE.inv()
                    privateFlagsField?.let { field ->
                        runCatching {
                            val current = field.getInt(lp)
                            if ((current and PRIVATE_FLAG_HIDE_OVERLAY) != 0) {
                                field.setInt(lp, current and PRIVATE_FLAG_HIDE_OVERLAY.inv())
                            }
                        }
                    }
                }
                chain.proceed()
            }
        }
    }

    private fun hookViewTouchFiltering(module: XposedModule) {
        // 4. منع إسقاط اللمسات عندما تكون نافذة الأوتو كلكر فوق التطبيق (Tapjacking protection)
        runCatching {
            val setFilter = View::class.java.getDeclaredMethod(
                "setFilterTouchesWhenObscured",
                Boolean::class.javaPrimitiveType
            )
            module.hook(setFilter).intercept { chain ->
                val args = chain.args.toTypedArray()
                args[0] = false
                chain.proceed(args)
            }
        }

        runCatching {
            val getFilter = View::class.java.getDeclaredMethod("getFilterTouchesWhenObscured")
            module.hook(getFilter).intercept { false }
        }

        runCatching {
            val onFilter = View::class.java.getDeclaredMethod(
                "onFilterTouchEventForSecurity",
                MotionEvent::class.java
            )
            module.hook(onFilter)
                .setPriority(XposedInterface.PRIORITY_HIGHEST)
                .intercept { true }
        }
    }

    private fun hookMotionEventFlags(module: XposedModule) {
        // 5. تطهير رايات MotionEvent الجذرية حتى يرى التطبيق كل نقرة كأنها لمسة مباشرة غير مغطاة
        runCatching {
            val getFlags = MotionEvent::class.java.getDeclaredMethod("getFlags")
            module.hook(getFlags).intercept { chain ->
                val rawFlags = (chain.proceed() as? Int) ?: 0
                rawFlags and MOTION_STRIP_MASK.inv()
            }
        }
    }
}
