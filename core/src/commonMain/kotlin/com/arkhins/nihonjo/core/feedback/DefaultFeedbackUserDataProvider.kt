package com.arkhins.nihonjo.core.feedback

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.arkhins.nihonjo.BuildConfig

class DefaultFeedbackUserDataProvider : FeedbackUserDataProvider {

    override suspend fun provide(): JsonObject {
        return JsonObject(
            mapOf("versionName" to JsonPrimitive(BuildConfig.versionName))
        )
    }

}