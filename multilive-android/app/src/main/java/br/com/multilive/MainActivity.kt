package br.com.multilive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF0B0E13)
private val Panel = Color(0xFF171D27)
private val Accent = Color(0xFF7C4DFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MultiLiveScreen() }
    }
}

@Composable
fun MultiLiveScreen() {
    var selected by remember { mutableStateOf("Twitch") }
    var streamKey by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Pronto para configurar") }
    val platforms = listOf("TikTok", "Facebook", "Kwai", "Kick", "Twitch", "RTMP personalizado")
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Panel)) {
        Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("MultiLive", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Transmita para vários destinos", color = Color.LightGray, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))
            Text("DESTINOS", color = Color(0xFFB7A5FF), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            platforms.forEach { platform ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Panel, MaterialTheme.shapes.medium).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected == platform, onClick = { selected = platform })
                    Text(platform, color = Color.White, modifier = Modifier.weight(1f))
                    Text("Não conectado", color = Color.Gray, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("CHAVE DE TRANSMISSÃO — $selected", color = Color(0xFFB7A5FF), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = streamKey, onValueChange = { streamKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Cole sua chave RTMP") }, singleLine = true)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { status = if (streamKey.isBlank()) "Insira a chave RTMP do destino selecionado." else "Configuração salva nesta tela. O envio ao vivo ainda não está implementado nesta versão." }, modifier = Modifier.fillMaxWidth()) {
                Text("Salvar configuração")
            }
            Spacer(Modifier.height(16.dp))
            Text(status, color = Color(0xFFFFD180))
            Spacer(Modifier.height(24.dp))
            Text("Versão inicial de interface", color = Color.Gray, fontSize = 12.sp)
            Text("Esta compilação valida a instalação e a interface. Captura de tela, áudio interno e transmissão simultânea ainda serão adicionados nas próximas versões.", color = Color.LightGray, fontSize = 13.sp)
        }
    }
}
