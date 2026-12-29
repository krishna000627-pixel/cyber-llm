package com.cyberllm.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyberllm.chat.ui.ChatViewModel
import com.cyberllm.chat.ui.MainScreen
import com.cyberllm.chat.ui.theme.CyberLlmTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ChatViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            CyberLlmTheme(
                themeId = state.settings.themeEnum,
                darkModeOption = state.settings.darkModeEnum,
            ) {
                MainScreen(viewModel = vm)
            }
        }
    }
}
