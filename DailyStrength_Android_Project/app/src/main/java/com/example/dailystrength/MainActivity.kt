package com.example.dailystrength

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.example.dailystrength.data.AppDatabase
import com.example.dailystrength.data.Workout
import com.example.dailystrength.notifications.ReminderWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Bg = Color(0xFF0B0B16)
private val Panel = Color(0xFF19182B)
private val Purple = Color(0xFF9B5CFF)
private val Cyan = Color(0xFF36E0D0)
private val Muted = Color(0xFFAAA6C5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.get(this).workoutDao()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                StrengthViewModel(dao) as T
        }
        setContent {
            val vm: StrengthViewModel = viewModel(factory = factory)
            DailyStrengthApp(vm)
        }
    }
}

class StrengthViewModel(private val dao: com.example.dailystrength.data.WorkoutDao) : ViewModel() {
    val workouts = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var todayWorkout by mutableStateOf<Workout?>(null)
        private set
    var goals by mutableStateOf(Goals())
        private set

    init {
        viewModelScope.launch {
            todayWorkout = dao.getByDate(LocalDate.now().toString())
        }
    }

    fun save(workout: Workout) {
        viewModelScope.launch {
            dao.upsert(workout)
            todayWorkout = dao.getByDate(LocalDate.now().toString())
        }
    }

    fun setGoals(newGoals: Goals) { goals = newGoals }
}

data class Goals(val pushups: Int = 12, val squats: Int = 15, val abs: Int = 12, val plank: Int = 20)

@Composable
fun DailyStrengthApp(vm: StrengthViewModel) {
    var tab by remember { mutableStateOf(0) }
    val workouts by vm.workouts.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Purple, secondary = Cyan, background = Bg, surface = Panel,
            onBackground = Color.White, onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.Bolt, null) }, label = { Text("Сегодня") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.BarChart, null) }, label = { Text("Статистика") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 },
                        icon = { Icon(Icons.Default.Notifications, null) }, label = { Text("Напоминания") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(vm, workouts, Modifier.padding(padding))
                1 -> StatsScreen(workouts, Modifier.padding(padding))
                else -> ReminderScreen(
                    modifier = Modifier.padding(padding),
                    onEnable = { hour, minute ->
                        if (Build.VERSION.SDK_INT >= 33) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        ReminderWorker.schedule(context, hour, minute)
                    },
                    onDisable = { ReminderWorker.disable(context) }
                )
            }
        }
    }
}

