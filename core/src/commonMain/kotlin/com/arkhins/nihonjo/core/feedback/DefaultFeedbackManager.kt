package com.arkhins.nihonjo.core.feedback

import com.arkhins.nihonjo.core.FeedbackApiData
import com.arkhins.nihonjo.core.NetworkApi

class DefaultFeedbackManager(
    private val userDataProvider: FeedbackUserDataProvider,
    private val networkApi: NetworkApi
) : FeedbackManager {

    override suspend fun sendFeedback(data: FeedbackRequestData): Result<Unit> {
        return networkApi.postFeedback(
            FeedbackApiData(
                topic = data.topic,
                message = data.message,
                userData = userDataProvider.provide()
            )
        )
    }
}
