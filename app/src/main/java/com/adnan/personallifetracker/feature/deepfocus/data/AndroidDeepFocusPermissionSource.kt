package com.adnan.personallifetracker.feature.deepfocus.data

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusAccessibilityStatus
import com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPermissionSource
import com.adnan.personallifetracker.feature.deepfocus.platform.DeepFocusAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the system's enabled-accessibility state for our own service. Both checks use public
 * APIs that require no permission: the AccessibilityManager service list first, with the
 * `ENABLED_ACCESSIBILITY_SERVICES` secure setting as an OEM fallback.
 */
@Singleton
class AndroidDeepFocusPermissionSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : DeepFocusPermissionSource {

    override fun accessibilityStatus(): DeepFocusAccessibilityStatus {
        val target = ComponentName(context, DeepFocusAccessibilityService::class.java)
        val targetFlat = target.flattenToString()
        val simpleName = DeepFocusAccessibilityService::class.java.simpleName

        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val listed = manager
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
            .any { info ->
                val id = info.id ?: return@any false
                id == targetFlat ||
                    (id.startsWith("${target.packageName}/") &&
                        id.substringAfter('/').substringAfterLast('.') == simpleName)
            }
        if (listed) return DeepFocusAccessibilityStatus.ENABLED

        val secure = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull()
        val secureMatches = secure
            ?.split(':')
            .orEmpty()
            .any { entry ->
                entry == targetFlat ||
                    entry.endsWith("/${DeepFocusAccessibilityService::class.java.name}")
            }
        return if (secureMatches) {
            DeepFocusAccessibilityStatus.ENABLED
        } else {
            DeepFocusAccessibilityStatus.DISABLED
        }
    }
}
