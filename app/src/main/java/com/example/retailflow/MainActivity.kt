package com.example.retailflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.retailflow.ui.screens.RetailFlowApp
import com.example.retailflow.ui.theme.CanvasBackground
import com.example.retailflow.ui.theme.RetailFlowTheme
import com.example.retailflow.ui.viewmodel.RetailFlowViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RetailFlowTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = CanvasBackground
                ) {
                    val vm: RetailFlowViewModel = viewModel()
                    RetailFlowApp(viewModel = vm)
                }
            }
        }
    }
}
