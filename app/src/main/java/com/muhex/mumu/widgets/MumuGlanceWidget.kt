package com.muhex.mumu.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            MumuWidgetContent()
        }
    }

    @Composable
    private fun MumuWidgetContent() {
        val currentTime = SimpleDateFormat("h mm a", Locale.getDefault()).format(Date()).lowercase()
        val calendar = Calendar.getInstance()
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date())
        val suffix = when (dayOfMonth) {
            1, 21, 31 -> "st"
            2, 22 -> "nd"
            3, 23 -> "rd"
            else -> "th"
        }
        val currentDate = "$monthName $dayOfMonth$suffix"
        val currentDay = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()).uppercase()

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color.Transparent)
                .padding(12.dp,4.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start
        ) {
            // Top Section: Time & Date with vertical bar
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = GlanceModifier
                        .width(5.dp)
                        .height(28.dp)
                        .background(Color.White)
                ) {}
                Spacer(GlanceModifier.width(4.dp))
                Column {
                    Text(
                        text = currentTime,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = currentDate,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(GlanceModifier.height(14.dp))

            // Greeting Section
            Column {
                Text(
                    text = "HAVE",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                
                Box(
                    modifier = GlanceModifier
                        .background(Color.White)
                        .padding(start = 2.dp, end = 4.dp)
                ) {
                    Text(
                        text = "A NICE",
                        style = TextStyle(
                            color = ColorProvider(Color.Black),
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Text(
                    text = currentDay,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            // Footer
            Column {
                Box(modifier = GlanceModifier.width(40.dp).height(4.dp).background(Color.White)) {}
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = "Remember you asked for growth.\nDon't be surprised\nwhen life challenges you",
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }

    companion object {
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
