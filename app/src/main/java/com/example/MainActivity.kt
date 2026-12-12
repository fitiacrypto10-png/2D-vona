package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ai.configureAppCheck
import com.example.ui.StudioScreen
import com.example.ui.theme.KineCutStudioTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase operations
    configureAppCheck(this, intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#121418")),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#121418")),
    )
    setContent {
      KineCutStudioTheme {
        StudioScreen()
      }
    }
  }
}
