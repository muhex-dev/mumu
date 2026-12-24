package com.muhex.mumu

import android.appwidget.AppWidgetManager
import com.muhex.mumu.widgets.WidgetSlotModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSlotModelTest {

    @Test
    fun isValidWidgetId_rejectsInvalidId() {
        assertFalse(WidgetSlotModel.isValidWidgetId(AppWidgetManager.INVALID_APPWIDGET_ID))
    }

    @Test
    fun isValidWidgetId_acceptsPositiveIds() {
        assertTrue(WidgetSlotModel.isValidWidgetId(1))
        assertTrue(WidgetSlotModel.isValidWidgetId(42))
    }

    @Test
    fun defaults_matchExpectedValues() {
        val slot = WidgetSlotModel(widgetId = 7)
        assertEquals(7, slot.widgetId)
        assertEquals(180, slot.heightDp)
        assertEquals(0, slot.position)
    }

    @Test
    fun copy_updatesPositionWithoutMutatingOriginal() {
        val original = WidgetSlotModel(widgetId = 5, heightDp = 220, position = 0)
        val moved = original.copy(position = 2)
        assertEquals(0, original.position)
        assertEquals(2, moved.position)
        assertEquals(220, moved.heightDp)
    }
}
