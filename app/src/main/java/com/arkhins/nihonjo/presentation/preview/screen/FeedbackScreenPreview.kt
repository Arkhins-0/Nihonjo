package com.arkhins.nihonjo.presentation.preview.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.flow.flow
import com.arkhins.nihonjo.presentation.common.theme.AppTheme
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackScreenUI
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackState
import com.arkhins.nihonjo.presentation.screen.main.screen.feedback.FeedbackTopic

@Composable
private fun BasePreview(
    feedbackState: FeedbackState,
    feedbackTopic: FeedbackTopic = FeedbackTopic.General
) {
    AppTheme {
        FeedbackScreenUI(
            feedbackTopic = feedbackTopic,
            feedbackState = rememberUpdatedState(feedbackState),
            errorFlow = flow { },
            navigateBack = {},
            submitFeedback = {}
        )
    }
}

@Preview
@Composable
private fun IdlePreview() {
    BasePreview(feedbackState = FeedbackState.Editing)
}

@Preview
@Composable
private fun CompletePreview() {
    BasePreview(feedbackState = FeedbackState.Completed)
}