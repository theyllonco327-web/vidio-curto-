package br.com.multilive

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker

private val Background = Color(0xFF090B10)
private val SurfaceDark = Color(0xFF171B25)
private val Purple = Color(0xFF9B7BFF)
private val Muted = Color(0xFF9AA3B2)

data class DestinationConfig(val enabled: Boolean, val server: String, val key: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MultiLiveApp() }
    }
}

@Composable
private fun MultiLiveApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as Activity
    val statuses by StreamState.statuses.collectAsState()
    var configs by remember {
        mutableStateOf(Destinations.all.associate { d ->
            d.id to DestinationConfig(
                SecureStore.get(context, Destinations.key(d.id, "enabled"), "false") == "true",
                SecureStore.get(context, Destinations.key(d.id, "server"), d.defaultServer),
                SecureStore.get(context, Destinations.key(d.id, "key"))
            )
        })
    }
    var resolution by remember { mutableStateOf(SecureStore.get(context, "video.resolution", "720")) }
    var orientation by remember { mutableStateOf(SecureStore.get(context, "video.orientation", "portrait")) }
    var fps by remember { mutableStateOf(SecureStore.get(context, "video.fps", "30")) }
    var bitrate by remember { mutableFloatStateOf(SecureStore.get(context, "video.bitrate", "2500").toFloatOrNull() ?: 2500f) }
    var audioMode by remember { mutableStateOf(SecureStore.get(context, "audio.mode", "mix")) }
    var message by remember { mutableStateOf("Configure pelo menos um destino para começar.") }

    val captureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val service = Intent(context, MultiLiveService::class.java).apply {
                action = MultiLiveService.ACTION_START
                putExtra(MultiLiveService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(MultiLiveService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(context, service)
            message = "Solicitação de transmissão enviada. Confira o estado de cada destino."
        } else {
            message = "A captura de tela foi cancelada. Nenhuma transmissão foi iniciada."
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val manager = context.getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            captureLauncher.launch(manager.createScreenCaptureIntent())
        } else {
            message = "A permissão de áudio é necessária para capturar áudio interno ou microfone."
        }
    }

    fun saveSettings() {
        configs.forEach { (id, cfg) ->
            SecureStore.put(context, Destinations.key(id, "enabled"), cfg.enabled.toString())
            SecureStore.put(context, Destinations.key(id, "server"), cfg.server)
            SecureStore.put(context, Destinations.key(id, "key"), cfg.key)
        }
        SecureStore.put(context, "video.resolution", resolution)
        SecureStore.put(context, "video.orientation", orientation)
        SecureStore.put(context, "video.fps", fps)
        SecureStore.put(context, "video.bitrate", bitrate.toInt().toString())
        SecureStore.put(context, "audio.mode", audioMode)
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Purple, background = Background, surface = SurfaceDark,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            Modifier.fillMaxSize().background(Background).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 22.dp)
        ) {
            Text("MultiLive", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("Uma transmissão. Vários destinos.", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("STATUS DA TRANSMISSÃO", color = Purple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Destinations.all.forEach { d ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.name, color = Color.White, modifier = Modifier.weight(1f))
                            val status = statuses[d.id] ?: "Desconectado"
                            Text(status, color = if (status.contains("AO VIVO")) Color(0xFF5BE39B) else Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            SectionTitle("DESTINOS RTMP")
            Text("Ative os canais que deseja usar. As chaves ficam criptografadas no armazenamento local do Android.", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Destinations.all.forEach { d ->
                val cfg = configs[d.id] ?: DestinationConfig(false, d.defaultServer, "")
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = cfg.enabled, onCheckedChange = { checked ->
                                configs = configs.toMutableMap().apply { put(d.id, cfg.copy(enabled = checked)) }
                            })
                            Text(d.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text(if (cfg.enabled) "ATIVO" else "DESATIVADO", color = if (cfg.enabled) Purple else Muted, fontSize = 10.sp)
                        }
                        OutlinedTextField(
                            value = cfg.server,
                            onValueChange = { value -> configs = configs.toMutableMap().apply { put(d.id, cfg.copy(server = value)) } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("URL do servidor RTMP") },
                            placeholder = { Text("rtmp://...") },
                            singleLine = true
                        )
                        Spacer(Modifier.height(7.dp))
                        OutlinedTextField(
                            value = cfg.key,
                            onValueChange = { value -> configs = configs.toMutableMap().apply { put(d.id, cfg.copy(key = value)) } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Chave de transmissão") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            SectionTitle("QUALIDADE DE TRANSMISSÃO")
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(15.dp)) {
                    Text("Resolução", color = Color.White, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf("720" to "720p", "1080" to "1080p"), resolution) { resolution = it }
                    Spacer(Modifier.height(8.dp))
                    Text("Orientação", color = Color.White, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf("portrait" to "Vertical", "landscape" to "Horizontal"), orientation) { orientation = it }
                    Spacer(Modifier.height(8.dp))
                    Text("Taxa de quadros", color = Color.White, fontWeight = FontWeight.SemiBold)
                    ChoiceRow(listOf("30" to "30 FPS", "60" to "60 FPS"), fps) { fps = it }
                    Spacer(Modifier.height(12.dp))
                    Text("Bitrate de vídeo: ${bitrate.toInt()} kbps", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Slider(value = bitrate, onValueChange = { bitrate = it }, valueRange = 1000f..6000f, steps = 9)
                    Text("Bitrate alto exige uma conexão de upload estável. A soma dos destinos aumenta o consumo de internet.", color = Muted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            SectionTitle("ÁUDIO")
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(15.dp)) {
                    ChoiceRow(
                        buildList {
                            add("mix" to "Interno + microfone")
                            add("internal" to "Som do jogo/aparelho")
                            add("mic" to "Somente microfone")
                        }, audioMode
                    ) { audioMode = it }
                    if (Build.VERSION.SDK_INT < 29 && audioMode != "mic") {
                        Text("Seu Android não oferece captura de áudio interno nesta versão. O app usará o microfone.", color = Color(0xFFFFC66D), fontSize = 12.sp)
                    } else {
                        Text("A captura interna depende do Android 10+ e de o jogo/aplicativo permitir captura de áudio.", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    saveSettings()
                    if (configs.values.none { it.enabled && it.server.isNotBlank() && it.key.isNotBlank() }) {
                        message = "Ative ao menos um destino e preencha URL e chave."
                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PermissionChecker.PERMISSION_GRANTED) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        val manager = context.getSystemService(android.content.Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        captureLauncher.launch(manager.createScreenCaptureIntent())
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) { Text("INICIAR TRANSMISSÃO", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    context.startService(Intent(context, MultiLiveService::class.java).apply { action = MultiLiveService.ACTION_STOP })
                    message = "Solicitação para encerrar a transmissão enviada."
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("PARAR TRANSMISSÃO") }
            Spacer(Modifier.height(12.dp))
            Text(message, color = Color(0xFFFFD58A), fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))
            Text("Avisos: TikTok e Kwai podem exigir que sua conta tenha acesso à chave/URL de transmissão. Alguns aplicativos bloqueiam a captura de áudio. O uso simultâneo aumenta o upload necessário.", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Purple, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    Spacer(Modifier.height(7.dp))
}

@Composable
private fun ChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label, fontSize = 11.sp) }
            )
        }
    }
}
