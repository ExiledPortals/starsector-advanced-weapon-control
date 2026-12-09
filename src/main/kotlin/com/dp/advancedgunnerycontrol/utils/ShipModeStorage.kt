package com.dp.advancedgunnerycontrol.utils

import com.dp.advancedgunnerycontrol.settings.Settings

val ShipModeStorage: List<StorageBaseIntKey<List<String>>>
    get() = Settings.shipModeStorage
