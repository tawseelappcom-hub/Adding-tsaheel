package io.github.overlayunblock.hooks

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ContentResolver
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import io.github.libxposed.api.XposedModule
import java.util.Collections

object AccessibilityHideHook {

    private const val KEY_ACCESSIBILITY_ENABLED = "accessibility_enabled"
    private const val KEY_ENABLED_SERVICES = "enabled_accessibility_services"

    fun install(module: XposedModule) {
        hookAccessibilityManager(module)
        hookSettingsChokePoint(module)
    }

    private fun hookAccessibilityManager(module: XposedModule) {
        val amClass = AccessibilityManager::class.java

        runCatching {
            module.hook(amClass.getDeclaredMethod("isEnabled")).intercept { false }
        }

        runCatching {
            module.hook(amClass.getDeclaredMethod("isTouchExplorationEnabled")).intercept { false }
        }

        runCatching {
            val m = amClass.getDeclaredMethod(
                "getEnabledAccessibilityServiceList",
                Int::class.javaPrimitiveType
            )
            module.hook(m).intercept {
                Collections.emptyList<AccessibilityServiceInfo>()
            }
        }

        runCatching {
            val m = amClass.getDeclaredMethod("getInstalledAccessibilityServiceList")
            module.hook(m).intercept {
                Collections.emptyList<AccessibilityServiceInfo>()
            }
        }
    }

    private fun hookSettingsChokePoint(module: XposedModule) {
        // نقطة الاختناق الجذرية في AOSP التي تمر بها جميع قراءات Settings.Secure
        runCatching {
            val cacheClass = Class.forName("android.provider.Settings\$NameValueCache")
            cacheClass.declaredMethods
                .filter { it.name == "getStringForUser" }
                .forEach { method ->
                    module.hook(method).intercept { chain ->
                        val key = chain.args.firstOrNull { it is String } as? String
                        when (key) {
                            KEY_ACCESSIBILITY_ENABLED -> return@intercept "0"
                            KEY_ENABLED_SERVICES -> return@intercept ""
                        }
                        chain.proceed()
                    }
                }
        }

        // طبقة احتياطية مباشرة على Settings.Secure في حال تعديل الروم لآلية الكاش
        runCatching {
            val getString = Settings.Secure::class.java.getDeclaredMethod(
                "getString",
                ContentResolver::class.java,
                String::class.java
            )
            module.hook(getString).intercept { chain ->
                when (chain.args.getOrNull(1) as? String) {
                    KEY_ACCESSIBILITY_ENABLED -> return@intercept "0"
                    KEY_ENABLED_SERVICES -> return@intercept ""
                }
                chain.proceed()
            }
        }
    }
}
