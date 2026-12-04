package app.yoinks.android.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.yoinks.android.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.yoinks.android.ui.components.UniDownTopBar
import app.yoinks.android.ui.components.glass
import app.yoinks.android.ui.theme.UniDownTheme

data class License(val name: String, val license: String, val url: String, val note: String? = null)

val LICENSES = listOf(
    License("yt-dlp", "The Unlicense", "https://github.com/yt-dlp/yt-dlp", "Media extraction engine (downloaded/updated from official releases)"),
    License("youtubedl-android", "GPL-3.0", "https://github.com/JunkFood02/youtubedl-android", "Android packaging of Python, yt-dlp, FFmpeg, QuickJS"),
    License("FFmpeg", "GPL-3.0 (Termux build)", "https://ffmpeg.org/legal.html", "Merging, MP3 conversion, metadata"),
    License("libwebp (rebuilt with 16 KB page alignment)", "BSD-3-Clause", "https://chromium.googlesource.com/webm/libwebp", "Image library used by FFmpeg"),
    License("Python", "PSF License", "https://docs.python.org/3/license.html"),
    License("QuickJS", "MIT", "https://bellard.org/quickjs/"),
    License("OpenSSL", "Apache-2.0", "https://www.openssl.org/source/license.html"),
    License("yoinks CLI (original inspiration)", "MIT", "https://github.com/guralVetal/yoinks"),
    License("Jetpack Compose, AndroidX, Room, DataStore, Navigation", "Apache-2.0", "https://developer.android.com/jetpack"),
    License("Dagger / Hilt", "Apache-2.0", "https://github.com/google/dagger"),
    License("Kotlin, kotlinx.coroutines, kotlinx.serialization", "Apache-2.0", "https://kotlinlang.org"),
    License("Coil", "Apache-2.0", "https://github.com/coil-kt/coil"),
    License("OkHttp", "Apache-2.0", "https://square.github.io/okhttp/"),
    License("Jackson", "Apache-2.0", "https://github.com/FasterXML/jackson"),
    License("Apache Commons IO", "Apache-2.0", "https://commons.apache.org/proper/commons-io/"),
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = UniDownTheme.colors
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            UniDownTopBar(
                title = stringResource(R.string.licenses_title),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.close))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                LicenseRow(
                    title = stringResource(R.string.app_full_name),
                    subtitle = "GPL-3.0-or-later · source and full license texts in the project repository (LICENSE, THIRD_PARTY_NOTICES.md)",
                    onClick = null,
                )
            }
            item {
                LicenseRow(
                    title = "Simple Icons (platform glyphs)",
                    subtitle = "CC0-1.0 · brand marks belong to their owners and only indicate supported sites",
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://simpleicons.org"))) } },
                )
            }
            items(LICENSES) { lib ->
                LicenseRow(
                    title = lib.name,
                    subtitle = listOfNotNull(lib.license, lib.note).joinToString(" · "),
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lib.url))) } },
                )
            }
        }
    }
}

@Composable
private fun LicenseRow(title: String, subtitle: String, onClick: (() -> Unit)?) {
    val c = UniDownTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
    }
}
