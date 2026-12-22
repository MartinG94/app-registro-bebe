package com.marting94.registrobebe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val pine = Color(0xFF205D51)
private val light = lightColorScheme(
    primary = pine, onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EFE5), onPrimaryContainer = Color(0xFF16463B),
    secondaryContainer = Color(0xFFD9EEE4), onSecondaryContainer = pine,
    background = Color(0xFFF9F9F5), surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF172F2B), onBackground = Color(0xFF172F2B),
    onSurfaceVariant = Color(0xFF536663), surfaceVariant = Color(0xFFEDF1EC),
    outline = Color(0xFF697C77), outlineVariant = Color(0xFFDEE5DE)
)
private val dark = darkColorScheme(
    primary = Color(0xFFA1DDC5), onPrimary = Color(0xFF103C32),
    primaryContainer = Color(0xFF275748), onPrimaryContainer = Color(0xFFD8F4E6),
    secondaryContainer = Color(0xFF316654), onSecondaryContainer = Color(0xFFC3F3DB),
    background = Color(0xFF101C1B), surface = Color(0xFF1D2B29),
    onSurface = Color(0xFFF2F6EF), onBackground = Color(0xFFF2F6EF),
    onSurfaceVariant = Color(0xFFC0CFC9), surfaceVariant = Color(0xFF2B3B38),
    outline = Color(0xFF9AAFA6), outlineVariant = Color(0xFF394A45)
)
@Composable fun DiaryTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light, content = content)
}

enum class Glyph(val path: String) {
    LOCK("M7 10V7A5 5 0 0 1 17 7V10M6 10H18Q20 10 20 12V19Q20 21 18 21H6Q4 21 4 19V12Q4 10 6 10M12 14V17"),
    SEARCH("M17 10A7 7 0 1 1 3 10A7 7 0 1 1 17 10M15 15L21 21"),
    CLOSE("M6 6L18 18M18 6L6 18"),
    HEALTH("M8 14.5V5A3 3 0 0 1 14 5V14.5A5 5 0 1 1 8 14.5ZM11 9V18M10 18A1 1 0 1 1 12 18A1 1 0 1 1 10 18M17 5H20M17 9H19M17 13H20"),
    AGENDA("M7 2V6M17 2V6M3 9H21M5 4H19Q21 4 21 6V19Q21 21 19 21H5Q3 21 3 19V6Q3 4 5 4ZM9 15H15M12 12V18"),
    VACCINE("M9 5L19 15M12 8L5 15V19H9L16 12M5 19L2 22M14 8L18 4M16 10L20 6M16 2L22 8M9 11L11 13M7 13L9 15"),
    CUSTOMIZE("M3 7H6M12 7H21M3 17H12M18 17H21M6 7A3 3 0 1 1 12 7A3 3 0 1 1 6 7M12 17A3 3 0 1 1 18 17A3 3 0 1 1 12 17"),
    MEDICINE("M4.5 19.5A5 5 0 0 1 4.5 12.5L12.5 4.5A5 5 0 0 1 19.5 11.5L11.5 19.5A5 5 0 0 1 4.5 19.5ZM8.5 8.5L15.5 15.5M14.5 7L16 5.8"),
    SLEEP("M20.8 14A9 9 0 1 1 10 3.2A7.5 7.5 0 0 0 20.8 14ZM17 2V8M14 5H20M21 8V11M19.5 9.5H22.5"),
    VOICE("M3 10V14M7 6V18M12 3V21M17 7V17M21 10V14"),
    OBSERVATION("M14 3H6Q4 3 4 5V19Q4 21 6 21H18Q20 21 20 19V13M8 15L9 11L18 2L21 5L12 14ZM16 4L19 7M8 18H15"),
    QUESTION("M5 19L3 22V6Q3 3 6 3H18Q21 3 21 6V16Q21 19 18 19H5ZM9 8A3 3 0 0 1 15 8Q15 10 12 11V12M12 15V15.2"),
    MILK("M4 2H20V6H4ZM5 6V18Q5 22 9 22H15Q19 22 19 18V6M12 9Q9 13 9 15A3 3 0 1 0 15 15Q15 13 12 9Z"),
    FRIDGE("M5 4Q5 2 7 2H17Q19 2 19 4V20H5ZM5 10H19M8 6V7M8 13V16M7 20V22M17 20V22"),
    SNOW("M12 2V22M9 4L12 7L15 4M9 20L12 17L15 20M3 7L21 17M3 17L21 7M6 5L7 9L3 10M18 19L17 15L21 14M3 14L7 15L6 19M21 10L17 9L18 5"),
    MOVE("M3 7H21M17 3L21 7L17 11M21 17H3M7 13L3 17L7 21"),
    DISCARD("M4 6H20M9 6V3H15V6M6 6L7 21H17L18 6M10 10V17M14 10V17"),
    BACKUP("M4 3H20Q21 3 21 4V8H3V4Q3 3 4 3ZM5 8V20Q5 21 6 21H18Q19 21 19 20V8M10 12H14"),
    RESTORE("M3 10A9 9 0 1 1 5 18M3 4V10H9M12 7V12L16 14"),
    UPDATE("M4 6A10 10 0 0 1 20 6M20 2V7H15M20 18A10 10 0 0 1 4 18M4 22V17H9M12 7V16M8 12L12 16L16 12"),
    VERIFIED("M12 2L21 6V12Q20 19 12 22Q4 19 3 12V6ZM8 12L11 15L16 9"),
    BOOKMARK("M6 3H18Q19 3 19 4V21L12 16L5 21V4Q5 3 6 3Z"),
    DOCUMENT("M5 2H14L19 7V22H5V2ZM14 2V8H19M9 12H15M9 16H15"),
    SHARE("M9 11L16 7M9 13L16 17M9 12A3 3 0 1 1 3 12A3 3 0 1 1 9 12M21 5A3 3 0 1 1 15 5A3 3 0 1 1 21 5M21 19A3 3 0 1 1 15 19A3 3 0 1 1 21 19"),
    CHART("M4 20H20M6 16V11M12 16V4M18 16V8"),
    GROWTH("M3 20H21M4 16L10 10L14 13L21 5M14 5H21V12M3 4H6M3 8H5M3 12H4"),
    INFO("M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12M12 16V11M12 8V8.2"),
    DOWN("M6 9L12 15L18 9"),
    UP("M6 15L12 9L18 15"),
    GRID("M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z"),
    HOME("M3 10L12 3L21 10V19Q21 21 19 21H15V14H9V21H5Q3 21 3 19Z"),
    CLOCK("M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12M12 7V12L15 14"),
    BOOK("M7 3H18Q20 3 20 5V21H7Q4 21 4 18V6Q4 3 7 3M4 18Q4 16 7 16H20M9 8H15M9 11H13"),
    CALENDAR("M5 5H19Q21 5 21 7V19Q21 21 19 21H5Q3 21 3 19V7Q3 5 5 5ZM7 3V7M17 3V7M3 10H21M8 14H9M12 14H13M16 14H17M8 17H9M12 17H13"),
    CAMERA("M5 7H7L9 4H15L17 7H19Q22 7 22 10V17Q22 20 19 20H5Q2 20 2 17V10Q2 7 5 7ZM16 13A4 4 0 1 1 8 13A4 4 0 1 1 16 13"),
    PHOTO("M5 3H19Q21 3 21 5V19Q21 21 19 21H5Q3 21 3 19V5Q3 3 5 3ZM3 17L8 12L12 16L16 11L21 16M10 8A1.5 1.5 0 1 1 7 8A1.5 1.5 0 1 1 10 8"),
    PREVIOUS("M15 6L9 12L15 18"),
    PERSON("M16 8A4 4 0 1 1 8 8A4 4 0 1 1 16 8M4 21V19Q4 15 12 15Q20 15 20 19V21"),
    BREAST("M12 2C10 6 5 10 5 14A7 7 0 0 0 19 14C19 10 14 6 12 2ZM12 17L9.4 14.5C7.6 12.5 10.3 10.8 12 12.6C13.7 10.8 16.4 12.5 14.6 14.5Z"),
    BOTTLE("M9 9H15Q17 9 17 12V19Q17 22 14 22H10Q7 22 7 19V12Q7 9 9 9ZM7 9V6H17V9H7M9 6L10.4 4V3A1.6 1.6 0 0 1 13.6 3V4L15 6M7 13H11M7 17H10"),
    PUMP("M4 3V12L11 9V6L4 3ZM11 7H15Q17 7 17 10V12M12 12H21V14H12ZM13 14V20Q13 22 15 22H18Q20 22 20 20V14M13 18H16M15 7L19 3H21"),
    DIAPER("M2 5H22V11C22 16 17 20 12 20C7 20 2 16 2 11ZM2 10Q9 10 9 19M22 10Q15 10 15 19M3 8H6M18 8H21"),
    NEXT("M9 6L15 12L9 18"),
    PAUSE("M9 6V18M15 6V18"),
    PLAY("M7 4L19 12L7 20Z"),
    PLUS("M12 4V20M4 12H20")
}

