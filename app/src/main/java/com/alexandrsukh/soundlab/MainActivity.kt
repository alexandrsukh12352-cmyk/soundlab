package com.alexandrsukh.soundlab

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
        setContent {
            SoundLabApp(vm)
        }
    }
}
