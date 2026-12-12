package com.mitmachim.organlearn

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    private val engine = ToneEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent { OrganApp(engine) }
    }

    override fun onDestroy() {
        engine.release()
        super.onDestroy()
    }
}
