package studio.gooofy.arclight.features.library.presentation

private val youTubeVideo = Regex("""(?:youtube(?:-nocookie)?\.com/(?:watch\?(?:.*&)?v=|embed/|shorts/|v/)|youtu\.be/)([A-Za-z0-9_-]{11})""")

internal fun youTubeVideoId(url: String): String? = youTubeVideo.find(url)?.groupValues?.get(1)
