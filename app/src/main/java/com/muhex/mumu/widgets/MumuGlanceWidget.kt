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
import androidx.glance.appwidget.updateAll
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MumuGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, EXPANDED_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            MumuWidgetContent()
        }
    }

    @Composable
    private fun MumuWidgetContent() {
        val size = LocalSize.current
        val isExpanded = size.width >= EXPANDED_SIZE.width && size.height >= EXPANDED_SIZE.height
        val now = Date()
        val locale = Locale.getDefault()
        val currentTime = SimpleDateFormat("HH:mm", locale).format(now)
        val calendar = Calendar.getInstance()
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val monthName = SimpleDateFormat("MMMM", locale).format(now)
        val suffix = when (dayOfMonth) {
            1, 21, 31 -> "st"
            2, 22 -> "nd"
            3, 23 -> "rd"
            else -> "th"
        }
        val currentDate = "$monthName $dayOfMonth$suffix"
        val currentDay = SimpleDateFormat("EEEE", locale).format(now).uppercase(locale)
        val headlineSize = if (isExpanded) 34.sp else 24.sp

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
                        .height(28.dp)
                        .background(Color.White)
                        .cornerRadius(2.dp)
                ) {}
                Spacer(GlanceModifier.width(10.dp))
                Column {
                    Text(
                        text = currentTime,
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = currentDate,
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(GlanceModifier.height(if (isExpanded) 12.dp else 8.dp))

            Column {
                Text(
                    text = "HAVE",
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = headlineSize,
                        fontWeight = FontWeight.Bold
                    )
                )

                Box(
                    modifier = GlanceModifier
                        .background(Color.White)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 8.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "A NICE",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF12121A)),
                            fontSize = headlineSize,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Text(
                    text = currentDay,
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = headlineSize,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            if (isExpanded) {
                Spacer(GlanceModifier.defaultWeight())
                Column {
                    Box(
                        modifier = GlanceModifier
                            .width(36.dp)
                            .height(3.dp)
                            .background(Color(0x88FFFFFF))
                            .cornerRadius(2.dp)
                    ) {}
                    Spacer(GlanceModifier.height(6.dp))
                    Text(
                        text = "Remember you asked for growth. Stay steady and enjoy the journey.",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }
            }
        }
    }

    companion object {
        private val COMPACT_SIZE = DpSize(180.dp, 110.dp)
        private val EXPANDED_SIZE = DpSize(280.dp, 160.dp)
        private val CardSurface = Color(0xA612121A)
        private val TextPrimary = Color.White
        private val TextSecondary = Color(0xB8FFFFFF)

        private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun forceUpdateAll(context: Context) {
            val appContext = context.applicationContext
            updateScope.launch {
                MumuGlanceWidget().updateAll(appContext)
            }
        }
    }
}

class MumuWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MumuGlanceWidget()
}
