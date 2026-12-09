package com.example.teasteassement

import androidx.compose.runtime.Composable
import com.example.teasteassement.core.designsystem.AppTheme
import com.example.teasteassement.navigation.AppNavHost

/** Root composable shared by Android (`MainActivity`) and iOS (`MainViewController`). */
@Composable
fun App() {
    AppTheme {
        AppNavHost()
    }
}
