package dev.ywjang.subnote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.ywjang.subnote.ui.SubNoteNavHost
import dev.ywjang.subnote.ui.theme.SubNoteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SubNoteTheme {
                SubNoteNavHost()
            }
        }
    }
}
