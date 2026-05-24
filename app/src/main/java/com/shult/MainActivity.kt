package com.shult

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import com.shult.ui.theme.ShultTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            var settings by remember { mutableStateOf(loadSettings(context)) }
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }

            ShultTheme(darkTheme = darkTheme, dynamicColor = false) {
                SchulteApp(
                    settings = settings,
                    onSettingsChange = { next ->
                        settings = next
                        saveSettings(context, next)
                    }
                )
            }
        }
    }
}

private const val prefsName = "schulte_prefs"
private const val recordsKey = "records"
private const val defaultSizeKey = "default_size"
private const val fadeCompletedKey = "fade_completed"
private const val showTimerKey = "show_timer"
private const val themeModeKey = "theme_mode"
private val boardSizes = listOf(3, 4, 5, 6)

private enum class AppPage(val title: String) {
    Train("训练"),
    Records("成绩"),
    Settings("设置"),
    About("关于")
}

private enum class ThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色")
}

private data class TrainingRecord(
    val timestamp: Long,
    val boardSize: Int,
    val elapsedMs: Long,
    val misses: Int
)

private data class AppSettings(
    val defaultBoardSize: Int = 5,
    val fadeCompletedNumbers: Boolean = true,
    val showTimer: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SchulteApp(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    val records = remember { mutableStateListOf<TrainingRecord>().apply { addAll(loadRecords(context)) } }
    var currentPage by rememberSaveable { mutableStateOf(AppPage.Train) }
    var boardSize by rememberSaveable { mutableIntStateOf(settings.defaultBoardSize) }
    var restartToken by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            AppTopBar(
                page = currentPage,
                onBack = { currentPage = AppPage.Train },
                onOpenPage = { currentPage = it }
            )
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            AppBackground {
                when (currentPage) {
                    AppPage.Train -> SchulteGame(
                        boardSize = boardSize,
                        restartToken = restartToken,
                        settings = settings,
                        onRestart = { restartToken++ },
                        onRecordComplete = { record ->
                            records.add(0, record)
                            saveRecords(context, records)
                        }
                    )

                    AppPage.Records -> RecordsPage(
                        records = records,
                        initialBoardSize = boardSize,
                        onClearRecords = {
                            records.clear()
                            saveRecords(context, records)
                        }
                    )

                    AppPage.Settings -> SettingsPage(
                        settings = settings,
                        onSettingsChange = { next ->
                            if (boardSize != next.defaultBoardSize) {
                                boardSize = next.defaultBoardSize
                                restartToken++
                            }
                            onSettingsChange(next)
                        }
                    )

                    AppPage.About -> AboutPage()
                }
            }
        }
    }
}

@Composable
private fun AppBackground(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTopBar(
    page: AppPage,
    onBack: () -> Unit,
    onOpenPage: (AppPage) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    CenterAlignedTopAppBar(
        title = {
            Text(
                text = if (page == AppPage.Train) "舒尔特方格" else page.title,
                fontWeight = FontWeight.ExtraBold
            )
        },
        navigationIcon = {
            if (page != AppPage.Train) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回训练")
                }
            }
        },
        actions = {
            if (page == AppPage.Train) {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("成绩") },
                        leadingIcon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                        onClick = {
                            expanded = false
                            onOpenPage(AppPage.Records)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("设置") },
                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        onClick = {
                            expanded = false
                            onOpenPage(AppPage.Settings)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("关于") },
                        leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        onClick = {
                            expanded = false
                            onOpenPage(AppPage.About)
                        }
                    )
                }
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

