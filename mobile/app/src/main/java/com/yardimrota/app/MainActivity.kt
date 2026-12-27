package com.yardimrota.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yardimrota.app.ui.Navigasyon
import com.yardimrota.app.ui.tema.YardimRotaTema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YardimRotaTema {
                Navigasyon()
            }
        }
    }
}
