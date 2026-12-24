package com.muhex.mumu.widgets

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import kotlin.math.*

// ── Design tokens ─────────────────────────────────────────────────────────────
private val AccentColor  = Color(0xFF7C6DFF)
private val DangerColor  = Color(0xFFFF5C5C)
private val HandleColor  = Color(0xCCFFFFFF)
private val OverlayColor = Color(0xCC000000)
private val TextPrimary  = Color.White
private val TextMuted    = Color(0x99FFFFFF)
private val SurfaceColor = Color(0x22FFFFFF)

private enum class EditMode { NONE, EDITING }

@Composable
fun WidgetStackScreen(
    widgetHostManager: WidgetHostManager,
    onAddWidget: () -> Unit,
    onEnterPositioning: () -> Unit,
    recomposeKey: Int = 0,
    initialIndex: Int = 0
) {
    val context = LocalContext.current

    var slots by remember(recomposeKey) {
        mutableStateOf(widgetHostManager.pruneOrphanedSlots())
    }
    var currentIndex by remember(recomposeKey) { mutableIntStateOf(initialIndex) }
    var editMode     by remember { mutableStateOf(EditMode.NONE) }
    var showIndicators by remember { mutableStateOf(false) }
    val isPagerAnimating = remember { mutableStateOf(false) }

    // Track rendered container size for size reporting
    var containerWidthPx  by remember { mutableIntStateOf(0) }
    var containerHeightPx by remember { mutableIntStateOf(0) }

    // Latest state refs read by listeners installed once in AndroidView.factory
    val currentSlots by rememberUpdatedState(slots)
    val currentIndexState by rememberUpdatedState(currentIndex)
    val currentEditMode by rememberUpdatedState(editMode)
    val currentWidthPx by rememberUpdatedState(containerWidthPx)
    val currentHeightPx by rememberUpdatedState(containerHeightPx)
    val currentHostManager by rememberUpdatedState(widgetHostManager)

    val dimAlpha by animateFloatAsState(
        targetValue = if (editMode != EditMode.NONE) 0.6f else 0f,
        animationSpec = tween(300), label = "dim"
    )

    LaunchedEffect(slots.size) {
        if (currentIndex >= slots.size && slots.isNotEmpty())
            currentIndex = slots.size - 1
        if (slots.isEmpty()) editMode = EditMode.NONE
    }

    // Re-report size to current widget whenever container size changes
    LaunchedEffect(containerWidthPx, containerHeightPx) {
        val slot = slots.getOrNull(currentIndex) ?: return@LaunchedEffect
        if (containerWidthPx > 0 && containerHeightPx > 0) {
            widgetHostManager.updateWidgetSize(
                slot.widgetId, containerWidthPx, containerHeightPx
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        if (slots.isEmpty()) {
            EmptyWidgetState(onAddWidget = onAddWidget)
            return@Box
        }

        // ── Two-layer AndroidView pager ───────────────────────────────────────
        AndroidView(
            factory = { ctx ->
                val viewConfig = ViewConfiguration.get(ctx)
                val touchSlop = viewConfig.scaledTouchSlop.toFloat()
                val minFlingVelocity = viewConfig.scaledMinimumFlingVelocity.toFloat()
                val minFlingDistance = 50f * ctx.resources.displayMetrics.density

                val widgetContainer = android.widget.FrameLayout(ctx).apply {
                    id = View.generateViewId()
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    val padPx = (8 * ctx.resources.displayMetrics.density).toInt()
                    setPadding(padPx, padPx, padPx, padPx)
                    clipToPadding = false
                }

                val touchOverlay = View(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }

                val root = android.widget.FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addView(widgetContainer)
                    addView(touchOverlay)
                }

                // Install global layout listener once and clean it up in onRelease
                val layoutListener = ViewTreeObserver.OnGlobalLayoutListener {
                    val w = root.width
                    val h = root.height
                    if (w > 0 && h > 0 && (w != currentWidthPx || h != currentHeightPx)) {
                        containerWidthPx = w
                        containerHeightPx = h

                        val slot = currentSlots.getOrNull(currentIndexState)
                        if (slot != null) {
                            currentHostManager.updateWidgetSize(slot.widgetId, w, h)
                        }
                        val hostView = widgetContainer.getChildAt(0)
                        if (hostView != null) {
                            reportSizeToHostView(
                                hostView, w, h,
                                widgetContainer.paddingLeft,
                                widgetContainer.paddingTop
                            )
                        }
                    }
                }
                root.viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
                root.tag = layoutListener

                // Install gesture detector & touch listener once
                var startX = 0f
                var startY = 0f
                var isHorizontalPaging = false
                var isChildScrolling = false
                var longHandled = false

                val gd = GestureDetector(ctx,
                    object : GestureDetector.SimpleOnGestureListener() {
                        override fun onDown(e: MotionEvent) = true

                        override fun onLongPress(e: MotionEvent) {
                            longHandled = true
                            editMode = if (currentEditMode == EditMode.NONE)
                                EditMode.EDITING else EditMode.NONE
                            root.performHapticFeedback(
                                android.view.HapticFeedbackConstants.LONG_PRESS
                            )
                        }

                        override fun onFling(
                            e1: MotionEvent?, e2: MotionEvent,
                            velocityX: Float, velocityY: Float
                        ): Boolean {
                            if (currentEditMode != EditMode.NONE) {
                                editMode = EditMode.NONE
                                return true
                            }
                            val activeSlots = currentSlots
                            if (e1 == null || activeSlots.size <= 1) return false
                            val dx = e1.x - e2.x
                            val dy = e1.y - e2.y
                            if (abs(dx) > abs(dy) * 2f &&
                                abs(dx) > minFlingDistance &&
                                abs(velocityX) > minFlingVelocity
                            ) {
                                val activeIndex = currentIndexState
                                val goNext = dx > 0
                                val newIdx = if (goNext) {
                                    (activeIndex + 1) % activeSlots.size
                                } else if (activeIndex <= 0) {
                                    activeSlots.size - 1
                                } else {
                                    activeIndex - 1
                                }

                                if (!isPagerAnimating.value) {
                                    showIndicators = true
                                    animatePagerTransition(
                                        root = root,
                                        widgetContainer = widgetContainer,
                                        newIndex = newIdx,
                                        isNext = goNext,
                                        slots = activeSlots,
                                        widgetHostManager = currentHostManager,
                                        context = ctx,
                                        animatingState = isPagerAnimating
                                    ) {
                                        currentIndex = newIdx
                                        showIndicators = false
                                        widgetContainer.post {
                                            val newSlot = currentSlots.getOrNull(newIdx)
                                            if (newSlot != null && currentWidthPx > 0) {
                                                currentHostManager.updateWidgetSize(
                                                    newSlot.widgetId,
                                                    currentWidthPx,
                                                    currentHeightPx
                                                )
                                            }
                                        }
                                    }
                                }
                                return true
                            }
                            return false
                        }
                    }
                )

                touchOverlay.setOnTouchListener { v, event ->
                    gd.onTouchEvent(event)
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.x
                            startY = event.y
                            isHorizontalPaging = false
                            isChildScrolling = false
                            longHandled = false
                            if (currentEditMode == EditMode.NONE) {
                                widgetContainer.dispatchTouchEvent(event)
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = abs(event.x - startX)
                            val dy = abs(event.y - startY)
                            if (!isHorizontalPaging && !isChildScrolling &&
                                (dx > touchSlop || dy > touchSlop)
                            ) {
                                if (dx > dy * 1.5f && currentSlots.size > 1) {
                                    isHorizontalPaging = true
                                    showIndicators = true
                                    val cancel = MotionEvent.obtain(event).apply {
                                        action = MotionEvent.ACTION_CANCEL
                                    }
                                    widgetContainer.dispatchTouchEvent(cancel)
                                    cancel.recycle()
                                } else {
                                    isChildScrolling = true
                                }
                            }
                            if (isChildScrolling && currentEditMode == EditMode.NONE) {
                                widgetContainer.dispatchTouchEvent(event)
                            }
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!isPagerAnimating.value) showIndicators = false
                            if (!isHorizontalPaging && !longHandled &&
                                currentEditMode == EditMode.NONE
                            ) {
                                widgetContainer.dispatchTouchEvent(event)
                                v.performClick()
                            }
                            isHorizontalPaging = false
                            isChildScrolling = false
                            longHandled = false
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            if (!isPagerAnimating.value) showIndicators = false
                            isHorizontalPaging = false
                            isChildScrolling = false
                            widgetContainer.dispatchTouchEvent(event)
                        }
                    }
                    true
                }

                root
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),           // breathing room so glow isn't clipped
            update = { root ->
                val widgetContainer = root.getChildAt(0) as android.widget.FrameLayout
                if (isPagerAnimating.value) return@AndroidView

                val slot = slots.getOrNull(currentIndex)
                val desiredWidgetId = slot?.widgetId
                val displayedWidgetId = widgetContainer.tag as? Int
                if (displayedWidgetId == desiredWidgetId && widgetContainer.childCount > 0) {
                    return@AndroidView
                }

                widgetContainer.removeAllViews()
                widgetContainer.tag = desiredWidgetId

                if (slot != null) {
                    val info = widgetHostManager.getProviderInfo(slot.widgetId)
                    if (info == null) {
                        widgetContainer.addView(buildUnavailableView(context))
                    } else {
                        try {
                            val hostView = widgetHostManager.createHostView(slot.widgetId, info)
                            hostView.layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )

                            // AppWidgetProviderInfo minWidth/minHeight are already in pixels
                            hostView.minimumWidth  = info.minWidth
                            hostView.minimumHeight = info.minHeight

                            widgetContainer.addView(hostView)

                            widgetContainer.post {
                                val w = widgetContainer.width
                                val h = widgetContainer.height
                                if (w > 0 && h > 0) {
                                    widgetHostManager.updateWidgetSize(slot.widgetId, w, h)
                                    reportSizeToHostView(
                                        hostView, w, h,
                                        widgetContainer.paddingLeft,
                                        widgetContainer.paddingTop
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("WidgetStack", "createHostView: ${e.message}")
                            widgetContainer.addView(buildUnavailableView(context))
                        }
                    }
                }
            },
            onRelease = { root ->
                val listener = root.tag as? ViewTreeObserver.OnGlobalLayoutListener
                if (listener != null && root.viewTreeObserver.isAlive) {
                    root.viewTreeObserver.removeOnGlobalLayoutListener(listener)
                }
                root.tag = null
                isPagerAnimating.value = false
            }
        )

        // ── Dim overlay ───────────────────────────────────────────────────────
        if (dimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(dimAlpha)
                    .background(OverlayColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        editMode = EditMode.NONE
                    }
            )
        }

        // ── Edit mode — action buttons ────────────────────────────────────────
        AnimatedVisibility(
            visible = editMode == EditMode.EDITING,
            enter = fadeIn(tween(220)) + scaleIn(
                initialScale = 0.75f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness    = Spring.StiffnessMedium
                )
            ),
            exit  = fadeOut(tween(160)) + scaleOut(targetScale = 0.75f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val currentSlot = slots.getOrNull(currentIndex)
            Column(
                modifier = Modifier
                    .widthIn(min = 248.dp, max = 320.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xC214141A))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Widget name label
                val info = currentSlot?.let {
                    widgetHostManager.getProviderInfo(it.widgetId)
                }
                val widgetLabel = remember(info?.provider) {
                    if (info == null) "" else try {
                        context.packageManager.getApplicationLabel(
                            context.packageManager.getApplicationInfo(info.provider.packageName, 0)
                        ).toString()
                    } catch (_: Exception) {
                        info.loadLabel(context.packageManager)
                    }
                }
                if (widgetLabel.isNotEmpty()) {
                    Text(
                        widgetLabel,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    )
                }

                // Dot indicator showing which widget we're on
                if (slots.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        slots.forEachIndexed { i, _ ->
                            Box(
                                Modifier
                                    .size(width = if (i == currentIndex) 16.dp else 5.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (i == currentIndex) Color.White
                                        else Color.White.copy(0.32f)
                                    )
                            )
                        }
                    }
                }

                // Remove + Add row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditActionButton(
                        icon    = Icons.Default.Close,
                        label   = "Remove",
                        color   = DangerColor,
                        onClick = {
                            if (currentSlot != null) {
                                editMode = EditMode.NONE
                                slots = widgetHostManager.removeSlot(currentSlot.widgetId)
                            }
                        }
                    )
                    EditActionButton(
                        icon    = Icons.Default.Add,
                        label   = "Add",
                        color   = AccentColor,
                        onClick = {
                            editMode = EditMode.NONE
                            onAddWidget()
                        }
                    )
                }

                // Position & Size pill
                Surface(
                    onClick = onEnterPositioning,
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.OpenWith,
                            contentDescription = "Position & Size",
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Position & Size",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        )
                    }
                }
            }
        }

        // ── Edit mode — hint ──────────────────────────────────────────────────
        AnimatedVisibility(
            visible = editMode == EditMode.EDITING,
            enter = fadeIn(tween(300)),
            exit  = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x9912121A))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    "Tap outside to dismiss",
                    color = TextPrimary.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    letterSpacing = 0.3.sp
                )
            }
        }

        // ── Page dots (normal mode only) ──────────────────────────────────────
        AnimatedVisibility(
            visible = slots.size > 1 && editMode == EditMode.NONE && showIndicators,
            enter = fadeIn(),
            exit = fadeOut(tween(800)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x7A12121A))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                slots.forEachIndexed { index, _ ->
                    val isActive = index == currentIndex
                    val animatedWidth by animateDpAsState(
                        targetValue = if (isActive) 18.dp else 6.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                        label = "dotWidth"
                    )
                    Box(
                        Modifier
                            .size(width = animatedWidth, height = 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Color.White.copy(alpha = if (isActive) 1.0f else 0.32f)
                            )
                    )
                }
            }
        }
    }
}