@Composable
private fun SchulteGame(
    boardSize: Int,
    restartToken: Int,
    settings: AppSettings,
    onRestart: () -> Unit,
    onRecordComplete: (TrainingRecord) -> Unit
) {
    val totalCells = boardSize * boardSize
    var numbers by rememberSaveable(boardSize, restartToken) {
        mutableStateOf((1..totalCells).shuffled(Random(restartToken + boardSize)))
    }
    var nextNumber by rememberSaveable(boardSize, restartToken) { mutableIntStateOf(1) }
    var misses by rememberSaveable(boardSize, restartToken) { mutableIntStateOf(0) }
    var elapsedMs by rememberSaveable(boardSize, restartToken) { mutableLongStateOf(0L) }
    var startTimeMs by rememberSaveable(boardSize, restartToken) { mutableLongStateOf(0L) }
    var isRunning by rememberSaveable(boardSize, restartToken) { mutableStateOf(false) }
    var isFinished by rememberSaveable(boardSize, restartToken) { mutableStateOf(false) }
    var wrongNumber by rememberSaveable(boardSize, restartToken) { mutableIntStateOf(0) }
    var savedRecord by rememberSaveable(boardSize, restartToken) { mutableStateOf(false) }

    LaunchedEffect(isRunning, isFinished, startTimeMs) {
        while (isRunning && !isFinished) {
            elapsedMs = System.currentTimeMillis() - startTimeMs
            delay(40)
        }
    }

    LaunchedEffect(wrongNumber) {
        if (wrongNumber != 0) {
            delay(350)
            wrongNumber = 0
        }
    }

    val progress = (nextNumber - 1).toFloat() / totalCells
    val statusTitle = when {
        isFinished -> "完成训练"
        isRunning -> "寻找 $nextNumber"
        else -> "准备开始"
    }
    val statusText = if (isFinished) {
        "用时 ${formatElapsed(elapsedMs)}，误触 $misses 次，成绩已记录。"
    } else {
        "当前难度 ${boardSize}x$boardSize，按顺序点击到 $totalCells。"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TrainingStatus(
                title = statusTitle,
                subtitle = statusText,
                progress = progress
            )
        }
        item {
            StatsPanel(
                elapsed = if (settings.showTimer) formatElapsed(elapsedMs) else "--:--.-",
                nextNumber = nextNumber.coerceAtMost(totalCells),
                totalCells = totalCells,
                misses = misses,
                progress = progress
            )
        }
        item {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SchulteBoard(
                    boardSize = boardSize,
                    numbers = numbers,
                    nextNumber = nextNumber,
                    wrongNumber = wrongNumber,
                    fadeCompletedNumbers = settings.fadeCompletedNumbers,
                    enabled = !isFinished,
                    onNumberClick = { tapped ->
                        if (!isRunning) {
                            startTimeMs = System.currentTimeMillis() - elapsedMs
                            isRunning = true
                        }

                        if (tapped == nextNumber) {
                            if (nextNumber == totalCells) {
                                elapsedMs = System.currentTimeMillis() - startTimeMs
                                isRunning = false
                                isFinished = true
                                if (!savedRecord) {
                                    savedRecord = true
                                    onRecordComplete(
                                        TrainingRecord(
                                            timestamp = System.currentTimeMillis(),
                                            boardSize = boardSize,
                                            elapsedMs = elapsedMs,
                                            misses = misses
                                        )
                                    )
                                }
                            } else {
                                nextNumber++
                            }
                        } else {
                            misses++
                            wrongNumber = tapped
                        }
                    }
                )
            }
        }
        item {
            ActionBar(
                isFinished = isFinished,
                onRestart = onRestart,
                onShuffle = {
                    numbers = numbers.shuffled()
                    if (!isRunning && !isFinished) {
                        elapsedMs = 0
                        nextNumber = 1
                        misses = 0
                    }
                }
            )
        }
    }
}

@Composable
private fun RecordsPage(
    records: List<TrainingRecord>,
    initialBoardSize: Int,
    onClearRecords: () -> Unit
) {
    var selectedSize by rememberSaveable { mutableIntStateOf(initialBoardSize) }
    val filtered = records.filter { it.boardSize == selectedSize }.sortedBy { it.timestamp }
    val recent = filtered.takeLast(12)
    val best = filtered.minByOrNull { it.elapsedMs }
    val averageMs = filtered.takeLast(10).map { it.elapsedMs }.average().takeIf { !it.isNaN() }?.toLong()
    val trend = progressLabel(recent)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DifficultySelector(selectedSize = selectedSize, onSelected = { selectedSize = it })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryCard("最佳", best?.let { formatElapsed(it.elapsedMs) } ?: "--", Modifier.weight(1f))
                SummaryCard("近 10 平均", averageMs?.let { formatElapsed(it) } ?: "--", Modifier.weight(1f))
                SummaryCard("趋势", trend, Modifier.weight(1f))
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "最近 ${recent.size} 次用时",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (recent.size < 2) {
                        EmptyHint("完成至少 2 次 ${selectedSize}x$selectedSize 训练后显示趋势线。")
                    } else {
                        TrendChart(records = recent)
                    }
                }
            }
        }
        item {
            SectionTitle("最近记录")
        }
        if (filtered.isEmpty()) {
            item { EmptyHint("暂无 ${selectedSize}x$selectedSize 记录，先去训练页完成一局。") }
        } else {
            items(filtered.takeLast(8).reversed()) { record ->
                RecordRow(record = record)
            }
        }
        item {
            Button(
                onClick = onClearRecords,
                enabled = records.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text("清空全部成绩")
            }
        }
    }
}

