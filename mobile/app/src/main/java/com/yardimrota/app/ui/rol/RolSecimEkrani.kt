package com.yardimrota.app.ui.rol

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yardimrota.app.ui.tema.YardimRotaTema

@Composable
fun RolSecimEkrani(sahaSecildi: () -> Unit, soforSecildi: () -> Unit) {
    Scaffold { ic ->
        Column(
            modifier = Modifier.fillMaxSize().padding(ic).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("YardımRota", style = MaterialTheme.typography.headlineLarge)
            Text("Rolünüzü seçin", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(32.dp))
            Button(onClick = sahaSecildi, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Saha görevlisi")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = soforSecildi, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Şoför")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RolSecimOnizleme() {
    YardimRotaTema { RolSecimEkrani({}, {}) }
}
