/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Ikon khas Audici: garis tebal dengan ujung dan sambungan membulat.
 * Dipakai di titik paling terlihat (navbar, pemutar, mini player) agar
 * identitas visual Audici beda dari set ikon bawaan proyek dasar.
 */
object AudiciIcons {
    val Home: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Home",
            paths =
                listOf(
                    "M4 11.5 12 4l8 7.5",
                    "M6.5 9.8V19a1.5 1.5 0 0 0 1.5 1.5h8A1.5 1.5 0 0 0 17.5 19V9.8",
                    "M9.8 20.5v-5.2a2.2 2.2 0 0 1 4.4 0v5.2",
                ),
        )
    }

    val HomeFilled: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.HomeFilled",
            path = "M12 3.2 3.8 10.6a1.6 1.6 0 0 0-.5 1.2V19a2 2 0 0 0 2 2h4.4v-6.2h5V21h4a2 2 0 0 0 2-2v-7.2a1.6 1.6 0 0 0-.5-1.2Z",
        )
    }

    val Search: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Search",
            paths =
                listOf(
                    "M10.8 4.2a6.6 6.6 0 1 0 0 13.2 6.6 6.6 0 0 0 0-13.2Z",
                    "m15.8 15.8 4.4 4.4",
                ),
        )
    }

    // Punggung buku tegak + satu buku miring; digambar ulang 11 Des 2026
    // karena versi lama tercampur not musik dan terlihat rusak di navbar.
    val Library: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Library",
            paths =
                listOf(
                    "M5 5v14",
                    "M9.5 5v14",
                    "M14 5v14",
                    "m17.8 5.6 2.9 12.8",
                ),
        )
    }

    val LibraryFilled: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.LibraryFilled",
            path =
                "M3.9 3.8h2.4a1 1 0 0 1 1 1v14.4a1 1 0 0 1-1 1H3.9a1 1 0 0 1-1-1V4.8a1 1 0 0 1 1-1Z" +
                    "M8.7 3.8h2.4a1 1 0 0 1 1 1v14.4a1 1 0 0 1-1 1H8.7a1 1 0 0 1-1-1V4.8a1 1 0 0 1 1-1Z" +
                    "M13.5 3.8h2.4a1 1 0 0 1 1 1v14.4a1 1 0 0 1-1 1h-2.4a1 1 0 0 1-1-1V4.8a1 1 0 0 1 1-1Z" +
                    "M18.3 4.9l2.2-.6a1 1 0 0 1 1.2.7l2.8 12.7a1 1 0 0 1-.7 1.2l-2.2.6a1 1 0 0 1-1.2-.7Z",
        )
    }

    val Play: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.Play",
            path = "M8 5.4v13.2a1.4 1.4 0 0 0 2.1 1.2l10-6.6a1.4 1.4 0 0 0 0-2.4l-10-6.6A1.4 1.4 0 0 0 8 5.4Z",
        )
    }

    val Pause: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.Pause",
            path =
                "M7.2 5h3.1a1.2 1.2 0 0 1 1.2 1.2v11.6A1.2 1.2 0 0 1 10.3 19H7.2A1.2 1.2 0 0 1 6 17.8V6.2A1.2 1.2 0 0 1 7.2 5Z" +
                    "M13.7 5h3.1A1.2 1.2 0 0 1 18 6.2v11.6a1.2 1.2 0 0 1-1.2 1.2h-3.1a1.2 1.2 0 0 1-1.2-1.2V6.2A1.2 1.2 0 0 1 13.7 5Z",
        )
    }

    val SkipNext: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.SkipNext",
            path =
                "M6 6.2v11.6a1.3 1.3 0 0 0 2 1.1l7.6-5.8a1.3 1.3 0 0 0 0-2.2L8 5.1A1.3 1.3 0 0 0 6 6.2Z" +
                    "M16.8 5h1.7A1.5 1.5 0 0 1 20 6.5v11a1.5 1.5 0 0 1-1.5 1.5h-1.7A1.5 1.5 0 0 1 15.3 17.5v-11A1.5 1.5 0 0 1 16.8 5Z",
        )
    }

    val SkipPrevious: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.SkipPrevious",
            path =
                "M18 6.2v11.6a1.3 1.3 0 0 1-2 1.1l-7.6-5.8a1.3 1.3 0 0 1 0-2.2L16 5.1a1.3 1.3 0 0 1 2 1.1Z" +
                    "M7.2 5H5.5A1.5 1.5 0 0 0 4 6.5v11A1.5 1.5 0 0 0 5.5 19h1.7A1.5 1.5 0 0 0 8.7 17.5v-11A1.5 1.5 0 0 0 7.2 5Z",
        )
    }

    val Shuffle: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Shuffle",
            paths =
                listOf(
                    "M3.5 6.5h3.2c4.6 0 5.4 11 10 11h3.8",
                    "m17.4 14.4 3.1 3.1-3.1 3.1",
                    "M3.5 17.5h3.2c1.8 0 3-1.7 4.2-3.9",
                    "M13.4 10.1c1-1.9 2.1-3.6 3.8-3.6h3.3",
                    "m17.4 3.4 3.1 3.1-3.1 3.1",
                ),
        )
    }

    val Repeat: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Repeat",
            paths =
                listOf(
                    "m16.8 3.8 3.4 3.4-3.4 3.4",
                    "M20.2 7.2H8.4a4.4 4.4 0 0 0-4.4 4.4v1.2",
                    "m7.2 20.2-3.4-3.4 3.4-3.4",
                    "M3.8 16.8h11.8a4.4 4.4 0 0 0 4.4-4.4v-1.2",
                ),
        )
    }

    val RepeatOne: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.RepeatOne",
            paths =
                listOf(
                    "m16.8 3.8 3.4 3.4-3.4 3.4",
                    "M20.2 7.2H8.4a4.4 4.4 0 0 0-4.4 4.4v1.2",
                    "m7.2 20.2-3.4-3.4 3.4-3.4",
                    "M3.8 16.8h11.8a4.4 4.4 0 0 0 4.4-4.4v-1.2",
                    "M10.8 10.2 12.4 9v6",
                ),
        )
    }

    val Favorite: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.Favorite",
            path =
                "M12 20.4S4.6 15.8 3.2 11.6C2.2 8.6 4.1 5.4 7.3 5.4c1.9 0 3.6 1 4.7 2.7 1.1-1.7 2.8-2.7 4.7-2.7" +
                    " 3.2 0 5.1 3.2 4.1 6.2C19.4 15.8 12 20.4 12 20.4Z",
        )
    }

    val FavoriteBorder: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.FavoriteBorder",
            paths =
                listOf(
                    "M12 20.2S4.9 15.7 3.5 11.7C2.6 9 4.3 6.2 7.2 6.2c1.8 0 3.7 1.1 4.8 2.9 1.1-1.8 3-2.9 4.8-2.9" +
                        " 2.9 0 4.6 2.8 3.7 5.5C19.1 15.7 12 20.2 12 20.2Z",
                ),
        )
    }

    val Karaoke: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Karaoke",
            paths =
                listOf(
                    "M12 2a3 3 0 0 1 3 3v5.5a3 3 0 0 1-6 0V5a3 3 0 0 1 3-3Z",
                    "M5 11a7 7 0 0 0 14 0",
                    "M12 18v3",
                    "M8.5 21h7",
                ),
        )
    }

    // Headphone untuk AuDuo: dengerin bareng dalam satu room.
    val AuDuo: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.AuDuo",
            paths =
                listOf(
                    "M4.5 16.5v-4a7.5 7.5 0 0 1 15 0v4",
                    "M3.5 14.5h3.2v5.2H3.5Z",
                    "M17.3 14.5h3.2v5.2h-3.2Z",
                    "M12 19.7h.01",
                ),
        )
    }

    // Gelembung obrolan untuk chat room AuDuo.
    val ChatRoom: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.ChatRoom",
            paths =
                listOf(
                    "M6.5 3.5h11A2.5 2.5 0 0 1 20 6v7.5a2.5 2.5 0 0 1-2.5 2.5H12l-4.5 4v-4h-1" +
                        "A2.5 2.5 0 0 1 4 13.5V6a2.5 2.5 0 0 1 2.5-2.5Z",
                    "M8.2 9.8h.01",
                    "M12 9.8h.01",
                    "M15.8 9.8h.01",
                ),
        )
    }

    // Gelombang suara untuk suara berdua di room.
    val VoiceDuo: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.VoiceDuo",
            paths =
                listOf(
                    "M4.5 10v4",
                    "M8.5 7v10",
                    "M12.5 4.5v15",
                    "M16.5 7.5v9",
                    "M20 10.5v3",
                ),
        )
    }

    // Garis naik untuk Recap.
    val Recap: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Recap",
            paths =
                listOf(
                    "M4 4v15.5h16",
                    "m7 14.5 4-4.5 3.5 2.5L19 7.5",
                    "M15.8 7.2H19v3.2",
                ),
        )
    }
}

private fun audiciStrokeIcon(
    name: String,
    paths: List<String>,
): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { path ->
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private fun audiciFillIcon(
    name: String,
    path: String,
): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = SolidColor(Color.Black),
            stroke = null,
        )
    }.build()
