package com.dp.advancedgunnerycontrol.gui

import com.dp.advancedgunnerycontrol.i18n.Translation
import com.dp.advancedgunnerycontrol.settings.Settings
import com.fs.starfarer.api.Global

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
        Global.getSector()?.campaignUI?.addMessage(Translation.plainText("gui.newUiFailed"))
    }
}
