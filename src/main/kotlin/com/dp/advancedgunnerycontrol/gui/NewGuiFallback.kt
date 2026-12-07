package com.dp.advancedgunnerycontrol.gui

import com.dp.advancedgunnerycontrol.settings.Settings
import com.fs.starfarer.api.Global

private const val FALLBACK_MESSAGE = "Gunnery UI failed to load. Using the old one."

object NewGuiFallback {
    private var failed = false

    val isActive: Boolean get() = Settings.useWeaponGroupsGui() && GameCompatibilityCheck.isNewUiSupported && !failed

    fun <T : Any> guarded(where: String, block: () -> T): T? {
        return try {
            block()
        } catch (error: LinkageError) {
            fail(where, error)
            null
        } catch (exception: RuntimeException) {
            fail(where, exception)
            null
        }
    }

    private val brokenFeatures = mutableSetOf<String>()

    /**
     * Runs a part of the new UI that the rest can do without, such as the ship preview. If it fails, it is logged once
     * and switched off for the session, while the rest of the new UI keeps working.
     */
    fun <T : Any> optional(feature: String, block: () -> T?): T? {
        if (feature in brokenFeatures) return null
        return try {
            block()
        } catch (error: LinkageError) {
            disable(feature, error)
            null
        } catch (exception: RuntimeException) {
            disable(feature, exception)
            null
        }
    }

    private fun disable(feature: String, cause: Throwable) {
        brokenFeatures.add(feature)
        Global.getLogger(NewGuiFallback::class.java).error("The gunnery UI's $feature failed and is switched off.", cause)
    }

    private fun fail(where: String, cause: Throwable) {
        if (failed) return
        failed = true
        Global.getLogger(NewGuiFallback::class.java).error("The new gunnery UI failed in $where. Using the old UI.", cause)
        Global.getSector()?.campaignUI?.addMessage(FALLBACK_MESSAGE)
    }
}
