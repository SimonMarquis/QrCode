package fr.smarquis.qrcode.utils

import android.app.Application
import androidx.core.provider.FontRequest
import androidx.emoji.text.EmojiCompat
import androidx.emoji.text.FontRequestEmojiCompatConfig
import fr.smarquis.qrcode.R

fun Application.initEmojiCompat(): EmojiCompat =
    FontRequest(
        "com.google.android.gms.fonts",
        "com.google.android.gms",
        "Noto Color Emoji Compat",
        R.array.com_google_android_gms_fonts_certs,
    ).let {
        FontRequestEmojiCompatConfig(this, it).setReplaceAll(true)
    }.let(EmojiCompat::init)
