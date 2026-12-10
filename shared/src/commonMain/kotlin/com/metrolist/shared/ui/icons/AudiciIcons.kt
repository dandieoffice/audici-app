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
                    "M9.6 17.6v-3.4",
                    "M12 18.6v-5.4",
                    "M14.4 17.6v-3.4",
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
                    "M10.8 10.8h.01",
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
                    "M3.6 21h16.8",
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

    // AuDuo: dua kepala tumpang tindih di atas satu lengkung bahu bersama.
    val AuDuo: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.AuDuo",
            paths =
                listOf(
                    "M8.6 5.2a3.4 3.4 0 1 0 0 6.8 3.4 3.4 0 0 0 0-6.8Z",
                    "M16.4 6.4a2.9 2.9 0 1 0 0 5.8 2.9 2.9 0 0 0 0-5.8Z",
                    "M3.8 20.2c.7-3.4 2.7-5.1 5.2-5.1 1.5 0 2.8.6 3.7 1.7",
                    "M14.6 15.6c2.3-.3 4.4 1.2 5.1 4.2",
                    "M12.4 10.4h.01",
                ),
        )
    }

    val AuDuoFilled: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.AuDuoFilled",
            path =
                "M8.6 4.4a4.2 4.2 0 1 0 0 8.4 4.2 4.2 0 0 0 0-8.4Z" +
                    "M16.6 5.8a3.6 3.6 0 1 0 0 7.2 3.6 3.6 0 0 0 0-7.2Z" +
                    "M2.8 20.6c.8-4.2 3.2-6.3 6.2-6.3 1.8 0 3.3.8 4.4 2.2.5-1 1.3-1.8 2.4-2.2" +
                    " 2.9-.9 5.8 1.2 6.6 5.4a1.2 1.2 0 0 1-1.2 1.4H4a1.2 1.2 0 0 1-1.2-1.5Z",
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

    // Recap: tiga batang naik seperti ringkasan dengaran yang bertumbuh.
    val Recap: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Recap",
            paths =
                listOf(
                    "M5.2 20.4v-5.2",
                    "M9.8 20.4V10.6",
                    "M14.4 20.4V6.8",
                    "M19 20.4V13.8",
                    "M3.4 20.6h17.2",
                ),
        )
    }

    val RecapFilled: ImageVector by lazy {
        audiciFillIcon(
            name = "Audici.RecapFilled",
            path =
                "M3.9 14.2h2.6a1 1 0 0 1 1 1v5.4a1 1 0 0 1-1 1H3.9a1 1 0 0 1-1-1v-5.4a1 1 0 0 1 1-1Z" +
                    "M8.7 9.6h2.6a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H8.7a1 1 0 0 1-1-1v-10a1 1 0 0 1 1-1Z" +
                    "M13.5 5.4h2.6a1 1 0 0 1 1 1v14.2a1 1 0 0 1-1 1h-2.6a1 1 0 0 1-1-1V6.4a1 1 0 0 1 1-1Z" +
                    "M18.3 12.4h2.6a1 1 0 0 1 1 1v7.2a1 1 0 0 1-1 1h-2.6a1 1 0 0 1-1-1v-7.2a1 1 0 0 1 1-1Z",
        )
    }

    val ChevronRight: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.ChevronRight",
            paths = listOf("m9 5 7 7-7 7"),
        )
    }

    val MoreVert: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.MoreVert",
            paths = listOf("M12 5.2h.01", "M12 12h.01", "M12 18.8h.01"),
        )
    }

    val Close: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Close",
            paths = listOf("M6 6l12 12", "M18 6L6 18"),
        )
    }

    val Grid: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Grid",
            paths =
                listOf(
                    "M4.5 4.5h6v6h-6Z",
                    "M13.5 4.5h6v6h-6Z",
                    "M4.5 13.5h6v6h-6Z",
                    "M13.5 13.5h6v6h-6Z",
                ),
        )
    }

    val List: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.List",
            paths =
                listOf(
                    "M9 6h11",
                    "M9 12h11",
                    "M9 18h11",
                    "M4.5 6h.01",
                    "M4.5 12h.01",
                    "M4.5 18h.01",
                ),
        )
    }

    val Plus: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Plus",
            paths = listOf("M12 5v14", "M5 12h14"),
        )
    }

    // Pengaturan gaya Audici: dua penggeser horizontal.
    val Settings: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Settings",
            paths =
                listOf(
                    "M4 8h9.5",
                    "M17.5 8H20",
                    "M15.5 5.6a2.4 2.4 0 1 0 0 4.8 2.4 2.4 0 0 0 0-4.8Z",
                    "M4 16h2.5",
                    "M10.5 16H20",
                    "M8.5 13.6a2.4 2.4 0 1 0 0 4.8 2.4 2.4 0 0 0 0-4.8Z",
                ),
        )
    }

    // Riwayat: panah melingkar mundur mengelilingi jam.
    val History: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.History",
            paths =
                listOf(
                    "M4.6 5.4A8.4 8.4 0 1 1 3.8 13",
                    "M3.6 4v4.6h4.6",
                    "M12 8v4.4l3 1.8",
                ),
        )
    }

    // Unduhan: panah turun ke alas.
    val Download: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Download",
            paths =
                listOf(
                    "M12 4v10.4",
                    "m7.2 10.4 4.8 4.8 4.8-4.8",
                    "M4.6 19.4h14.8",
                ),
        )
    }
    // Profil: kepala dan bahu dalam lingkaran.
    val Profile: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Profile",
            paths =
                listOf(
                    "M12 20.4a8.4 8.4 0 1 0 0-16.8 8.4 8.4 0 0 0 0 16.8Z",
                    "M12 11.6a3.1 3.1 0 1 0 0-6.2 3.1 3.1 0 0 0 0 6.2Z",
                    "M5.8 19.2c1.2-2.2 3.4-3.3 6.2-3.3s5 1.1 6.2 3.3",
                ),
        )
    }

    // Token: kunci.
    val Key: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Key",
            paths =
                listOf(
                    "M14.6 5.4a4.6 4.6 0 1 0 4 6.7L21 9.7V6h-3.7l-1.5 1.5a4.6 4.6 0 0 0-1.2-2.1Z",
                    "m11.8 12.2-7.4 7.4",
                    "m6.8 16.8 2.6 2.6",
                ),
        )
    }

    // Statistik: batang naik.
    val Chart: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Chart",
            paths =
                listOf(
                    "M4 4v15.4h16",
                    "M8.2 16.6v-4.2",
                    "M12.4 16.6V8.8",
                    "M16.6 16.6v-6.4",
                ),
        )
    }

    // Integrasi: colokan tersambung.
    val Plug: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Plug",
            paths =
                listOf(
                    "M9 3.8v5",
                    "M15 3.8v5",
                    "M6.4 8.8h11.2v2.4a5.6 5.6 0 0 1-11.2 0V8.8Z",
                    "M12 16.8v3.4",
                ),
        )
    }

    // Keluar: pintu dan panah.
    val Logout: ImageVector by lazy {
        audiciStrokeIcon(
            name = "Audici.Logout",
            paths =
                listOf(
                    "M14 4.6H7.2A2.6 2.6 0 0 0 4.6 7.2v9.6a2.6 2.6 0 0 0 2.6 2.6H14",
                    "M10.4 12h9.4",
                    "m16.4 8.4 3.6 3.6-3.6 3.6",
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
