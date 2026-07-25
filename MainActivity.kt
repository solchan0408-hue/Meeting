package com.meetinglog.app

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MeetingLogApp(applicationContext) }
    }
}

enum class MealType { LUNCH, DINNER, OTHER }

data class Meeting(
    val id: Long,
    val title: String,
    val company: String,
    val person: String,
    val start: ZonedDateTime,
    val mealType: MealType,
    val location: String
)

data class Summary(
    val lunch: Int,
    val dinner: Int,
    val total: Int,
    val companies: Int,
    val people: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingLogApp(context: Context) {
    var selectedMonth by remember { mutableStateOf(YearMonth.of(2026, 7)) }
    var meetings by remember { mutableStateOf(emptyList<Meeting>()) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    fun load() {
        if (hasPermission) meetings = CalendarReader.readMonth(context, selectedMonth)
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) load()
    }

    LaunchedEffect(selectedMonth, hasPermission) { load() }

    val summary = remember(meetings) {
        Summary(
            lunch = meetings.count { it.mealType == MealType.LUNCH },
            dinner = meetings.count { it.mealType == MealType.DINNER },
            total = meetings.size,
            companies = meetings.map { it.company }.filter { it != "미분류" }.distinct().size,
            people = meetings.map { it.person }.filter { it != "미분류" }.distinct().size
        )
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF3559E0),
            background = Color(0xFFF6F7F9),
            surface = Color.White
        )
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("미팅로그", fontWeight = FontWeight.Bold)
                            Text("삼성 캘린더 미팅 분석", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                )
            }
        ) { padding ->
            if (!hasPermission) {
                PermissionScreen(
                    modifier = Modifier.padding(padding),
                    onRequest = { launcher.launch(Manifest.permission.READ_CALENDAR) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize()
                        .background(Color(0xFFF6F7F9)),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        MonthSelector(
                            selectedMonth,
                            onPrev = { selectedMonth = selectedMonth.minusMonths(1) },
                            onNext = { selectedMonth = selectedMonth.plusMonths(1) }
                        )
                    }
                    item { SummaryCards(summary) }
                    item { WeeklySummary(meetings, selectedMonth) }
                    item {
                        Text(
                            "미팅 목록",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (meetings.isEmpty()) {
                        item {
                            EmptyCard("선택한 달에 조회된 일정이 없습니다.")
                        }
                    } else {
                        items(meetings, key = { it.id }) { meeting ->
                            MeetingCard(meeting)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionScreen(modifier: Modifier = Modifier, onRequest: () -> Unit) {
    Box(modifier.fillMaxSize().background(Color(0xFFF6F7F9)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.padding(24.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(52.dp))
                Text("캘린더 연결이 필요해요", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "삼성 캘린더에 저장된 미팅을 읽어 회사, 사람, 점심·저녁 횟수를 정리합니다. 일정은 수정하거나 삭제하지 않습니다."
                )
                Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) {
                    Text("캘린더 읽기 허용")
                }
            }
        }
    }
}

@Composable
fun MonthSelector(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onPrev) { Text("이전") }
            Text("${month.year}년 ${month.monthValue}월", fontWeight = FontWeight.Bold)
            TextButton(onClick = onNext) { Text("다음") }
        }
    }
}

@Composable
fun SummaryCards(summary: Summary) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("전체 미팅", "${summary.total}회", Modifier.weight(1f))
            MetricCard("회사", "${summary.companies}곳", Modifier.weight(1f))
            MetricCard("사람", "${summary.people}명", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("점심", "${summary.lunch}회", Modifier.weight(1f), Icons.Rounded.Restaurant)
            MetricCard("저녁", "${summary.dinner}회", Modifier.weight(1f), Icons.Rounded.NightsStay)
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (icon != null) Icon(icon, null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun WeeklySummary(meetings: List<Meeting>, month: YearMonth) {
    val wf = WeekFields.of(Locale.KOREA)
    val grouped = meetings.groupBy { it.start.get(wf.weekOfMonth()) }
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("주간 분석", fontWeight = FontWeight.Bold)
            (1..6).forEach { week ->
                val list = grouped[week].orEmpty()
                if (list.isNotEmpty()) {
                    val lunch = list.count { it.mealType == MealType.LUNCH }
                    val dinner = list.count { it.mealType == MealType.DINNER }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${week}주차")
                        Text("점심 ${lunch}회 · 저녁 ${dinner}회 · 전체 ${list.size}회")
                    }
                }
            }
            if (meetings.isEmpty()) Text("표시할 주간 데이터가 없습니다.")
        }
    }
}

@Composable
fun MeetingCard(meeting: Meeting) {
    val time = meeting.start.format(DateTimeFormatter.ofPattern("M월 d일 (E) a h:mm", Locale.KOREAN))
    val meal = when(meeting.mealType) {
        MealType.LUNCH -> "점심"
        MealType.DINNER -> "저녁"
        MealType.OTHER -> "기타"
    }
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(meeting.title.ifBlank { "제목 없는 일정" }, fontWeight = FontWeight.Bold)
            Text("${meeting.company} · ${meeting.person}")
            Text("$time · $meal", style = MaterialTheme.typography.bodySmall)
            if (meeting.location.isNotBlank()) {
                Text(meeting.location, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun EmptyCard(message: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Text(message, modifier = Modifier.fillMaxWidth().padding(20.dp))
    }
}

object CalendarReader {
    private val companySuffixes = listOf(
        "주식회사", "㈜", "(주)", "회사", "그룹", "전자", "건설", "은행",
        "증권", "보험", "테크", "스튜디오", "대학교", "병원", "재단", "협회"
    )
    private val roleWords = listOf(
        "대표", "이사", "팀장", "부장", "과장", "차장", "대리", "매니저",
        "실장", "본부장", "교수", "님", "미팅", "회의", "식사", "점심", "저녁"
    )

    fun readMonth(context: Context, month: YearMonth): List<Meeting> {
        val zone = ZoneId.systemDefault()
        val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, from)
        ContentUris.appendId(builder, to)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION
        )

        val result = mutableListOf<Meeting>()
        context.contentResolver.query(
            builder.build(),
            projection,
            null,
            null,
            "${CalendarContract.Instances.BEGIN} ASC"
        )?.use { cursor ->
            val idI = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
            val titleI = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
            val beginI = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
            val locI = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
            val descI = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idI)
                val title = cursor.getString(titleI).orEmpty()
                val begin = cursor.getLong(beginI)
                val location = cursor.getString(locI).orEmpty()
                val description = cursor.getString(descI).orEmpty()
                val start = Instant.ofEpochMilli(begin).atZone(zone)

                val combined = "$title $description $location"
                if (!looksLikeMeeting(combined, start.hour)) continue

                val (company, person) = parseCompanyAndPerson(title, description)
                result += Meeting(
                    id = id,
                    title = title,
                    company = company,
                    person = person,
                    start = start,
                    mealType = detectMeal(combined, start.hour),
                    location = location
                )
            }
        }
        return result.distinctBy { "${it.id}-${it.start.toInstant()}" }
    }

    private fun looksLikeMeeting(text: String, hour: Int): Boolean {
        val keywords = listOf("미팅", "회의", "점심", "저녁", "식사", "런치", "디너", "만남", "대표", "팀장")
        return keywords.any { text.contains(it, ignoreCase = true) } || hour in 11..14 || hour in 17..21
    }

    private fun detectMeal(text: String, hour: Int): MealType = when {
        listOf("점심", "런치", "lunch").any { text.contains(it, true) } -> MealType.LUNCH
        listOf("저녁", "디너", "dinner").any { text.contains(it, true) } -> MealType.DINNER
        hour in 11..14 -> MealType.LUNCH
        hour in 17..21 -> MealType.DINNER
        else -> MealType.OTHER
    }

    private fun parseCompanyAndPerson(title: String, description: String): Pair<String, String> {
        val raw = "$title $description"
            .replace("/", " ")
            .replace("|", " ")
            .replace(",", " ")
            .replace("(", " ")
            .replace(")", " ")
        val tokens = raw.split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in roleWords }

        val company = tokens.firstOrNull { token ->
            companySuffixes.any { suffix -> token.contains(suffix) }
        } ?: tokens.firstOrNull { it.length >= 2 } ?: "미분류"

        val koreanNameRegex = Regex("^[가-힣]{2,4}$")
        val person = tokens.firstOrNull { token ->
            token != company &&
            koreanNameRegex.matches(token) &&
            companySuffixes.none { token.contains(it) } &&
            roleWords.none { token.contains(it) }
        } ?: "미분류"

        return company to person
    }
}