@Composable
fun Symbol(glyph: Glyph, size: Int = 24, color: Color = LocalContentColor.current) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

val Kind.glyph get() = Glyph.valueOf(name)
val Kind.colors get() = when (this) {
    Kind.BREAST -> Color(0xFFFCE3D8) to Color(0xFFA14831)
    Kind.BOTTLE -> Color(0xFFE8E4FC) to Color(0xFF615099)
    Kind.PUMP -> Color(0xFFD7EEE6) to Color(0xFF206453)
    Kind.DIAPER -> Color(0xFFFFEDC5) to Color(0xFF855816)
    Kind.SLEEP -> Color(0xFFE3E7FF) to Color(0xFF4A5292)
    Kind.MEDICINE -> Color(0xFFDAF1F2) to Color(0xFF196773)
    Kind.HEALTH -> Color(0xFFFBE4DE) to Color(0xFF993D30)
    Kind.VACCINE -> Color(0xFFEDE4FA) to Color(0xFF674697)
    Kind.OBSERVATION -> Color(0xFFFFE1E6) to Color(0xFF944159)
    Kind.QUESTION -> Color(0xFFDBECFC) to Color(0xFF315D87)
}

@Composable
fun KindBadge(kind: Kind, large: Boolean = false) {
    Surface(shape = RoundedCornerShape(if (large) 21.dp else 15.dp), color = kind.colors.first) {
        Box(Modifier.padding(if (large) 15.dp else 10.dp)) {
            Symbol(kind.glyph, if (large) 29 else 22, kind.colors.second)
        }
    }
}

@Composable
internal fun PageHeader(title: String, back: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back, modifier = Modifier.semantics { contentDescription = "Volver" }) {
            Symbol(Glyph.PREVIOUS)
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, fontWeight = FontWeight.Bold,
            fontSize = 23.sp, lineHeight = 27.sp, letterSpacing = (-0.5).sp)
    }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp)
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
fun Primary(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, action: () -> Unit) {
    Button(onClick = action, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp)) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Options(labels: List<String>, selected: String?, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { label ->
            FilterChip(selected = label == selected, onClick = { onSelect(label) },
                label = { Text(label, fontSize = 15.sp) }, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}