// ── Report size directly to the AppWidgetHostView ─────────────────────────────
// This is the second layer of size reporting — directly on the View itself.
// Needed because some widgets (KWGT, clock widgets) read their own view size.

private fun reportSizeToHostView(
    hostView: View,
    containerW: Int,
    containerH: Int,
    paddingH: Int,
    paddingV: Int
) {
    try {
        val netW = (containerW - paddingH * 2).coerceAtLeast(40)
        val netH = (containerH - paddingV * 2).coerceAtLeast(40)

        hostView.measure(
            View.MeasureSpec.makeMeasureSpec(netW, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(netH, View.MeasureSpec.EXACTLY)
        )
        hostView.layout(paddingH, paddingV, paddingH + netW, paddingV + netH)
    } catch (e: Exception) {
        Log.e("WidgetStack", "reportSizeToHostView: ${e.message}")
    }
}

// ── Unavailable widget placeholder ────────────────────────────────────────────

private fun buildUnavailableView(context: android.content.Context): View {
    val density = context.resources.displayMetrics.density
    val bg = android.graphics.drawable.GradientDrawable().apply {
        setColor(android.graphics.Color.argb(148, 20, 20, 26))
        cornerRadius = 28f * density
        setStroke((0.75f * density).toInt().coerceAtLeast(1), android.graphics.Color.argb(42, 255, 255, 255))
    }
    return android.widget.TextView(context).apply {
        text = "Widget unavailable"
        setTextColor(android.graphics.Color.argb(200, 255, 255, 255))
        gravity = android.view.Gravity.CENTER
        textSize = 13f
        background = bg
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }
}

// ── 3D cube transition ────────────────────────────────────────────────────────

private fun animatePagerTransition(
    root: android.widget.FrameLayout,
    widgetContainer: android.widget.FrameLayout,
    newIndex: Int,
    isNext: Boolean,
    slots: List<WidgetSlotModel>,
    widgetHostManager: WidgetHostManager,
    context: android.content.Context,
    animatingState: MutableState<Boolean>,
    onDone: () -> Unit
) {
    if (animatingState.value) return
    animatingState.value = true

    val oldView = widgetContainer.getChildAt(0) ?: run {
        animatingState.value = false; return
    }
    val slot = slots.getOrNull(newIndex) ?: run {
        animatingState.value = false; return
    }
    val info = widgetHostManager.getProviderInfo(slot.widgetId) ?: run {
        animatingState.value = false; return
    }

    val newView = try {
        widgetHostManager.createHostView(slot.widgetId, info).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    } catch (e: Exception) {
        Log.e("WidgetStack", "transition: ${e.message}")
        animatingState.value = false; return
    }

    widgetContainer.addView(newView)

    // Report size to incoming widget immediately
    widgetContainer.post {
        val w = widgetContainer.width; val h = widgetContainer.height
        if (w > 0 && h > 0) {
            widgetHostManager.updateWidgetSize(slot.widgetId, w, h)
            reportSizeToHostView(
                newView, w, h,
                widgetContainer.paddingLeft,
                widgetContainer.paddingTop
            )
        }
    }

    val w = root.width.toFloat(); val h = root.height.toFloat()
    val cam = 8000f * context.resources.displayMetrics.density
    val dur = 600L
    val interp = FastOutSlowInInterpolator()

    oldView.cameraDistance = cam; newView.cameraDistance = cam
    oldView.pivotX = if (isNext) w else 0f; oldView.pivotY = h / 2f
    newView.pivotX = if (isNext) 0f else w; newView.pivotY = h / 2f
    newView.translationX = if (isNext) w else -w
    newView.rotationY = if (isNext) 90f else -90f
    newView.alpha = 0f; newView.scaleX = 0.9f; newView.scaleY = 0.9f

    var finished = false
    fun finishTransition(cancelled: Boolean) {
        if (finished) return
        finished = true
        oldView.animate().setListener(null)
        widgetContainer.removeView(oldView)
        oldView.rotationY = 0f; oldView.translationX = 0f
        oldView.alpha = 1f; oldView.scaleX = 1f; oldView.scaleY = 1f
        newView.rotationY = 0f; newView.translationX = 0f
        newView.alpha = 1f; newView.scaleX = 1f; newView.scaleY = 1f
        widgetContainer.tag = slot.widgetId
        animatingState.value = false
        if (!cancelled) onDone()
    }

    oldView.animate()
        .rotationY(if (isNext) -90f else 90f)
        .translationX(if (isNext) -w else w)
        .alpha(0f).scaleX(0.9f).scaleY(0.9f)
        .setDuration(dur).setInterpolator(interp)
        .setListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                finishTransition(cancelled = false)
            }
            override fun onAnimationCancel(animation: Animator) {
                finishTransition(cancelled = true)
            }
        }).start()

    newView.animate()
        .rotationY(0f).translationX(0f)
        .alpha(1f).scaleX(1f).scaleY(1f)
        .setDuration(dur).setInterpolator(interp).start()
}

// ── Edit action button ────────────────────────────────────────────────────────

@Composable
private fun EditActionButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = color.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            label,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp
        )
    }
}

// ── Empty state ───────────────────────────────────────────────────────────────

@Composable
private fun EmptyWidgetState(onAddWidget: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0x9414141A))
                .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                onClick = onAddWidget,
                shape = CircleShape,
                color = AccentColor.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, AccentColor.copy(alpha = 0.55f)),
                modifier = Modifier.size(58.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Widget",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Widget Stack",
                color = TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Add widgets here and swipe between them.\nLong-press anytime to edit or resize.",
                color = TextMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(22.dp))
            Surface(
                onClick = onAddWidget,
                shape = RoundedCornerShape(16.dp),
                color = AccentColor,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Add Widget",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        }
    }
}
