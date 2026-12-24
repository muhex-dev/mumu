package com.muhex.mumu.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.muhex.mumu.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TodayGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, EXPANDED_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            TodayWidgetContent()
        }
    }

    @Composable
    private fun TodayWidgetContent() {
        val size = LocalSize.current
        val isExpanded = size.width >= EXPANDED_SIZE.width && size.height >= EXPANDED_SIZE.height
        val now = Date()
        val locale = Locale.getDefault()
        val currentTime = SimpleDateFormat("HH:mm", locale).format(now)
        val currentDate = SimpleDateFormat("MMMM d", locale).format(now)
        val currentDay = SimpleDateFormat("EEEE", locale).format(now)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(CardSurface)
                .cornerRadius(24.dp)
                .padding(if (isExpanded) 20.dp else 16.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = GlanceModifier
                        .width(4.dp)
                        .height(if (isExpanded) 34.dp else 28.dp)
                        .background(AccentColor)
                        .cornerRadius(2.dp)
                ) {}

                Spacer(GlanceModifier.width(12.dp))

                Column {
                    Text(
                        text = "HELLO",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = if (isExpanded) 13.sp else 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Text(
                        text = "WELCOME BACK",
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = if (isExpanded) 15.sp else 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(GlanceModifier.height(if (isExpanded) 12.dp else 8.dp))

            Text(
                text = "TODAY",
                style = TextStyle(
                    color = ColorProvider(TextPrimary),
                    fontSize = if (isExpanded) 52.sp else 38.sp,
                    fontWeight = FontWeight.Bold
                )
            )

            if (isExpanded) {
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = "Stay focused, move with intent, and make the day count.",
                    style = TextStyle(
                        color = ColorProvider(TextSecondary),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 2
                )
            }

            Spacer(GlanceModifier.defaultWeight())

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = currentTime,
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "  •  $currentDate · $currentDay",
                    style = TextStyle(
                        color = ColorProvider(TextSecondary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }

    companion object {
        private val COMPACT_SIZE = DpSize(180.dp, 110.dp)
        private val EXPANDED_SIZE = DpSize(280.dp, 160.dp)
        private val CardSurface = Color(0xA612121A)
        private val AccentColor = Color(0xFF7C6DFF)
        private val TextPrimary = Color.White
        private val TextSecondary = Color(0xB8FFFFFF)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayGlanceWidget()
}
