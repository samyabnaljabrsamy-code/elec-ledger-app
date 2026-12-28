package com.elec.ledger

import android.content.Context
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.elec.ledger.export.LedgerExporter
import com.elec.ledger.model.ClientJob
import com.elec.ledger.model.LedgerEntry
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NavyDark = Color(0xFF0B2545)
private val NavyMid = Color(0xFF134074)
private val CrimsonBanner = Color(0xFFC62828)
private val GreenAccent = Color(0xFF2E7D32)
private val BgLight = Color(0xFFF4F7FB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = NavyMid,
                    secondary = GreenAccent,
                    background = BgLight,
                    surface = Color.White
                )
            ) {
                ElecLedgerApp()
            }
        }
    }
}

@Composable
fun ElecLedgerApp() {
    val context = LocalContext.current
    val jobs = remember {
        mutableStateListOf<ClientJob>().apply {
            addAll(loadJobs(context))
        }
    }

    var selectedJobId by remember { mutableStateOf<String?>(null) }
    var showAddJobDialog by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }

    val selectedJob = remember(selectedJobId, refreshTick, jobs.size) {
        jobs.find { it.id == selectedJobId }
    }

    if (selectedJob == null) {
        JobsListScreen(
            jobs = jobs,
            refreshTick = refreshTick,
            onOpenAddJob = { showAddJobDialog = true },
            onSelectJob = { selectedJobId = it.id }
        )
    } else {
        JobStatementScreen(
            job = selectedJob,
            onBack = { selectedJobId = null },
            onDataChanged = {
                saveJobs(context, jobs)
                refreshTick++
            }
        )
    }

    if (showAddJobDialog) {
        AddJobDialog(
            onDismiss = { showAddJobDialog = false },
            onSave = { newJob ->
                jobs.add(0, newJob)
                saveJobs(context, jobs)
                refreshTick++
                showAddJobDialog = false
                selectedJobId = newJob.id
            }
        )
    }
}

@Composable
private fun JobsListScreen(
    jobs: List<ClientJob>,
    refreshTick: Int,
    onOpenAddJob: () -> Unit,
    onSelectJob: (ClientJob) -> Unit
) {
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(NavyDark, NavyMid)))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = Color(0xFFFFD54F))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "سجلات وحسابات الأعمال الكهربائية",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenAddJob,
                containerColor = CrimsonBanner,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة كشف حساب")
            }
        },
        containerColor = BgLight
    ) { padding ->
        if (jobs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .clickable { onOpenAddJob() },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddCircleOutline,
                        contentDescription = null,
                        tint = NavyMid,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "إضافة كشف حساب",
                        color = NavyDark,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(jobs, key = { it.id }) { job ->
                    val totals = remember(job.id, refreshTick, job.entries.size) {
                        val cost = job.entries.sumOf { it.workCost }
                        val withdrawn = job.entries.sumOf { it.withdrawn }
                        Triple(cost, withdrawn, cost - withdrawn)
                    }
                    val totalCost = totals.first
                    val totalWithdrawn = totals.second
                    val diff = totals.third

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectJob(job) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${job.clientName} —${job.jobType}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = NavyDark
                                )
                                Surface(
                                    color = Color(0xFFFFEBEE),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = job.currency,
                                        color = CrimsonBanner,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "عدد العمليات: ${job.entries.size}",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                            HorizontalDivider(color = Color(0xFFECEFF1))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "التكلفة: ${fmtNum(totalCost)}",
                                    color = GreenAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "المسحوب: ${fmtNum(totalWithdrawn)}",
                                    color = CrimsonBanner,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "الفرق: ${fmtNum(diff)}",
                                    color = NavyDark,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddJobDialog(
    onDismiss: () -> Unit,
    onSave: (ClientJob) -> Unit
) {
    var clientName by remember { mutableStateOf("") }
    var jobType by remember { mutableStateOf("تركيب") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("ريال") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة عمل جديد", fontWeight = FontWeight.Bold, color = NavyDark) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it; error = null },
                    label = { Text("اسم الزبون *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
