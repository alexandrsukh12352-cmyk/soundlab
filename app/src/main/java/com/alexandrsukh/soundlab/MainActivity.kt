package com.alexandrsukh.soundlab

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.alexandrsukh.soundlab.ui.AppViewModel
import com.alexandrsukh.soundlab.ui.SoundLabApp

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        setContent {
            SoundLabApp(vm)
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            vm.refreshSystemEqEnabledFromStore()
        } catch (_: Throwable) {
        }
    }
}
