package com.example.dvd

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dvd.ui.theme.DvDTheme
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DvDTheme {
                MainScreen(
                    onRequestOverlayPermission = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        startActivityForResult(intent, 123)
                    },
                    onStartService = {
                        val intent = Intent(this, ScreenScannerService::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(intent)
                        } else {
                            startService(intent)
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onRequestOverlayPermission: () -> Unit, onStartService: () -> Unit) {
    val history = remember { ScanHistoryManager.history }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "NEURAL SCAN LOG",
                        fontWeight = FontWeight.Bold,
                        color = Color.Cyan
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(
                        0xFF001220
                    )
                )
            )
        },
        containerColor = Color(0xFF000B14)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Button(
                onClick = {
                    onRequestOverlayPermission()
                    onStartService()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BCD4))
            ) {
                Text("INITIALIZE FLOATING SCANNER", color = Color.Black)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                "RECENT ANALYSIS DATA",
                color = Color.Gray,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history.asReversed()) { record ->
                    HistoryItem(record)
                }
            }
        }
    }
}

@Composable
fun HistoryItem(record: ScanRecord) {
    val statusColor = if (record.isFake) Color(0xFFFF5252) else Color(0xFF69F0AE)
    val statusText = if (record.isFake) "AI GENERATED" else "AUTHENTIC"

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF001A2C)),
        shape = RoundedCornerShape(4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    record.videoId,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(record.timestamp, color = Color.Gray, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${record.percentage}%",
                    color = statusColor,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp
                )
                Text(
                    statusText,
                    color = statusColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

data class ScanRecord(
    val videoId: String,
    val timestamp: String,
    val percentage: Int,
    val isFake: Boolean
)

object ScanHistoryManager {
    val history = mutableStateListOf<ScanRecord>()
    private var scanCount = 0

    fun addScan(): ScanRecord {
        scanCount++
        val isFake = scanCount % 4 != 0
        val percentage = if (isFake) (75..99).random() else (1..15).random()
        val videoId = "SUBJ-${(100..999).random()}-${('A'..'Z').random()}${('A'..'Z').random()}"
        val timestamp = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault()).format(Date())

        val record = ScanRecord(videoId, timestamp, percentage, isFake)
        history.add(record)
        return record
    }

    fun isNextFake(): Boolean = (scanCount + 1) % 4 != 0
}
