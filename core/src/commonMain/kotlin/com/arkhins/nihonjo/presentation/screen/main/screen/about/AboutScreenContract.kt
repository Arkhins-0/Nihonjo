package com.arkhins.nihonjo.presentation.screen.main.screen.about

interface AboutScreenContract {

    interface ViewModel {
        fun reportUrlClick(url: String)
    }

}

const val NihonjoGithubLink = "https://github.com/Arkhins-0/Nihonjo"
const val NihonjoCreditsLink = "https://nihonjo.arkhins.com/credits/"