@Composable
private fun SettingsPage(
    settings: AppSettings,
    onSettingsChange: (AppSettings) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SettingsCard(title = "外观") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSettingsChange(settings.copy(themeMode = mode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }
        item {
            SettingsCard(title = "默认难度") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    boardSizes.forEach { size ->
                        FilterChip(
                            selected = settings.defaultBoardSize == size,
                            onClick = { onSettingsChange(settings.copy(defaultBoardSize = size)) },
                            label = { Text("${size}x$size") }
                        )
                    }
                }
            }
        }
        item {
            SettingsCard(title = "训练反馈") {
                SwitchRow(
                    title = "弱化已完成数字",
                    subtitle = "打开后，已经点过的数字会降低视觉权重。",
                    checked = settings.fadeCompletedNumbers,
                    onCheckedChange = { onSettingsChange(settings.copy(fadeCompletedNumbers = it)) }
                )
                SwitchRow(
                    title = "显示计时器",
                    subtitle = "关闭后仍会记录真实成绩，只是在训练中隐藏时间。",
                    checked = settings.showTimer,
                    onCheckedChange = { onSettingsChange(settings.copy(showTimer = it)) }
                )
            }
        }
    }
}

@Composable
private fun AboutPage() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            InfoCard(
                title = "训练方式",
                body = "从 1 开始按顺序点击到最后一个数字。训练时尽量把视线稳定在方格中心，用余光搜索下一个目标。"
            )
        }
        item {
            InfoCard(
                title = "成绩说明",
                body = "成绩页按难度分别展示最近趋势。用时越短表示表现越好；误触会单独记录，便于判断速度和准确率是否平衡。"
            )
        }
        item {
            InfoCard(
                title = "设计",
                body = "界面采用 Material 3 和 Material Expressive 倾向的高对比色、圆润形态、清晰状态反馈，并避免提示目标格子位置。"
            )
        }
    }
}

