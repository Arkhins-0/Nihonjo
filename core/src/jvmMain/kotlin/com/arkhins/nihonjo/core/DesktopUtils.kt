package com.arkhins.nihonjo.core

import java.io.File

fun getUserDataDirectory(): File {
    val osName = System.getProperty("os.name")
    val userDir = System.getProperty("user.home")
    return when {
        osName.contains("linux", true) -> {
            File("$userDir/.local/share/nihonjo/")
        }

        osName.contains("windows", true) -> {
            File("$userDir/AppData/Local/Nihonjo")
        }

        osName.contains("mac", true) -> {
            File("$userDir/Library/Nihonjo")
        }

        else -> File("NihonjoData/")
    }
}

fun getUserPreferencesFile(): File {
    return File(getUserDataDirectory(), "user.preferences_pb")
}