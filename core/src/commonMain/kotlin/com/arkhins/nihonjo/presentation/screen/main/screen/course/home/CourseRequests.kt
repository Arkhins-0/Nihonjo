package com.arkhins.nihonjo.presentation.screen.main.screen.course.home

import kotlinx.coroutines.flow.MutableStateFlow

/** Asks of the course made from another tab (You): carried out when the Study tab next shows. */
enum class CourseRequest { ChangeSetup, Stop }

object CourseRequests {
    val pending = MutableStateFlow<CourseRequest?>(null)
}
