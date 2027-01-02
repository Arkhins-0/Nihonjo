package com.arkhins.nihonjo.presentation.screen.main.screen.feedback

import com.arkhins.nihonjo.presentation.common.editorial.StudyTint
import com.arkhins.nihonjo.presentation.common.editorial.BlockEyebrow
import com.arkhins.nihonjo.presentation.common.editorial.Figure
import com.arkhins.nihonjo.presentation.common.editorial.HeroBlock
import com.arkhins.nihonjo.presentation.common.editorial.block
import com.arkhins.nihonjo.presentation.common.editorial.plainCardColor
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.arkhins.nihonjo.presentation.common.editorial.EditorialBackBar
import com.arkhins.nihonjo.presentation.common.editorial.EditorialHeader
import com.arkhins.nihonjo.presentation.common.editorial.EditorialMargin
import com.arkhins.nihonjo.presentation.common.editorial.EditorialStartButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import com.arkhins.nihonjo.presentation.common.resources.string.FeedbackStrings
import com.arkhins.nihonjo.presentation.common.resources.string.resolveString
import com.arkhins.nihonjo.presentation.common.theme.extraColorScheme
import com.arkhins.nihonjo.presentation.common.theme.neutralButtonColors
import com.arkhins.nihonjo.presentation.common.theme.neutralColors

private const val MaxFeedbackMessageLength = 400

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackScreenUI(
    feedbackTopic: FeedbackTopic,
    feedbackState: State<FeedbackState>,
    errorFlow: Flow<String?>,
    navigateBack: () -> Unit,
    submitFeedback: (FeedbackScreenSubmitData) -> Unit
) {

    val strings = resolveString { feedback }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        errorFlow.collect {
            snackbarHostState.showSnackbar(
                message = strings.errorMessage(it),
                withDismissAction = true,
                duration = SnackbarDuration.Indefinite
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                EditorialBackBar(navigateBack)
                EditorialHeader(
                    title = strings.title,
                    glyph = "声",
                    eyebrow = "Ideas, problems, anything",
                    topPadding = 0.dp
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                snackbar = {
                    Snackbar(
                        snackbarData = it,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                }
            )
        }
    ) { paddingValues ->

        AnimatedContent(
            targetState = feedbackState.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it == FeedbackState.Completed }
        ) { feedbackState ->

            if (feedbackState == FeedbackState.Completed) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = 8.dp,
                        alignment = Alignment.CenterHorizontally
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = strings.successMessage)
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.extraColorScheme.success
                    )
                }
                LaunchedEffect(Unit) {
                    delay(2000)
                    navigateBack()
                }
                return@AnimatedContent
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .wrapContentWidth()
                    .widthIn(max = 640.dp)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                val topicString = strings.resolveTopicString(feedbackTopic)

                val message = rememberSaveable { mutableStateOf("") }
                val isMessageError = remember {
                    derivedStateOf { message.value.length > MaxFeedbackMessageLength }
                }

                // The topic and how much is written, as the block that opens the page.
                HeroBlock(
                    color = StudyTint.Grammar.block,
                    art = "声",
                    modifier = Modifier.padding(horizontal = EditorialMargin - 8.dp)
                ) {
                    BlockEyebrow(strings.topicTitle)
                    Text(
                        text = topicString,
                        fontSize = 26.sp,
                        lineHeight = 31.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = Color.White,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )
                    Figure(
                        value = "${message.value.length}/$MaxFeedbackMessageLength",
                        label = "letters written",
                        color = Color.White,
                        labelColor = Color.White.copy(alpha = 0.85f),
                        size = 26.sp
                    )
                }

                TextField(
                    value = message.value,
                    onValueChange = { message.value = it },
                    isError = isMessageError.value,
                    label = { Text(text = strings.messageLabel) },
                    supportingText = {
                        Text(
                            text = strings.messageSupportingText(
                                message.value.length,
                                MaxFeedbackMessageLength
                            )
                        )
                    },
                    colors = softFieldColors(),
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = EditorialMargin - 8.dp)
                )

                val sendButtonEnabled = message.value.isNotEmpty() &&
                        feedbackState != FeedbackState.Sending
                        && !isMessageError.value

                Box {
                    EditorialStartButton(
                        title = strings.button,
                        detail = if (sendButtonEnabled) "Read by the developer, not shared" else null,
                        onClick = {
                            submitFeedback(
                                FeedbackScreenSubmitData(topic = topicString, message = message.value)
                            )
                        },
                        enabled = sendButtonEnabled
                    )
                }

            }

        }

    }

}

/** Flat rounded fields with no underline, on a plain card fill, in the yellow of Feedback on the You tab. */
@Composable
private fun softFieldColors(): androidx.compose.material3.TextFieldColors {
    val fill = plainCardColor()
    return TextFieldDefaults.colors(
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        disabledContainerColor = fill,
        errorContainerColor = fill,
        focusedLabelColor = StudyTint.Grammar.color,
        cursorColor = StudyTint.Grammar.color,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        disabledTextColor = MaterialTheme.colorScheme.onSurface,
        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun FeedbackStrings.resolveTopicString(topic: FeedbackTopic) = when (topic) {
    FeedbackTopic.General -> topicGeneral
    is FeedbackTopic.Expression -> topicExpression(topic.id, topic.screen)
}
