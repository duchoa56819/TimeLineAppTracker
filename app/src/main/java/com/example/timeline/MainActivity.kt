package com.example.timeline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.timeline.ui.theme.TimeLineTheme
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val manualTaskViewModel: ManualTaskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TimeLineTheme {
                MainScreen(manualTaskViewModel)
            }
        }
    }
}

@Composable
fun MainScreen(viewModel: ManualTaskViewModel) {
    var selectedTab by remember { mutableStateOf(0) }
    
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Home, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.PlayArrow, contentDescription = "Tracker") },
                    label = { Text("Thủ công") },
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> DashboardScreen()
                1 -> ManualTrackerScreen(viewModel)
            }
        }
    }
}

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(AppUsageHelper.hasUsageStatsPermission(context)) }
    var usageStats by remember { mutableStateOf<List<AppUsageInfo>>(emptyList()) }
    var selectedInterval by remember { mutableStateOf(TimeInterval.DAY) }
    
    var selectedAppForChart by remember { mutableStateOf<AppUsageInfo?>(null) }
    var showTagDialogForApp by remember { mutableStateOf<AppUsageInfo?>(null) }
    var historicalData by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var isChartByCategory by remember { mutableStateOf(false) }

    // Load quyền
    LaunchedEffect(Unit) {
        hasPermission = AppUsageHelper.hasUsageStatsPermission(context)
    }

    // Load dữ liệu chung
    LaunchedEffect(hasPermission, selectedInterval) {
        if (hasPermission) {
            while (true) {
                usageStats = AppUsageHelper.getAppUsageStats(context, selectedInterval)
                delay(10000)
            }
        }
    }

    // Load dữ liệu biểu đồ khi đổi app, interval hoặc chế độ xem
    LaunchedEffect(selectedAppForChart, selectedInterval, isChartByCategory) {
        if (selectedInterval != TimeInterval.DAY) {
            if (selectedAppForChart != null) {
                val pkgName = if (isChartByCategory) null else selectedAppForChart!!.packageName
                val categoryName = if (isChartByCategory) selectedAppForChart!!.category else null
                historicalData = AppUsageHelper.getHistoricalAppUsage(context, pkgName, categoryName, selectedInterval)
            } else {
                historicalData = AppUsageHelper.getHistoricalAppUsage(context, null, null, selectedInterval)
            }
        }
    }

    val totalTimeMs = usageStats.sumOf { it.timeMs }
    val maxAppTime = usageStats.maxOfOrNull { it.timeMs } ?: 1L

    val displayTimeMs = if (selectedAppForChart != null) {
        if (selectedInterval == TimeInterval.DAY) {
            if (isChartByCategory) usageStats.filter { it.category == selectedAppForChart!!.category }.sumOf { it.timeMs }
            else selectedAppForChart!!.timeMs
        } else {
            historicalData.sumOf { it.second }
        }
    } else {
        if (selectedInterval == TimeInterval.DAY) totalTimeMs else historicalData.sumOf { it.second }
    }

    val totalHours = TimeUnit.MILLISECONDS.toHours(displayTimeMs)
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(displayTimeMs) % 60

    val intervalLabel = when(selectedInterval) {
        TimeInterval.DAY -> "hôm nay"
        TimeInterval.WEEK -> "tuần này"
        TimeInterval.MONTH -> "tháng này"
    }

    val targetLabel = if (selectedAppForChart == null) "Tất cả" else if (isChartByCategory) selectedAppForChart!!.category else selectedAppForChart!!.appName

    if (showTagDialogForApp != null) {
        TagSelectionDialog(
            appInfo = showTagDialogForApp!!,
            onDismiss = { showTagDialogForApp = null },
            onTagSelected = { newTag ->
                AppUsageHelper.updateAppCategory(context, showTagDialogForApp!!.packageName, newTag)
                // Cập nhật lại list hiện tại trên UI ngay lập tức
                usageStats = usageStats.map {
                    if (it.packageName == showTagDialogForApp!!.packageName) it.copy(category = newTag) else it
                }
                if (selectedAppForChart?.packageName == showTagDialogForApp!!.packageName) {
                    selectedAppForChart = selectedAppForChart?.copy(category = newTag)
                }
                showTagDialogForApp = null
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(top = 48.dp, bottom = 24.dp, start = 32.dp, end = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$targetLabel $intervalLabel",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${totalHours}h ${totalMinutes}m",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            TimeInterval.values().forEach { interval ->
                val label = when(interval) {
                    TimeInterval.DAY -> "Ngày"
                    TimeInterval.WEEK -> "Tuần"
                    TimeInterval.MONTH -> "Tháng"
                }
                val isSelected = selectedInterval == interval
                TextButton(
                    onClick = { 
                        selectedInterval = interval 
                        if (interval == TimeInterval.DAY) {
                            selectedAppForChart = null // Reset selection on DAY
                        }
                    },
                    colors = if (isSelected) ButtonDefaults.textButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) else ButtonDefaults.textButtonColors()
                ) {
                    Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            if (!hasPermission) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("TimeLine cần cấp quyền truy cập Dữ liệu sử dụng để hiển thị thời gian bạn dùng các ứng dụng khác.")
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { AppUsageHelper.requestUsageStatsPermission(context) }) {
                            Text("Mở Cài đặt cấp quyền")
                        }
                    }
                }
            } else {
                if (usageStats.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 80.dp)) {
                        
                        // Phần biểu đồ luôn hiển thị, thay đổi theo DAY / WEEK / MONTH
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    val showDonut = selectedInterval == TimeInterval.DAY || selectedAppForChart == null
                                    
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val titleText = if (showDonut) {
                                            "Phân bổ " + when(selectedInterval) {
                                                TimeInterval.DAY -> "hôm nay"
                                                TimeInterval.WEEK -> "tuần này"
                                                TimeInterval.MONTH -> "tháng này"
                                            }
                                        } else {
                                            if (isChartByCategory) "Biểu đồ Nhóm thẻ: ${selectedAppForChart!!.category}" else "Biểu đồ Ứng dụng: ${selectedAppForChart!!.appName}"
                                        }
                                        
                                        Text(
                                            text = titleText,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        
                                        TextButton(onClick = { isChartByCategory = !isChartByCategory }) {
                                            Text(if (isChartByCategory) "Xem theo App" else "Xem theo Thẻ")
                                        }
                                    }
                                    
                                    if (showDonut) {
                                        AnimatedDonutChart(
                                            data = usageStats,
                                            isChartByCategory = isChartByCategory,
                                            modifier = Modifier.fillMaxWidth().height(200.dp)
                                        )
                                        if (selectedInterval != TimeInterval.DAY) {
                                            Text(
                                                text = "Chạm vào một ứng dụng bên dưới để xem biểu đồ xu hướng (Trend).",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                    } else {
                                        SimpleBarChart(
                                            data = historicalData,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(150.dp)
                                        )
                                        Text(
                                            text = "Chạm lại vào ứng dụng để quay về biểu đồ phân bổ tổng quát.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        items(usageStats) { appInfo ->
                            val isSelectedForChart = appInfo.packageName == selectedAppForChart?.packageName
                            AppUsageItem(
                                appInfo = appInfo,
                                maxTimeMs = maxAppTime,
                                totalTimeMs = totalTimeMs,
                                isSelected = isSelectedForChart && selectedInterval != TimeInterval.DAY,
                                onClick = { 
                                    if (selectedInterval != TimeInterval.DAY) {
                                        if (selectedAppForChart?.packageName == appInfo.packageName) {
                                            selectedAppForChart = null
                                        } else {
                                            selectedAppForChart = appInfo
                                        }
                                    }
                                },
                                onTagClick = { showTagDialogForApp = appInfo }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedDonutChart(data: List<AppUsageInfo>, isChartByCategory: Boolean, modifier: Modifier = Modifier) {
    if (data.isEmpty() || data.sumOf { it.timeMs } == 0L) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("Chưa có dữ liệu", color = Color.Gray)
        }
        return
    }

    val grouped = if (isChartByCategory) {
        data.groupBy { it.category }.mapValues { it.value.sumOf { app -> app.timeMs } }
            .toList().sortedByDescending { it.second }
    } else {
        val topApps = data.take(4)
        val others = data.drop(4).sumOf { it.timeMs }
        val list = topApps.map { it.appName to it.timeMs }.toMutableList()
        if (others > 0) list.add("Khác" to others)
        list
    }

    val total = grouped.sumOf { it.second }
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
        Color(0xFF009688),
        Color(0xFFFF9800),
        Color.Gray
    )

    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(grouped) {
        animationPlayed = false
        delay(50)
        animationPlayed = true
    }

    val transition = updateTransition(targetState = animationPlayed, label = "donut")
    val sweepProgress by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 1200, easing = FastOutSlowInEasing) },
        label = "sweep"
    ) { if (it) 1f else 0f }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        // Biểu đồ
        Box(modifier = Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                var startAngle = -90f
                val strokeWidth = 32.dp.toPx()
                grouped.forEachIndexed { index, pair ->
                    val sweepAngle = (pair.second.toFloat() / total.toFloat()) * 360f
                    if (sweepAngle > 0) {
                        drawArc(
                            color = colors[index % colors.size],
                            startAngle = startAngle,
                            sweepAngle = sweepAngle * sweepProgress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                            size = Size(size.width, size.height)
                        )
                        startAngle += sweepAngle
                    }
                }
            }
        }
        
        // Chú thích (Legend)
        Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
            grouped.forEachIndexed { index, pair ->
                val percentage = (pair.second.toDouble() / total * 100)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(colors[index % colors.size]))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(text = pair.first, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(text = String.format("%.1f%%", percentage), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun SimpleBarChart(data: List<Pair<String, Long>>, modifier: Modifier = Modifier) {
    val maxUsage = data.maxOfOrNull { it.second } ?: 1L
    
    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(data) {
        animationPlayed = false
        delay(50)
        animationPlayed = true
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        data.forEachIndexed { index, (date, time) ->
            val targetHeightFraction = if (maxUsage > 0) time.toFloat() / maxUsage.toFloat() else 0f
            
            val heightFraction by animateFloatAsState(
                targetValue = if (animationPlayed) targetHeightFraction else 0f,
                animationSpec = tween(
                    durationMillis = 800, 
                    delayMillis = index * (400 / data.size.coerceAtLeast(1)), 
                    easing = FastOutSlowInEasing
                ),
                label = "barHeight"
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Container chứa thanh Bar (chiếm phần không gian còn lại trên Text)
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (data.size > 7) 0.8f else 0.5f)
                            .fillMaxHeight(heightFraction.coerceAtLeast(0.01f))
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                // Hiển thị ngày cho Tuần. Với tháng thì hiển thị cách ngày (ví dụ mỗi 5 ngày) để chữ không đè nhau.
                if (data.size <= 7 || index == 0 || index % 5 == 0 || index == data.size - 1) {
                    Text(
                        text = date.substringBefore('/'), 
                        fontSize = 10.sp, 
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // Giữ khoảng trống để các cột không bị lệch nhau
                    Text(text = " ", fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun TagSelectionDialog(appInfo: AppUsageInfo, onDismiss: () -> Unit, onTagSelected: (String) -> Unit) {
    val tags = listOf("MXH", "Chat", "Nghe Nhìn", "Game", "Công việc", "Học tập", "Tài chính", "Khác")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đổi nhãn cho ${appInfo.appName}") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                items(tags) { tag ->
                    TextButton(
                        onClick = { onTagSelected(tag) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tag, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
fun AppUsageItem(
    appInfo: AppUsageInfo, 
    maxTimeMs: Long, 
    totalTimeMs: Long, 
    isSelected: Boolean,
    onClick: () -> Unit,
    onTagClick: () -> Unit
) {
    val hours = TimeUnit.MILLISECONDS.toHours(appInfo.timeMs)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(appInfo.timeMs) % 60
    val targetProgress = if (maxTimeMs > 0) appInfo.timeMs.toFloat() / maxTimeMs.toFloat() else 0f
    
    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(targetProgress) {
        animationPlayed = false
        delay(100)
        animationPlayed = true
    }
    
    val progress by animateFloatAsState(
        targetValue = if (animationPlayed) targetProgress else 0f,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "progress"
    )
    
    val percentage = if (totalTimeMs > 0) (appInfo.timeMs.toDouble() / totalTimeMs * 100) else 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(packageName = appInfo.packageName, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appInfo.appName, 
                        fontWeight = FontWeight.SemiBold, 
                        fontSize = 16.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.clickable { onTagClick() }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text(
                                text = appInfo.category,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontSize = 11.sp
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit",
                                modifier = Modifier.size(12.dp).padding(start = 2.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = String.format("%.1f%%", percentage),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
        }
    }
}

@Composable
fun AppIcon(packageName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(packageName) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            bitmap = drawable.toBitmap(width = 120, height = 120).asImageBitmap()
        } catch (e: Exception) {
            // Ignore
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(8.dp))
        )
    } else {
        Box(modifier = modifier.clip(RoundedCornerShape(8.dp)).background(Color.LightGray))
    }
}

@Composable
fun ManualTrackerScreen(viewModel: ManualTaskViewModel) {
    val elapsedTime by viewModel.elapsedTime.collectAsState()
    val isRunning by viewModel.isRunning.collectAsState()

    val hours = elapsedTime / 3600
    val minutes = (elapsedTime % 3600) / 60
    val seconds = elapsedTime % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Đo thời gian công việc thủ công",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "(Tập thể dục, làm việc trên PC, đọc sách...)",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Card(
            modifier = Modifier
                .size(280.dp)
                .padding(16.dp),
            shape = RoundedCornerShape(140.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = String.format("%02d:%02d:%02d", hours, minutes, seconds),
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = { if (isRunning) viewModel.stopTimer() else viewModel.startTimer() },
                modifier = Modifier.height(56.dp).width(140.dp)
            ) {
                Text(if (isRunning) "Dừng lại" else "Bắt đầu", fontSize = 18.sp)
            }
            Button(
                onClick = { viewModel.resetTimer() },
                modifier = Modifier.height(56.dp).width(140.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Làm mới", fontSize = 18.sp)
            }
        }
    }
}