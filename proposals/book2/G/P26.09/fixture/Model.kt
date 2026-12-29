package studio.script.model

import studio.kernel.AppId
import studio.kernel.AssetId

data class AppDef(val id: AppId, val key: String, val label: String, val icon: AssetId)
