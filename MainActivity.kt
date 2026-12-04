package com.eliteclassroom.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val android.content.Context.dataStore by preferencesDataStore(name = "elite_local_data")

data class Team(val id: Long, val name: String, val points: Int)
data class LedgerEntry(val id: Long, val team: String, val amount: Int, val reason: String, val date: String)

class EliteViewModel(private val store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) : ViewModel() {
    var teams by mutableStateOf(listOf(
        Team(1, "المجموعة A", 1000),
        Team(2, "المجموعة B", 1000),
        Team(3, "المجموعة C", 1000),
        Team(4, "المجموعة D", 1000)
    ))
        private set
    var ledger by mutableStateOf(listOf<LedgerEntry>())
        private set
    var seasonTitle by mutableStateOf("الموسم الدراسي 2026–2027")
        private set

    private val dataKey = stringPreferencesKey("elite_state_v1")

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
        val raw = store.data.first()[dataKey] ?: return
        runCatching {
            val obj = JSONObject(raw)
            val teamArray = obj.getJSONArray("teams")
            teams = (0 until teamArray.length()).map { i ->
                val t = teamArray.getJSONObject(i)
                Team(t.getLong("id"), t.getString("name"), t.getInt("points"))
            }
            val entries = obj.optJSONArray("ledger") ?: JSONArray()
            ledger = (0 until entries.length()).map { i ->
                val e = entries.getJSONObject(i)
                LedgerEntry(e.getLong("id"), e.getString("team"), e.getInt("amount"), e.getString("reason"), e.getString("date"))
            }
            seasonTitle = obj.optString("season", seasonTitle)
        }
    }

    private suspend fun persist() {
        val obj = JSONObject()
        val ts = JSONArray()
        teams.forEach { ts.put(JSONObject().put("id", it.id).put("name", it.name).put("points", it.points)) }
        val ls = JSONArray()
        ledger.forEach { ls.put(JSONObject().put("id", it.id).put("team", it.team).put("amount", it.amount).put("reason", it.reason).put("date", it.date)) }
        obj.put("teams", ts).put("ledger", ls).put("season", seasonTitle)
        store.edit { it[dataKey] = obj.toString() }
    }

    fun addTeam(name: String) {
        if (name.isBlank() || teams.any { it.name.equals(name.trim(), true) }) return
        teams = teams + Team((teams.maxOfOrNull { it.id } ?: 0L) + 1, name.trim(), 1000)
        viewModelScope.launch { persist() }
    }

    fun changePoints(teamId: Long, amount: Int, reason: String) {
        val team = teams.firstOrNull { it.id == teamId } ?: return
        if (amount == 0 || reason.isBlank() || team.points + amount < 0) return
        teams = teams.map { if (it.id == teamId) it.copy(points = it.points + amount) else it }
        ledger = listOf(LedgerEntry(System.currentTimeMillis(), team.name, amount, reason.trim(),
            java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date()))) + ledger
        viewModelScope.launch { persist() }
    }

    fun resetDemo() {
        teams = listOf(Team(1, "المجموعة A", 1000), Team(2, "المجموعة B", 1000), Team(3, "المجموعة C", 1000), Team(4, "المجموعة D", 1000))
        ledger = emptyList()
        viewModelScope.launch { persist() }
    }

    fun updateSeason(value: String) {
        seasonTitle = value
        viewModelScope.launch { persist() }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(12, 20, 34)
        window.navigationBarColor = android.graphics.Color.rgb(12, 20, 34)
        setContent {
            val context = LocalContext.current
            val vm: EliteViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EliteViewModel(context.dataStore) as T
            })
            EliteApp(vm)
        }
    }
}

private val Navy = Color(0xFF0C1422)
private val Panel = Color(0xFF172438)
private val Gold = Color(0xFFD5AD62)
private val Muted = Color(0xFF9AA9BC)
private val Background = Color(0xFF0A101B)

