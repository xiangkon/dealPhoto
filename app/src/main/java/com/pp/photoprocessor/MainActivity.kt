package com.pp.photoprocessor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.pp.photoprocessor.ui.navigation.PPNavHost
import com.pp.photoprocessor.ui.theme.PhotoProcessorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoProcessorTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PPNavHost()
                }
            }
        }
    }
}
