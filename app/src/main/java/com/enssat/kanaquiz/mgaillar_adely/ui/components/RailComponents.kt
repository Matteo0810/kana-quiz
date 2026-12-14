package com.enssat.kanaquiz.mgaillar_adely.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.enssat.kanaquiz.mgaillar_adely.business.quiz.CharacterType
import com.enssat.kanaquiz.mgaillar_adely.ui.theme.*

/** Lettre de la ligne, comme sur les plans de métro japonais. */
val CharacterType.lineCode: String
    get() = when (this) {
        CharacterType.HIRAGANA -> "H"
        CharacterType.KATAKANA -> "K"
        CharacterType.KANJI -> "J"
    }

/** Couleur de la ligne sur un panneau, toujours blanc. */
val CharacterType.signColor: Color
    get() = when (this) {
        CharacterType.HIRAGANA -> HiraganaLine
        CharacterType.KATAKANA -> KatakanaLine
        CharacterType.KANJI -> KanjiLine
    }

/** Couleur de la ligne sur le fond de l'app, éclaircie en mode sombre. */
@Composable
fun CharacterType.lineColor(): Color = when (this) {
    CharacterType.HIRAGANA -> LocalRailColors.current.hiragana
    CharacterType.KATAKANA -> LocalRailColors.current.katakana
    CharacterType.KANJI -> LocalRailColors.current.kanji
}

// Marges réduites : les libellés tiennent sur une ligne avec une grande police système.
private val RailButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

@Composable
fun RailButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    Button(onClick, modifier.heightIn(min = 52.dp), enabled, shape = MaterialTheme.shapes.small,
        contentPadding = RailButtonPadding, content = content)

@Composable
fun RailOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    OutlinedButton(onClick, modifier.heightIn(min = 52.dp), enabled, shape = MaterialTheme.shapes.small,
        contentPadding = RailButtonPadding, content = content)

/** Pastille carrée d'une ligne : « H », ou « H 07 » pour une station. */
@Composable
fun LineBadge(type: CharacterType, color: Color, modifier: Modifier = Modifier, station: Int? = null) {
    Text(
        if (station == null) type.lineCode else "${type.lineCode} ${station.toString().padStart(2, '0')}",
        modifier.border(3.dp, color, MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 5.dp),
        color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
    )
}

/** Gare voisine affichée dans la bande du panneau. */
data class Neighbor(val character: String, val reading: String, val onClick: () -> Unit)

/**
 * Panneau de gare : le caractère, sa lecture, puis la bande de la ligne avec les gares voisines.
 * Pendant un quiz, ne pas donner [station] ni les voisins : ils révéleraient la réponse.
 */
@Composable
fun StationSign(
    type: CharacterType,
    title: String,
    caption: String,
    characterSize: TextUnit,
    modifier: Modifier = Modifier,
    reading: String? = null,
    station: Int? = null,
    previous: Neighbor? = null,
    next: Neighbor? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val color = type.signColor
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = SignBackground, contentColor = SignInk,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shadowElevation = 2.dp) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                LineBadge(type, color, station = station)
                Text(caption, Modifier.weight(1f).padding(start = 12.dp), color = SignInkMuted,
                    style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.displayLarge.japanese()
                    .copy(fontSize = characterSize, lineHeight = characterSize * 1.2f))
                reading?.let {
                    Text(it, style = MaterialTheme.typography.titleLarge.japanese(), textAlign = TextAlign.Center)
                }
                content()
            }
            LineBand(color, previous, next)
        }
    }
}

@Composable
private fun LineBand(color: Color, previous: Neighbor?, next: Neighbor?) {
    if (previous == null && next == null) {
        Box(Modifier.fillMaxWidth().height(20.dp).background(color), contentAlignment = Alignment.Center) {
            Box(Modifier.size(20.dp).background(SignBackground))
        }
        return
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 60.dp).background(color),
        verticalAlignment = Alignment.CenterVertically) {
        NeighborLabel(previous, "Station précédente", Alignment.Start, Modifier.weight(1f))
        Box(Modifier.size(28.dp).background(SignBackground))
        NeighborLabel(next, "Station suivante", Alignment.End, Modifier.weight(1f))
    }
}

