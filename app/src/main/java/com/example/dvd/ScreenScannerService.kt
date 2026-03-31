package com.example.dvd

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

class ScreenScannerService : LifecycleService(), ViewModelStoreOwner, SavedStateRegistryOwner {

    private lateinit var windowManager: WindowManager
    private var floatingView: ComposeView? = null
    private var overlayView: ComposeView? = null

    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        startForeground(1, createNotification())
        showFloatingIcon()
    }

    private fun createNotification(): Notification {
        val channelId = "scanner_svc"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Scanner Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Neural Scanner Active")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun showFloatingIcon() {
        floatingView = ComposeView(this).apply {
            setupOwner()
            setContent {
                var isScanning by remember { mutableStateOf(false) }
                var accentColor by remember { mutableStateOf(Color(0xFF00BCD4)) }

                FloatingScannerIcon(
                    isScanning = isScanning,
                    accentColor = accentColor,
                    onClick = {
                        if (!isScanning) {
                            isScanning = true
                            showScanOverlay {
                                isScanning = false
                                val lastScan = ScanHistoryManager.addScan()
                                accentColor =
                                    if (lastScan.isFake) Color(0xFFFF5252) else Color(0xFF69F0AE)

                                launchResetTimer { accentColor = Color(0xFF00BCD4) }
                            }
                        }
                    }
                )
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 300
        }

        windowManager.addView(floatingView, params)
    }

    private fun launchResetTimer(onReset: () -> Unit) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        handler.postDelayed({ onReset() }, 3000)
    }

    private fun showScanOverlay(onFinished: () -> Unit) {
        overlayView = ComposeView(this).apply {
            setupOwner()
            setContent {
                ScanningAnimation(onFinished = {
                    windowManager.removeView(overlayView)
                    overlayView = null
                    onFinished()
                })
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        windowManager.addView(overlayView, params)
    }

    private fun ComposeView.setupOwner() {
        setViewTreeLifecycleOwner(this@ScreenScannerService)
        setViewTreeViewModelStoreOwner(this@ScreenScannerService)
        setViewTreeSavedStateRegistryOwner(this@ScreenScannerService)
    }

    override fun onDestroy() {
        floatingView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        overlayView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        super.onDestroy()
    }
}

@Composable
fun FloatingScannerIcon(isScanning: Boolean, accentColor: Color, onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "alpha"
    )

    Box(
        modifier = Modifier
            .size(70.dp)
            .padding(8.dp)
            .drawWithContent {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = glowAlpha), Color.Transparent),
                        center = center,
                        radius = size.minDimension / 1.1f
                    )
                )
                drawContent()
            }
            .clip(CircleShape)
            .background(Color(0xFF001220))
            .border(2.dp, accentColor, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(28.dp)
        )

        if (isScanning) {
            val rotation by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
                label = "rotation"
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color.Cyan,
                    startAngle = rotation,
                    sweepAngle = 120f,
                    useCenter = false,
                    style = Stroke(width = 6f),
                    size = size
                )
            }
        }
    }
}

@Composable
fun ScanningAnimation(onFinished: () -> Unit) {
    val scanProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scanProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(2500, easing = LinearOutSlowInEasing)
        )
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridSize = 40.dp.toPx()
            val color = Color.Cyan.copy(alpha = 0.1f)
            for (x in 0..size.width.toInt() step gridSize.toInt()) {
                drawLine(color, Offset(x.toFloat(), 0f), Offset(x.toFloat(), size.height))
            }
            for (y in 0..size.height.toInt() step gridSize.toInt()) {
                drawLine(color, Offset(0f, y.toFloat()), Offset(size.width, y.toFloat()))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .offset(y = (scanProgress.value * 800).dp - 75.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Cyan.copy(alpha = 0.3f),
                            Color.Cyan,
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "NEURAL ANALYZING...",
                color = Color.Cyan,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = 4.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "FRAME-BY-FRAME EXTRACTION",
                color = Color.Cyan.copy(alpha = 0.6f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Light
            )
        }
    }
}
