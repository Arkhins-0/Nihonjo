package com.arkhins.nihonjo.presentation.screen.main

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.lifecycle.lifecycleScope
import com.arkhins.nihonjo.core.update.AppUpdates
import com.arkhins.nihonjo.presentation.NihonjoActivity
import com.arkhins.nihonjo.updater.UpdateController
import com.arkhins.nihonjo.updater.UpdateDialog

class MainActivity : NihonjoActivity() {

    private lateinit var updateController: UpdateController

    override fun onCreate(savedInstanceState: Bundle?) {
        updateController = UpdateController(this, lifecycleScope)
        // Long press on the app icon in You checks through this.
        AppUpdates.checker = updateController
        super.onCreate(savedInstanceState)
        updateController.check()
    }

    override fun onDestroy() {
        if (AppUpdates.checker === updateController) AppUpdates.checker = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        updateController.onResume()
    }

    @Composable
    override fun AppOverlay() {
        UpdateDialog(updateController)
    }

}