@Composable
private fun NeighborLabel(neighbor: Neighbor?, action: String, alignment: Alignment.Horizontal, modifier: Modifier) {
    if (neighbor == null) {
        Spacer(modifier)
        return
    }
    val atStart = alignment == Alignment.Start
    Column(modifier.clickable(onClickLabel = action, onClick = neighbor.onClick).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = alignment) {
        Text(if (atStart) "‹ ${neighbor.character}" else "${neighbor.character} ›", color = Color.White,
            style = MaterialTheme.typography.titleLarge.japanese())
        Text(neighbor.reading, color = Color.White, style = MaterialTheme.typography.labelMedium.japanese(),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Ligne de [stations] stations après le départ, numérotées par grade. Le train roule au-dessus de la voie
 * pour ne cacher aucune station ; sa pointe marque la [position] exacte, décimales comprises.
 * Décoratif : l'appelant écrit le grade et l'avancement à côté.
 */
@Composable
fun LineMap(color: Color, stations: Int, position: Double, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val ground = MaterialTheme.colorScheme.surfaceContainer
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val labels = remember(measurer, labelStyle, stations) { (0..stations).map { measurer.measure("$it", labelStyle) } }
    val labelHeight = with(LocalDensity.current) { labels.maxOf { it.size.height }.toDp() }
    Canvas(modifier.fillMaxWidth().height(42.dp + labelHeight)) {
        val inset = 14.dp.toPx()
        val rail = 32.dp.toPx()
        fun x(station: Float) = inset + (size.width - 2 * inset) * station / stations
        val train = x(position.toFloat().coerceIn(0f, stations.toFloat()))

        drawLine(track, Offset(x(0f), rail), Offset(x(stations.toFloat()), rail), 6.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(x(0f), rail), Offset(train, rail), 6.dp.toPx(), StrokeCap.Round)
        labels.forEachIndexed { station, label ->
            val reached = station <= position
            val center = Offset(x(station.toFloat()), rail)
            drawCircle(if (reached) color else ground, 6.dp.toPx(), center)
            drawCircle(if (reached) color else track, 6.dp.toPx(), center, style = Stroke(3.dp.toPx()))
            drawText(label, if (reached) color else muted, Offset(center.x - label.size.width / 2f, 42.dp.toPx()))
        }

        drawRoundRect(color, Offset(train - 13.dp.toPx(), 0f), Size(26.dp.toPx(), 16.dp.toPx()), CornerRadius(5.dp.toPx()))
        for (side in listOf(-9.dp, 2.dp)) {
            drawRoundRect(ground, Offset(train + side.toPx(), 4.dp.toPx()), Size(7.dp.toPx(), 6.dp.toPx()), CornerRadius(1.5.dp.toPx()))
        }
        drawPath(Path().apply {
            moveTo(train - 5.dp.toPx(), 15.dp.toPx())
            lineTo(train + 5.dp.toPx(), 15.dp.toPx())
            lineTo(train, 23.dp.toPx())
            close()
        }, color)
    }
}

/** Moitié de ticket : deux encoches sur le bord de la découpe. */
private class TicketPartShape(private val cutAtBottom: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val corner = CornerRadius(8.dp.toPx())
        val none = CornerRadius.Zero
        val outer = if (cutAtBottom) corner else none
        val inner = if (cutAtBottom) none else corner
        val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), outer, outer, inner, inner)) }
        val cutY = if (cutAtBottom) size.height else 0f
        val notches = Path().apply {
            addOval(Rect(Offset(0f, cutY), 10.dp.toPx()))
            addOval(Rect(Offset(size.width, cutY), 10.dp.toPx()))
        }
        Outline.Generic(Path.combine(PathOperation.Difference, body, notches))
    }
}

/** Ticket en deux parties séparées par une ligne à détacher. */
@Composable
fun Ticket(color: Color, modifier: Modifier = Modifier, header: @Composable ColumnScope.() -> Unit, stub: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Surface(Modifier.fillMaxWidth(), shape = TicketPartShape(cutAtBottom = true), color = color, contentColor = Color.White) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = header)
        }
        Surface(Modifier.fillMaxWidth(), shape = TicketPartShape(cutAtBottom = false), color = SignBackground, contentColor = SignInk) {
            Box {
                Canvas(Modifier.fillMaxWidth().height(2.dp)) {
                    drawLine(SignInkMuted, Offset(18.dp.toPx(), 1.dp.toPx()), Offset(size.width - 18.dp.toPx(), 1.dp.toPx()), 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
                }
                Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = stub)
            }
        }
    }
}
