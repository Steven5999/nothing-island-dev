package com.user.nothingisland

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color as AColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp

/**
 * Icônes personnalisées des applications de messagerie, dessinées en matrice de points (15 x 15)
 * dans le style Nothing : points blancs, accent rouge. Utilisées partout à la place des logos réels
 * (accueil, onglet Applications, île quand un message arrive).
 */
object AppIcons {
    private const val N = 15

    private val grids: Map<String, List<String>> = mapOf(
        "whatsapp" to listOf(
            ".......#.......",
            "....#######....",
            "...###...###...",
            "..##.......##..",
            "..##.r.....##..",
            ".##..rr.....##.",
            ".##...rr....##.",
            ".##....rr...##.",
            ".##.....rr..##.",
            "..##.....r.##..",
            "..###.....###..",
            "..#####.####...",
            "..#########....",
            "..#............",
            "..............."
        ),
        "messenger" to listOf(
            ".......#.......",
            "....#######....",
            "...###...###...",
            "..##.......##..",
            "..##.......r#..",
            ".##.......rr##.",
            ".##..rrr.rr.##.",
            ".##.rr.rrr..##.",
            ".##rr...r...##.",
            "..#r.......##..",
            "..###.....###..",
            "..#####.####...",
            "..#########....",
            "..#............",
            "..............."
        ),
        "snapchat" to listOf(
            "...............",
            ".....#####.....",
            "....#.....#....",
            "...#.......#...",
            "...#.......#...",
            ".###.......###.",
            "..##.......##..",
            "...#.......#...",
            "...#.......#...",
            "..#.........#..",
            ".#...........#.",
            ".####.....####.",
            ".....##.##.....",
            ".......#.......",
            "..............."
        ),
        "instagram" to listOf(
            "...............",
            "...#########...",
            "..###########..",
            ".###.......r##.",
            ".##.........##.",
            ".##..#####..##.",
            ".##..##.##..##.",
            ".##..#...#..##.",
            ".##..##.##..##.",
            ".##..#####..##.",
            ".##.........##.",
            ".##.........##.",
            "..###########..",
            "...#########...",
            "..............."
        ),
        "telegram" to listOf(
            "...............",
            "...............",
            "............##.",
            ".........#####.",
            ".......###..##.",
            ".....####..##..",
            "..######.####..",
            ".######.#####..",
            "...###.######..",
            "......#######..",
            ".....rrr####...",
            "......r..###...",
            "..........##...",
            "...............",
            "..............."
        ),
        "signal" to listOf(
            ".......#.......",
            "....##...##....",
            "..#.........#..",
            "......###......",
            ".#...#####...#.",
            ".#..#######..#.",
            "...####r####...",
            "#..###rrr###..#",
            "...####r####...",
            ".#..#######..#.",
            ".#..######...#.",
            "...##.###......",
            "..#.........#..",
            "....##...##....",
            ".......#......."
        ),
        "discord" to listOf(
            "...............",
            "...............",
            "...##.....##...",
            "...###....##...",
            "...#########...",
            "..###########..",
            ".#############.",
            ".###..###..###.",
            ".###..###..###.",
            ".#############.",
            "..###########..",
            "...#########...",
            "...###...###...",
            "....#.....#....",
            "..............."
        ),
        "tiktok" to listOf(
            "...............",
            ".......##......",
            ".......###.....",
            ".......##r#....",
            ".......##.rrr..",
            ".......##......",
            "....#####......",
            "...######......",
            "..###..##......",
            "..##...##......",
            "..##...##......",
            "..###.###......",
            "...#####.......",
            "....###........",
            "..............."
        ),
        "x" to listOf(
            "...............",
            ".###........#..",
            ".###........#..",
            "..###......#...",
            "...###....#....",
            "....###..#.....",
            ".....####......",
            "......###......",
            "......####.....",
            ".....#..###....",
            "....#....###...",
            "...##.....###..",
            "..##.......###.",
            "..#........###.",
            "..............."
        ),
        "messages" to listOf(
            "...............",
            "...#########...",
            ".#############.",
            ".##.........##.",
            ".##.........##.",
            ".##.#..r..#.##.",
            ".##.#..r..#.##.",
            ".##.........##.",
            ".##.........##.",
            ".#############.",
            "..###########..",
            "...##..........",
            "...#...........",
            "...............",
            "..............."
        ),
        "gmail" to listOf(
            "...............",
            "...............",
            ".rr.........rr.",
            ".rrr.......rrr.",
            ".##rr.....rr##.",
            ".##.rr...rr.##.",
            ".##..rr.rr..##.",
            ".##...rrr...##.",
            ".##....r....##.",
            ".##.........##.",
            ".##.........##.",
            ".##.........##.",
            "...............",
            "...............",
            "..............."
        ),
        "generic" to listOf(
            "...............",
            "...#########...",
            ".#############.",
            ".##.........##.",
            ".##.........##.",
            ".##.#..r..#.##.",
            ".##.#..r..#.##.",
            ".##.........##.",
            ".##.........##.",
            ".#############.",
            "..###########..",
            "...##..........",
            "...#...........",
            "...............",
            "..............."
        ),
    )

    private val keyOf = mapOf(
        "com.facebook.orca" to "messenger", "com.snapchat.android" to "snapchat", "com.instagram.android" to "instagram",
        "com.whatsapp" to "whatsapp", "org.telegram.messenger" to "telegram", "org.thoughtcrime.securesms" to "signal",
        "com.discord" to "discord", "com.zhiliaoapp.musically" to "tiktok", "com.google.android.apps.messaging" to "messages",
        "com.twitter.android" to "x", "com.google.android.gm" to "gmail",
    )

    /** Nom de la grille pour un paquet (les variantes comme WhatsApp Business partagent l'icône de l'appli principale). */
    fun keyFor(pkg: String): String = keyOf[CompatApps.main(pkg)] ?: "generic"

    private val cache = HashMap<String, Bitmap>()

    /** Icône en bitmap carré de [px] pixels, fond transparent. Les points éteints ne sont dessinés que sur les grandes tailles. */
    @Synchronized
    fun bitmap(pkg: String, px: Int): Bitmap = cache.getOrPut("${keyFor(pkg)}@$px") {
        val rows = grids[keyFor(pkg)] ?: grids.getValue("generic")
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val cell = px / N.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val showOff = px >= 128
        for (y in 0 until N) for (x in 0 until N) {
            val c = rows[y][x]
            val cx = x * cell + cell / 2; val cy = y * cell + cell / 2
            when (c) {
                '#' -> { p.color = AColor.WHITE; cv.drawCircle(cx, cy, cell * 0.42f, p) }
                'r' -> { p.color = 0xFFD71921.toInt(); cv.drawCircle(cx, cy, cell * 0.42f, p) }
                else -> if (showOff) { p.color = 0x33FFFFFF; cv.drawCircle(cx, cy, cell * 0.10f, p) }
            }
        }
        bmp
    }
}

/** Icône personnalisée d'une appli de messagerie, à utiliser dans l'interface. */
@Composable
fun AppIconImage(pkg: String, size: Dp, modifier: Modifier = Modifier) {
    val img = remember(pkg) { AppIcons.bitmap(pkg, 192).asImageBitmap() }
    Image(img, null, modifier.size(size))
}
