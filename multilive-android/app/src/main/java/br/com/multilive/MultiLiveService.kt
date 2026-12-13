package br.com.multilive

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.audio.InternalAudioSource
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.audio.MixAudioSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.multiple.MultiStream
import com.pedro.library.multiple.MultiType

class MultiLiveService : Service() {
    companion object {
        const val ACTION_START = "br.com.multilive.START"
        const val ACTION_STOP = "br.com.multilive.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "multilive_stream"
        private const val NOTIFICATION_ID = 701
    }

    private var projection: MediaProjection? = null
    private var multi: MultiStream? = null
    private val started = mutableSetOf<Int>()

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Transmissão MultiLive", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("MultiLive está transmitindo")
            .setContentText("A transmissão pode continuar em segundo plano.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_START) {
            startForeground(NOTIFICATION_ID, notification())
            val code = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
            val data = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }
            if (data == null) {
                StreamState.set("custom", "Falha: autorização de tela ausente")
                stopSelf()
                return START_NOT_STICKY
            }
            startStreaming(code, data)
        }
        return START_NOT_STICKY
    }

    private fun startStreaming(resultCode: Int, data: Intent) {
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("O Android não forneceu a captura de tela.")
            val checkers = Destinations.all.mapIndexed { index, destination ->
                object : ConnectChecker {
                    override fun onConnectionStarted(url: String) = StreamState.set(destination.id, "Conectando…")
                    override fun onConnectionSuccess() = StreamState.set(destination.id, "AO VIVO")
                    override fun onConnectionFailed(reason: String) {
                        StreamState.set(destination.id, "Falha; tentando reconectar…")
                        if (started.contains(index)) {
                            try { multi?.getStreamClient(MultiType.RTMP, index)?.reTry(3000L, reason) } catch (_: Exception) {}
                        }
                    }
                    override fun onDisconnect() = StreamState.set(destination.id, "Desconectado")
                    override fun onAuthError() = StreamState.set(destination.id, "Erro de autenticação")
                    override fun onAuthSuccess() = StreamState.set(destination.id, "Autenticado")
                    override fun onNewBitrate(bitrate: Long) = StreamState.set(destination.id, "AO VIVO • ${bitrate / 1000} kbps")
                }
            }.toTypedArray()

            val audioMode = SecureStore.get(this, "audio.mode", "mix")
            val audioSource = when (audioMode) {
                "internal" -> {
                    if (Build.VERSION.SDK_INT < 29) throw IllegalStateException("Áudio interno requer Android 10 ou superior.")
                    InternalAudioSource(projection!!)
                }
                "mic" -> MicrophoneSource()
                else -> {
                    if (Build.VERSION.SDK_INT < 29) MicrophoneSource() else MixAudioSource(projection!!)
                }
            }
            multi = MultiStream(
                this, checkers, null, null, null,
                ScreenSource(this, projection!!), audioSource
            )

            val resolution = SecureStore.get(this, "video.resolution", "720")
            val orientation = SecureStore.get(this, "video.orientation", "portrait")
            val fps = SecureStore.get(this, "video.fps", "30").toIntOrNull() ?: 30
            val bitrate = SecureStore.get(this, "video.bitrate", "2500").toIntOrNull() ?: 2500
            val width = if (resolution == "1080") 1080 else 720
            val height = if (orientation == "landscape") width * 9 / 16 else width * 16 / 9
            multi!!.getGlInterface().setForceRender(true, fps)
            val streamWidth = if (orientation == "landscape") width * 16 / 9 else width
            val streamHeight = if (orientation == "landscape") width * 9 / 16 else height
            val okVideo = multi!!.prepareVideo(streamWidth, streamHeight, bitrate * 1000, fps)
            val okAudio = multi!!.prepareAudio(44100, true, 128000, true, true)
            if (!okVideo || !okAudio) throw IllegalStateException("O aparelho não conseguiu preparar os codificadores de áudio/vídeo.")

            Destinations.all.forEachIndexed { index, destination ->
                val enabled = SecureStore.get(this, Destinations.key(destination.id, "enabled"), "false") == "true"
                val server = SecureStore.get(this, Destinations.key(destination.id, "server"), destination.defaultServer).trim()
                val streamKey = SecureStore.get(this, Destinations.key(destination.id, "key")).trim()
                if (enabled && server.isNotBlank() && streamKey.isNotBlank()) {
                    val endpoint = server.trimEnd('/') + "/" + streamKey.trimStart('/')
                    multi!!.getStreamClient(MultiType.RTMP, index).setReTries(5)
                    multi!!.getStreamClient(MultiType.RTMP, index).setCheckServerAlive(true)
                    multi!!.startStream(MultiType.RTMP, index, endpoint)
                    started.add(index)
                    StreamState.set(destination.id, "Iniciando…")
                } else {
                    StreamState.set(destination.id, if (enabled) "Falta URL ou chave" else "Desativado")
                }
            }
            if (started.isEmpty()) throw IllegalStateException("Ative ao menos um destino e informe URL e chave.")
        } catch (e: Exception) {
            StreamState.set("custom", "Falha ao iniciar: ${e.message ?: "erro desconhecido"}")
            stopEverything()
            stopSelf()
        }
    }

    private fun stopEverything() {
        started.forEach { index ->
            try { multi?.stopStream(MultiType.RTMP, index) } catch (_: Exception) {}
        }
        started.clear()
        try { multi?.release() } catch (_: Exception) {}
        multi = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        StreamState.reset()
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopEverything()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
