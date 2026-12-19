package picklab.backend.activity.application.mapper

internal val activityAssetKeyPattern = Regex("""^activity/([1-9][0-9]*)/(poster|form)/([0-9a-f-]{36}\.[a-z0-9]{1,5})$""")

fun isActivityAssetKey(value: String): Boolean = activityAssetKeyPattern.matches(value)

fun String?.toActivityAssetUrl(): String? =
    this?.let { if (isActivityAssetKey(it)) "/v1/activity-files/" + it.removePrefix("activity/") else it }
