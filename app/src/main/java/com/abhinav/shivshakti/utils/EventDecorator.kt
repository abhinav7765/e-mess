package com.abhinav.shivshakti.utils

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.prolificinteractive.materialcalendarview.CalendarDay
import com.prolificinteractive.materialcalendarview.DayViewDecorator
import com.prolificinteractive.materialcalendarview.DayViewFacade
import java.time.LocalDate


class EventDecorator(
    private val context: Context,
    private val color: Int, // Can still be used if needed
    private val date: LocalDate?
) : DayViewDecorator {

    @RequiresApi(Build.VERSION_CODES.O)
    override fun shouldDecorate(day: CalendarDay): Boolean {
        if (date == null) return false
        val targetDay = CalendarDay.from(date.year, date.monthValue - 1, date.dayOfMonth)
        return day == targetDay
    }

    override fun decorate(view: DayViewFacade) {
        view.addSpan(object : android.text.style.LineBackgroundSpan {
            override fun drawBackground(
                c: android.graphics.Canvas,
                p: android.graphics.Paint,
                left: Int,
                right: Int,
                top: Int,
                baseline: Int,
                bottom: Int,
                text: CharSequence,
                start: Int,
                end: Int,
                lnum: Int
            ) {
                val oldColor = p.color
                val density = context.resources.displayMetrics.density
                val radius = 21 * density // 20dp

                p.color = (color * (0.6)).toInt()
                c.drawCircle(
                    ((left + right) / 2).toFloat(),
                    ((top + bottom) / 2).toFloat(),
                    radius,
                    p
                )
                p.color = oldColor
            }
        })
    }

}
