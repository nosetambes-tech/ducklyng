package com.ducklyng.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ducklyng.chat.ui.DucklyngApp
import com.ducklyng.chat.ui.DucklyngTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DucklyngTheme {
                DucklyngApp(viewModel)
            }
        }
    }
}
