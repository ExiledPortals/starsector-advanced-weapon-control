package com.dp.advancedgunnerycontrol.utils

import com.dp.advancedgunnerycontrol.settings.Settings

// A getter, because settings reloads replace the storage list (its size follows maxLoadouts)
val ShipModeStorage: List<StorageBaseIntKey<List<String>>>
    get() = Settings.shipModeStorage
