package com.arkhins.nihonjo

object PlatformFeature {

    var supported: Boolean = true
        private set

    fun disableSupport() {
        supported = false
    }

}