@Composable
private fun AppHeader(headline: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = headline,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TrainingStatus(
    title: String,
    subtitle: String,
    progress: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun DifficultySelector(
    selectedSize: Int,
    onSelected: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        boardSizes.forEach { size ->
            val selected = selectedSize == size
            AssistChip(
                modifier = Modifier.weight(1f),
                onClick = { onSelected(size) },
                label = {
                    Text(
                        text = "${size}x$size",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                border = null,
                colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    labelColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun StatsPanel(
    elapsed: String,
    nextNumber: Int,
    totalCells: Int,
    misses: Int,
    progress: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatItem(label = "时间", value = elapsed, modifier = Modifier.weight(1f))
                StatItem(label = "下一个", value = "$nextNumber/$totalCells", modifier = Modifier.weight(1f))
                StatItem(label = "误触", value = "$misses", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SchulteBoard(
    boardSize: Int,
    numbers: List<Int>,
    nextNumber: Int,
    wrongNumber: Int,
    fadeCompletedNumbers: Boolean,
    enabled: Boolean,
    onNumberClick: (Int) -> Unit
) {
    val tileGap = if (boardSize >= 6) 6.dp else 8.dp
    LazyVerticalGrid(
        columns = GridCells.Fixed(boardSize),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        horizontalArrangement = Arrangement.spacedBy(tileGap),
        verticalArrangement = Arrangement.spacedBy(tileGap),
        userScrollEnabled = false
    ) {
        items(numbers, key = { it }) { number ->
            NumberTile(
                number = number,
                isDone = fadeCompletedNumbers && number < nextNumber,
                isWrong = number == wrongNumber,
                compact = boardSize >= 6,
                enabled = enabled,
                onClick = { onNumberClick(number) }
            )
        }
    }
}

@Composable
private fun NumberTile(
    number: Int,
    isDone: Boolean,
    isWrong: Boolean,
    compact: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val container by animateColorAsState(
        targetValue = when {
            isWrong -> MaterialTheme.colorScheme.errorContainer
            isDone -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.52f)
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "tileContainer"
    )
    val content by animateColorAsState(
        targetValue = when {
            isWrong -> MaterialTheme.colorScheme.onErrorContainer
            isDone -> MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.62f)
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "tileContent"
    )
    val scale by animateFloatAsState(
        targetValue = if (isWrong) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "tileScale"
    )

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .scale(scale)
            .clip(RoundedCornerShape(if (compact) 16.dp else 24.dp))
            .background(container)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(if (compact) 16.dp else 24.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = content
        )
    }
}

@Composable
private fun ActionBar(
    isFinished: Boolean,
    onRestart: () -> Unit,
    onShuffle: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimatedVisibility(visible = isFinished) {
            Text(
                text = "训练结束。换一个难度或重新开始，继续挑战注意力速度。",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                onClick = onRestart,
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(text = if (isFinished) "再来一局" else "重新开始")
            }
            FilledTonalButton(
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                onClick = onShuffle,
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(text = "换一盘")
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun TrendChart(records: List<TrainingRecord>) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val values = records.map { it.elapsedMs.toFloat() / 1000f }
    val minValue = values.minOrNull() ?: 0f
    val maxValue = values.maxOrNull() ?: 1f
    val range = max(1f, maxValue - minValue)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
    ) {
        val left = 16.dp.toPx()
        val right = size.width - 12.dp.toPx()
        val top = 18.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        val step = (right - left) / max(1, values.lastIndex)

        repeat(4) { i ->
            val y = top + (bottom - top) * i / 3f
            drawLine(outline, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
        }

        val points = values.mapIndexed { index, value ->
            val x = left + step * index
            val normalized = (value - minValue) / range
            val y = bottom - normalized * (bottom - top)
            Offset(x, y)
        }

        val path = Path().apply {
            points.forEachIndexed { index, point ->
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
        }
        drawPath(path, primary, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
        points.forEachIndexed { index, point ->
            drawCircle(if (index == points.lastIndex) secondary else primary, radius = 5.dp.toPx(), center = point)
        }
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint().apply {
                color = onSurface.toArgb()
                textSize = 11.dp.toPx()
                isAntiAlias = true
            }
            drawText("${"%.1f".format(maxValue)}s", left, top - 4.dp.toPx(), paint)
            drawText("${"%.1f".format(minValue)}s", left, bottom + 16.dp.toPx(), paint)
        }
    }
}

@Composable
private fun RecordRow(record: TrainingRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${record.boardSize}x${record.boardSize}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(formatTime(record.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(formatElapsed(record.elapsedMs), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text("误触 ${record.misses}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
}

private fun progressLabel(records: List<TrainingRecord>): String {
    if (records.size < 2) return "--"
    val last = records.last().elapsedMs
    val previous = records.dropLast(1).takeLast(3).map { it.elapsedMs }.average().toLong()
    val delta = last - previous
    if (kotlin.math.abs(delta) < 150) return "持平"
    return if (delta < 0) "进步 ${formatElapsed(-delta)}" else "退步 ${formatElapsed(delta)}"
}

private fun loadRecords(context: Context): List<TrainingRecord> {
    val raw = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).getString(recordsKey, "").orEmpty()
    return raw.split("\n")
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            val parts = line.split(",")
            if (parts.size != 4) return@mapNotNull null
            TrainingRecord(
                timestamp = parts[0].toLongOrNull() ?: return@mapNotNull null,
                boardSize = parts[1].toIntOrNull() ?: return@mapNotNull null,
                elapsedMs = parts[2].toLongOrNull() ?: return@mapNotNull null,
                misses = parts[3].toIntOrNull() ?: return@mapNotNull null
            )
        }
        .sortedByDescending { it.timestamp }
        .take(200)
}

private fun saveRecords(context: Context, records: List<TrainingRecord>) {
    val raw = records.take(200).joinToString("\n") {
        "${it.timestamp},${it.boardSize},${it.elapsedMs},${it.misses}"
    }
    context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        .edit()
        .putString(recordsKey, raw)
        .apply()
}

private fun loadSettings(context: Context): AppSettings {
    val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    return AppSettings(
        defaultBoardSize = prefs.getInt(defaultSizeKey, 5).coerceIn(3, 6),
        fadeCompletedNumbers = prefs.getBoolean(fadeCompletedKey, true),
        showTimer = prefs.getBoolean(showTimerKey, true),
        themeMode = prefs.getString(themeModeKey, ThemeMode.System.name)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.System
    )
}

private fun saveSettings(context: Context, settings: AppSettings) {
    context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        .edit()
        .putInt(defaultSizeKey, settings.defaultBoardSize)
        .putBoolean(fadeCompletedKey, settings.fadeCompletedNumbers)
        .putBoolean(showTimerKey, settings.showTimer)
        .putString(themeModeKey, settings.themeMode.name)
        .apply()
}

private fun formatElapsed(ms: Long): String {
    val totalTenths = ms / 100
    val minutes = totalTenths / 600
    val seconds = (totalTenths / 10) % 60
    val tenths = totalTenths % 10
    return "%d:%02d.%d".format(minutes, seconds, tenths)
}

private fun formatTime(timestamp: Long): String {
    return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))
}

@Preview(showBackground = true)
@Composable
private fun SchultePreview() {
    ShultTheme(dynamicColor = false) {
        SchulteApp(
            settings = AppSettings(),
            onSettingsChange = {}
        )
    }
}
