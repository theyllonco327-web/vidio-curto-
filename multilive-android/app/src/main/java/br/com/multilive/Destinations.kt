package br.com.multilive

data class Destination(
    val id: String,
    val name: String,
    val defaultServer: String
)

object Destinations {
    val all = listOf(
        Destination("tiktok", "TikTok", ""),
        Destination("facebook", "Facebook", "rtmps://live-api-s.facebook.com:443/rtmp/"),
        Destination("kwai", "Kwai", ""),
        Destination("kick", "Kick", "rtmps://fa723fc1b171.global-contribute.live-video.net:443/app/"),
        Destination("twitch", "Twitch", "rtmp://live.twitch.tv/app/"),
        Destination("custom", "RTMP personalizado", "")
    )
    fun key(id: String, field: String) = "destination.$id.$field"
}
