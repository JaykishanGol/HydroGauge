package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screen.AcRemoteScreen
import com.example.ui.theme.CromaAcTheme
import com.example.ui.viewmodel.AcRemoteViewModel
import com.example.widget.AcWidgetRefreshWorker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AcWidgetRefreshWorker.schedulePeriodicSync(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        setContent {
            CromaAcTheme {
                val acViewModel: AcRemoteViewModel = viewModel()
                AcRemoteScreen(viewModel = acViewModel)
            }
        }
    }
}
