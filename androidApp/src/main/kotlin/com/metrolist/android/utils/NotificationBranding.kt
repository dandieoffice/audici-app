/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.metrolist.android.R

private var cachedLargeIcon: Bitmap? = null

/**
 * Branding Audici untuk semua notifikasi non-media: warna aksen hijau Audici
 * dan ikon besar logo ADS. Ikon kecil (status bar) tetap dipasang pemanggil
 * lewat R.drawable.ic_notification, yaitu siluet monokrom ADS.
 * Notifikasi pemutar tidak memakai ini karena ikon besarnya adalah artwork lagu.
 */
fun NotificationCompat.Builder.applyAudiciBranding(context: Context): NotificationCompat.Builder {
    val largeIcon =
        cachedLargeIcon ?: BitmapFactory
            .decodeResource(context.resources, R.drawable.ic_notification_large)
            ?.also { cachedLargeIcon = it }
    setColor(ContextCompat.getColor(context, R.color.audici_accent))
    if (largeIcon != null) setLargeIcon(largeIcon)
    return this
}
