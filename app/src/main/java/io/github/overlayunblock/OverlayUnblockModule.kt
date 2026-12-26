package io.github.overlayunblock

import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import io.github.overlayunblock.hooks.AccessibilityHideHook
import io.github.overlayunblock.hooks.OverlayTouchHook
import io.github.overlayunblock.hooks.StealthHook
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.atomic.AtomicBoolean

class OverlayUnblockModule : XposedModule() {

    private val initialized = AtomicBoolean(false)

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        // تهيئة خفيفة فقط؛ ممنوع استدعاء attachFramework() أو لمس ClassLoader التطبيق هنا
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        // قاعدة أمان حديدية: عدم حقن عملية النظام لتجنب أي Bootloop
        if (param.packageName == "android") {
            detach()
            return
        }

        // منع الحقن المزدوج داخل نفس العملية
        if (!initialized.compareAndSet(false, true)) return

        // فتح الوصول للواجهات المخفية (@hide) مثل Settings$NameValueCache و privateFlags
        runCatching {
            HiddenApiBypass.addHiddenApiExemptions("L")
        }

        runCatching {
            OverlayTouchHook.install(this)
            AccessibilityHideHook.install(this)
            StealthHook.install(this)
        }.onFailure { err ->
            Log.e(TAG, "Hook setup error in ${param.packageName}", err)
        }
    }

    override fun onHotReloading(param: XposedModuleInterface.HotReloadingParam): Boolean {
        return true
    }

    private companion object {
        const val TAG = "OverlayUnblock"
    }
}
