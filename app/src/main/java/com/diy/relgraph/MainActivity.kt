package com.diy.relgraph

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.diy.relgraph.ui.nav.AppNav
import com.diy.relgraph.ui.theme.RelGraphTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RelGraphTheme {
                AppNav()
            }
        }
    }
}
