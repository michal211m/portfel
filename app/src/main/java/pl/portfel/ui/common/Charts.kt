package pl.portfel.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.portfel.domain.model.MonthSummary
import java.time.format.TextStyle as JTextStyle

data class ChartSlice(val value: Long, val color: Int)

/**
 * Wykres pierścieniowy rysowany na Canvas (bez zewnętrznych bibliotek).
 * [description] trafia do semantyki – czytniki ekranu odczytują tekstowe podsumowanie wykresu.
 */
@Composable
fun DonutChart(slices: List<ChartSlice>, description: String, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.value }.toFloat()
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = description },
    ) {
        val strokeWidth = size.minDimension * 0.16f
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        val arcSize = Size(diameter, diameter)
        if (total <= 0f) {
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(strokeWidth))
            return@Canvas
        }
        var start = -90f
        slices.forEach { slice ->
            val sweep = slice.value / total * 360f
            drawArc(Color(slice.color), start, sweep - 0.6f, false, topLeft, arcSize, style = Stroke(strokeWidth))
            start += sweep
        }
    }
}

/** Wykres słupkowy: przychody i wydatki w kolejnych miesiącach. */
@Composable
fun IncomeExpenseBarChart(months: List<MonthSummary>, description: String, modifier: Modifier = Modifier) {
    val incomeColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = labelColor)
    Box(modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(200.dp)) {
            val labelHeight = 20.dp.toPx()
            val chartHeight = size.height - labelHeight
            val max = months.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1) ?: 1
            val groupWidth = size.width / months.size.coerceAtLeast(1)
            val barWidth = groupWidth * 0.3f
            months.forEachIndexed { index, m ->
                val x = index * groupWidth + groupWidth * 0.15f
                val incomeH = chartHeight * m.incomeMinor / max
                val expenseH = chartHeight * m.expenseMinor / max
                val radius = CornerRadius(4.dp.toPx())
                drawRoundRect(incomeColor, Offset(x, chartHeight - incomeH), Size(barWidth, incomeH), radius)
                drawRoundRect(expenseColor, Offset(x + barWidth + 2.dp.toPx(), chartHeight - expenseH), Size(barWidth, expenseH), radius)
                val label = m.month.month.getDisplayName(JTextStyle.SHORT_STANDALONE, PL)
                val layout = measurer.measure(label, labelStyle)
                drawText(layout, topLeft = Offset(index * groupWidth + (groupWidth - layout.size.width) / 2, chartHeight + 4.dp.toPx()))
            }
        }
    }
}