@Composable
fun Header() {
    Column(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 12.dp)) {
        Text("DAILY STRENGTH", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Text("BUILD YOUR NEXT LEVEL  //  TRAIN SMART", color = Cyan, fontSize = 10.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
fun HomeScreen(vm: StrengthViewModel, workouts: List<Workout>, modifier: Modifier = Modifier) {
    val today = LocalDate.now().toString()
    val saved = workouts.firstOrNull { it.date == today }
    var push by remember(saved) { mutableStateOf(saved?.pushups?.toString() ?: "") }
    var squat by remember(saved) { mutableStateOf(saved?.squats?.toString() ?: "") }
    var abs by remember(saved) { mutableStateOf(saved?.abs?.toString() ?: "") }
    var plank by remember(saved) { mutableStateOf(saved?.plankSeconds?.toString() ?: "") }
    var note by remember(saved) { mutableStateOf(saved?.note ?: "") }
    var message by remember { mutableStateOf("") }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        item {
            Header()
            Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")).uppercase(),
                color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Тренировок", workouts.size.toString(), Modifier.weight(1f))
                StatTile("Отжиманий", workouts.sumOf { it.pushups }.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            PanelCard {
                Text("⚡ DAILY QUEST", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Твоя задача — стабильность, а не рекорды.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                ExerciseInput("Отжимания", push, { push = it }, "повторений")
                ExerciseInput("Приседания", squat, { squat = it }, "повторений")
                ExerciseInput("Пресс", abs, { abs = it }, "повторений")
                ExerciseInput("Планка", plank, { plank = it }, "секунд")
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Заметка (необязательно)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val nums = listOf(push, squat, abs, plank).map { it.toIntOrNull() }
                        if (nums.any { it == null || it < 0 }) {
                            message = "Введи целые числа от 0 и выше."
                        } else {
                            vm.save(Workout(today, nums[0]!!, nums[1]!!, nums[2]!!, nums[3]!!, note))
                            message = "Прогресс сохранён!"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Purple)
                ) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("СОХРАНИТЬ ПРОГРЕСС", fontWeight = FontWeight.Bold) }
                if (message.isNotBlank()) Text(message, color = Cyan, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(12.dp))
            PanelCard {
                Text("ЦЕЛИ НА ДЕНЬ", color = Cyan, fontWeight = FontWeight.Bold)
                Text("Отжимания ${vm.goals.pushups} • Приседания ${vm.goals.squats}", color = Muted)
                Text("Пресс ${vm.goals.abs} • Планка ${vm.goals.plank}s", color = Muted)
                Text("Подбирай нагрузку по самочувствию и оставляй время на восстановление.", color = Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ExerciseInput(label: String, value: String, onValue: (String) -> Unit, suffix: String) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = value, onValueChange = { if (it.length <= 6 && (it.isEmpty() || it.all(Char::isDigit))) onValue(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("0 $suffix", color = Muted) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = fieldColors()
        )
    }
}

@Composable
fun StatsScreen(workouts: List<Workout>, modifier: Modifier = Modifier) {
    val totalPush = workouts.sumOf { it.pushups }
    val totalSquat = workouts.sumOf { it.squats }
    val totalAbs = workouts.sumOf { it.abs }
    val streak = calculateStreak(workouts.map { it.date }.toSet())
    LazyColumn(modifier.fillMaxSize().padding(18.dp)) {
        item {
            Header()
            Text("PLAYER PROFILE  //  STATS", color = Cyan, fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Тренировок", workouts.size.toString(), Modifier.weight(1f))
                StatTile("Серия", "$streak дн.", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Отжимания", totalPush.toString(), Modifier.weight(1f))
                StatTile("Приседания", totalSquat.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            StatTile("Упражнения на пресс", totalAbs.toString(), Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            Text("ИСТОРИЯ", color = Cyan, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
        }
        if (workouts.isEmpty()) {
            item { Text("Пока нет записей. Сохрани первую тренировку на главном экране.", color = Muted) }
        } else {
            items(workouts, key = { it.date }) { w ->
                PanelCard {
                    Text(w.date, color = Cyan, fontWeight = FontWeight.Bold)
                    Text("Отжимания: ${w.pushups}  •  Приседания: ${w.squats}", color = Color.White)
                    Text("Пресс: ${w.abs}  •  Планка: ${w.plankSeconds} сек.", color = Muted)
                    if (w.note.isNotBlank()) Text(w.note, color = Muted)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun ReminderScreen(
    modifier: Modifier = Modifier,
    onEnable: (Int, Int) -> Unit,
    onDisable: () -> Unit
) {
    var time by remember { mutableStateOf("18:00") }
    var status by remember { mutableStateOf("Выбери удобное время напоминания.") }
    Column(modifier.fillMaxSize().padding(18.dp)) {
        Header()
        PanelCard {
            Text("DAILY NOTIFICATION", color = Cyan, fontWeight = FontWeight.Bold)
            Text("Напоминание поможет не забыть о плане. Android может немного сдвигать время доставки ради экономии батареи.",
                color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = time, onValueChange = { if (it.length <= 5) time = it },
                label = { Text("Время (ЧЧ:ММ)") },
                placeholder = { Text("18:00") },
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors()
            )
            Button(
                onClick = {
                    val parts = time.split(":")
                    val h = parts.getOrNull(0)?.toIntOrNull()
                    val m = parts.getOrNull(1)?.toIntOrNull()
                    if (h == null || m == null || h !in 0..23 || m !in 0..59) {
                        status = "Укажи время в формате 18:00."
                    } else {
                        onEnable(h, m)
                        status = "Напоминание запланировано на $time."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) { Text("ВКЛЮЧИТЬ НАПОМИНАНИЕ") }
            OutlinedButton(onClick = { onDisable(); status = "Напоминание выключено." },
                modifier = Modifier.fillMaxWidth()) { Text("ВЫКЛЮЧИТЬ") }
            Text(status, color = Cyan, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    PanelCard(modifier) {
        Text(label.uppercase(), color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
        Text(value, color = Cyan, fontSize = 25.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun PanelCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(Panel, Color(0xFF211A39))), RoundedCornerShape(18.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Purple,
    unfocusedBorderColor = Color(0xFF51476B),
    focusedLabelColor = Cyan,
    unfocusedLabelColor = Muted,
    cursorColor = Cyan,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White
)

fun calculateStreak(dates: Set<String>): Int {
    var date = LocalDate.now()
    if (date.toString() !in dates) date = date.minusDays(1)
    var count = 0
    while (date.toString() in dates) {
        count++
        date = date.minusDays(1)
    }
    return count
}