@Composable
fun EliteApp(vm: EliteViewModel) {
    var selected by remember { mutableStateOf("الرئيسية") }
    var showAddTeam by remember { mutableStateOf(false) }
    var showPoints by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold, secondary = Color(0xFF7EA6C9), background = Background,
            surface = Panel, onPrimary = Navy, onBackground = Color(0xFFF2F4F7),
            onSurface = Color(0xFFF2F4F7)
        )
    ) {
        Scaffold(
            containerColor = Background,
            topBar = {
                Column(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("ELITE CLASSROOM", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                            Text("ACADEMIC LEAGUE", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                        }
                        Icon(Icons.Default.EmojiEvents, null, tint = Gold, modifier = Modifier.size(30.dp))
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Navy, contentColor = Gold) {
                    val tabs = listOf("الرئيسية" to Icons.Default.Dashboard, "الترتيب" to Icons.Default.Leaderboard, "المجموعات" to Icons.Default.Groups, "السجل" to Icons.Default.History, "الإعدادات" to Icons.Default.Settings)
                    tabs.forEach { (label, icon) ->
                        NavigationBarItem(
                            selected = selected == label,
                            onClick = { selected = label },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold, selectedTextColor = Gold, indicatorColor = Panel, unselectedIconColor = Muted, unselectedTextColor = Muted)
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selected == "الرئيسية" || selected == "المجموعات" || selected == "السجل") {
                    FloatingActionButton(onClick = { if (selected == "المجموعات") showAddTeam = true else showPoints = true }, containerColor = Gold, contentColor = Navy) {
                        Icon(if (selected == "المجموعات") Icons.Default.GroupAdd else Icons.Default.Add, contentDescription = "إضافة")
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    "الرئيسية" -> Dashboard(vm, onPoints = { showPoints = true }, onGroups = { selected = "المجموعات" })
                    "الترتيب" -> RankingScreen(vm)
                    "المجموعات" -> TeamsScreen(vm, onAdd = { showAddTeam = true })
                    "السجل" -> LedgerScreen(vm)
                    else -> SettingsScreen(vm, onReset = { vm.resetDemo() })
                }
            }
        }

        if (showAddTeam) AddTeamDialog(onDismiss = { showAddTeam = false }, onAdd = { vm.addTeam(it); showAddTeam = false })
        if (showPoints) PointsDialog(vm, onDismiss = { showPoints = false })
    }
}

@Composable
fun Dashboard(vm: EliteViewModel, onPoints: () -> Unit, onGroups: () -> Unit) {
    val sorted = vm.teams.sortedByDescending { it.points }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("مرحباً بك في دوري النخبة", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(vm.seasonTitle, color = Muted, fontSize = 13.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("إجمالي نقاط المجموعات", color = Muted)
                    Text(vm.teams.sumOf { it.points }.toString(), color = Gold, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    Text("${vm.teams.size} مجموعات • ${vm.ledger.size} عملية مسجلة", color = Muted, fontSize = 12.sp)
                }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile("إضافة / خصم نقاط", Icons.Default.AddCircle, Modifier.weight(1f), onPoints)
            ActionTile("إدارة المجموعات", Icons.Default.Groups, Modifier.weight(1f), onGroups)
        } }
        item { SectionTitle("أفضل المجموعات") }
        items(sorted.take(3)) { team ->
            TeamRow(team, sorted.indexOf(team) + 1)
        }
        item { SectionTitle("آخر العمليات") }
        items(vm.ledger.take(4)) { EntryRow(it) }
        if (vm.ledger.isEmpty()) item { EmptyState("لا توجد عمليات بعد. ابدأ بتسجيل أول نتيجة.") }
    }
}

@Composable
fun RankingScreen(vm: EliteViewModel) {
    val sorted = vm.teams.sortedByDescending { it.points }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("الترتيب العام", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item { Text("يُحدّث الترتيب تلقائياً بعد كل عملية نقاط.", color = Muted, fontSize = 12.sp) }
        items(sorted) { team -> TeamRow(team, sorted.indexOf(team) + 1) }
    }
}

@Composable
fun TeamsScreen(vm: EliteViewModel, onAdd: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("المجموعات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onAdd) { Text("إضافة مجموعة", color = Gold) }
            }
        }
        items(vm.teams) { team ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(team.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${team.points} نقطة", color = Gold, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("القائد: غير محدد     •     النائب: غير محدد", color = Muted, fontSize = 12.sp)
                    Text("أعضاء المجموعة: لم تتم إضافتهم بعد", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun LedgerScreen(vm: EliteViewModel) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("سجل النقاط", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item { Text("سجل زمني للإضافات والخصومات مع سبب كل عملية.", color = Muted, fontSize = 12.sp) }
        items(vm.ledger) { EntryRow(it) }
        if (vm.ledger.isEmpty()) item { EmptyState("سجل العمليات فارغ حالياً.") }
    }
}

@Composable
fun SettingsScreen(vm: EliteViewModel, onReset: () -> Unit) {
    var season by remember(vm.seasonTitle) { mutableStateOf(vm.seasonTitle) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("الإعدادات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الموسم الدراسي", color = Gold, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = season, onValueChange = { season = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { vm.updateSeason(season) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) { Text("حفظ الموسم") }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("معلومات النسخة", color = Gold, fontWeight = FontWeight.Bold)
                Text("الإصدار 0.1.0 • نموذج محلي أولي", color = Muted)
                Text("هذه النسخة تعمل على جهاز واحد ولا تتضمن حسابات سحابية متعددة المستخدمين بعد.", color = Muted, fontSize = 12.sp)
            }
        }
        OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("إعادة بيانات المجموعات التجريبية") }
    }
}

@Composable
fun TeamRow(team: Team, rank: Int) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(if (rank == 1) Gold else Navy, CircleShape), contentAlignment = Alignment.Center) {
                Text(rank.toString(), color = if (rank == 1) Navy else Gold, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text(team.name, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${team.points} PTS", color = Gold, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun EntryRow(entry: LedgerEntry) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.team, color = Color.White, fontWeight = FontWeight.Bold)
                Text(entry.reason, color = Muted, fontSize = 12.sp)
                Text(entry.date, color = Muted, fontSize = 10.sp)
            }
            Text(if (entry.amount > 0) "+${entry.amount}" else entry.amount.toString(),
                color = if (entry.amount > 0) Color(0xFF69C58B) else Color(0xFFE37C7C), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ActionTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(6.dp))
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SectionTitle(title: String) { Text(title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp) }

@Composable
fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(message, color = Muted)
    }
}

@Composable
fun AddTeamDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مجموعة") },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المجموعة") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onAdd(name) }, enabled = name.isNotBlank()) { Text("إضافة") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun PointsDialog(vm: EliteViewModel, onDismiss: () -> Unit) {
    var teamId by remember { mutableStateOf(vm.teams.firstOrNull()?.id ?: 1L) }
    var amount by remember { mutableStateOf("50") }
    var reason by remember { mutableStateOf("") }
    var isDeduction by remember { mutableStateOf(false) }
    val team = vm.teams.firstOrNull { it.id == teamId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إدارة النقاط") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("المجموعة", fontSize = 12.sp, color = Muted)
                vm.teams.forEach { t ->
                    Row(Modifier.fillMaxWidth().clickable { teamId = t.id }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = teamId == t.id, onClick = { teamId = t.id })
                        Text(t.name)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = !isDeduction, onClick = { isDeduction = false }, label = { Text("إضافة") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = isDeduction, onClick = { isDeduction = true }, label = { Text("خصم") })
                }
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit) }, label = { Text("عدد النقاط") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("سبب العملية") })
            }
        },
        confirmButton = {
            TextButton(enabled = amount.toIntOrNull()?.let { it > 0 && reason.isNotBlank() && team != null && (!isDeduction || team.points >= it) } == true,
                onClick = { vm.changePoints(teamId, (amount.toIntOrNull() ?: 0) * if (isDeduction) -1 else 1, reason); onDismiss() }) { Text("تأكيد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
