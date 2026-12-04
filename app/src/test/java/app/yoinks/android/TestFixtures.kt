package app.yoinks.android

import app.yoinks.android.domain.model.MediaInfo
import app.yoinks.android.downloader.ytdlp.YtDlpInfoParser

object TestFixtures {
    fun raw(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "missing fixture $name" }.readText()

    fun info(name: String, url: String = "https://example.com/x"): MediaInfo = YtDlpInfoParser.parse(raw(name), url).info
}
