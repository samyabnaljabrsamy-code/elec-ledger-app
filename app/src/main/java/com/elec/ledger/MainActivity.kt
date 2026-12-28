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
            val loaded = loadJobs(context)
            if (loaded.isEmpty()) {
                add(
                    ClientJob(
                        clientName = "العسيقي",
                        jobType = "تركيب",
                        phone = "",
                        address = "",
                        currency = "ريال"
                    )
                )
            } else {
                addAll(loaded)
            }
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
                Icon(Icons.Default.Add, contentDescription = "إضافة عمل جديد")
            }
        },
        containerColor = BgLight
    ) { padding ->
        if (jobs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("اضغط + لإضافة عمل كهربائي جديد", color = Color.Gray)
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
                                    text = "${job.clientName} — ${job.jobType}",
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
                )
                OutlinedTextField(
                    value = jobType,
                    onValueChange = { jobType = it },
                    label = { Text("نوع العمل (تركيب، تأسيس، صيانة...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("العملة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = CrimsonBanner, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (clientName.isBlank()) {
                        error = "يرجى إدخال اسم الزبون"
                        return@Button
                    }
                    onSave(
                        ClientJob(
                            clientName = clientName.trim(),
                            jobType = jobType.trim().ifBlank { "عمل كهربائي" },
                            phone = phone.trim(),
                            address = address.trim(),
                            currency = currency.trim().ifBlank { "ريال" }
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyMid)
            ) {
                Text("إنشاء وفتح الكشف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun JobStatementScreen(
    job: ClientJob,
    onBack: () -> Unit,
    onDataChanged: () -> Unit
) {
    val context = LocalContext.current
    var entriesVersion by remember { mutableStateOf(0) }

    val defaultDate = remember {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    }
    var dateText by remember { mutableStateOf(defaultDate) }
    var description by remember { mutableStateOf("") }
    var workCostInput by remember { mutableStateOf("") }
    var withdrawnInput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var editingEntryIndex by remember { mutableStateOf<Int?>(null) }
    var deletingEntryIndex by remember { mutableStateOf<Int?>(null) }

    val entriesList = remember(entriesVersion, job.entries.size) { job.entries.toList() }
    val totalCost = entriesList.sumOf { it.workCost }
    val totalWithdrawn = entriesList.sumOf { it.withdrawn }
    val finalDiff = totalCost - totalWithdrawn

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        // شريط علوي + عنوان الكشف
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(NavyDark, NavyMid)))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
            Text(
                text = "كشف حساب ${job.clientName} ${job.jobType}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(onClick = { showPreviewDialog = true }) {
                Icon(Icons.Default.Print, contentDescription = "معاينة وطباعة PDF", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // نموذج إدخال عملية جديدة
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("إضافة عملية جديدة", fontWeight = FontWeight.Bold, color = NavyDark, fontSize = 14.sp)
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("التاريخ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("وصف العمل / التفاصيل") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = workCostInput,
                            onValueChange = { workCostInput = it },
                            label = { Text("تكلفة العمل (له)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = withdrawnInput,
                            onValueChange = { withdrawnInput = it },
                            label = { Text("المبلغ المسحوب (عليه)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val cost = workCostInput.trim().toDoubleOrNull() ?: 0.0
                            val withdrawn = withdrawnInput.trim().toDoubleOrNull() ?: 0.0
                            if (description.isBlank() && cost == 0.0 && withdrawn == 0.0) {
                                statusMsg = "أدخل وصف العمل أو مبلغاً واحداً على الأقل"
                                return@Button
                            }
                            job.entries.add(
                                LedgerEntry(
                                    dateText = dateText.trim().ifBlank { defaultDate },
                                    description = description.trim().ifBlank { "عمل كهربائي" },
                                    workCost = cost,
                                    withdrawn = withdrawn
                                )
                            )
                            entriesVersion++
                            onDataChanged()
                            description = ""
                            workCostInput = ""
                            withdrawnInput = ""
                            statusMsg = "تمت إضافة العملية وتحديث الكشف"
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent)
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("إضافة إلى الكشف", fontWeight = FontWeight.Bold)
                    }
                    statusMsg?.let {
                        Text(it, color = GreenAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // أزرار المعاينة والطباعة وتصدير Excel
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showPreviewDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonBanner)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("معاينة / PDF", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val uri = LedgerExporter.exportCsv(context, job)
                        statusMsg = if (uri != null) {
                            "تم تصدير Excel (CSV) إلى Download/ElecLedger"
                        } else {
                            "تعذر تصدير الملف"
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تصدير Excel", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { LedgerExporter.shareCsvText(context, job) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مشاركة", fontSize = 12.sp)
                }
            }

            // شريط عنوان الكشف
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CrimsonBanner, RoundedCornerShape(6.dp))
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "كشف حساب ${job.clientName} ${job.jobType}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            // الجدول المفصل
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(8.dp)) {
                Column(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(6.dp)
                ) {
                    Row(modifier = Modifier.background(Color(0xFFECEFF1))) {
                        HeaderCell("التاريخ", 112)
                        HeaderCell("الرصيد", 92)
                        HeaderCell("المسحوب (عليه)", 105)
                        HeaderCell("التكلفة (له)", 105)
                        HeaderCell("وصف العمل / التفاصيل", 190)
                        HeaderCell("إجراءات", 88)
                    }

                    var runningBalance = 0.0
                    entriesList.forEachIndexed { idx, entry ->
                        runningBalance += (entry.workCost - entry.withdrawn)
                        val rowBg = if (idx % 2 == 0) Color.White else Color(0xFFF8FAFC)
                        Row(modifier = Modifier.background(rowBg)) {
                            BodyCell(entry.dateText, 112, Color(0xFF455A64))
                            BodyCell(fmtNum(runningBalance), 92, if (runningBalance < 0) CrimsonBanner else GreenAccent, true)
                            BodyCell(if (entry.withdrawn > 0) fmtNum(entry.withdrawn) else "-", 105, CrimsonBanner, entry.withdrawn > 0)
                            BodyCell(if (entry.workCost > 0) fmtNum(entry.workCost) else "-", 105, GreenAccent, entry.workCost > 0)
                            BodyCell(entry.description, 190, NavyDark)
                            ActionCell(
                                widthDp = 88,
                                onEdit = { editingEntryIndex = idx },
                                onDelete = { deletingEntryIndex = idx }
                            )
                        }
                    }

                    // سطر جمع تكلفة العمل والمبلغ المسحوب
                    Row(modifier = Modifier.background(Color(0xFFE3F2FD))) {
                        BodyCell("إجمالي العمليات", 204, NavyDark, true)
                        BodyCell(fmtNum(totalWithdrawn), 105, CrimsonBanner, true)
                        BodyCell(fmtNum(totalCost), 105, GreenAccent, true)
                        BodyCell(job.currency, 278, NavyDark, true)
                    }

                    // سطر الفرق النهائي
                    Row(modifier = Modifier.background(Color(0xFFFFF8E1))) {
                        BodyCell("الفرق النهائي (التكلفة - المسحوب)", 414, NavyDark, true)
                        BodyCell("${fmtNum(finalDiff)} ${job.currency}", 383, if (finalDiff < 0) CrimsonBanner else GreenAccent, true)
                    }
                }
            }
        }
    }

    if (showPreviewDialog) {
        StatementPrintPreviewDialog(
            job = job,
            entriesSnapshot = entriesList,
            onDismiss = { showPreviewDialog = false }
        )
    }

    editingEntryIndex?.let { idx ->
        val currentEntry = job.entries.getOrNull(idx)
        if (currentEntry != null) {
            EditEntryDialog(
                entry = currentEntry,
                onDismiss = { editingEntryIndex = null },
                onSave = { updated ->
                    job.entries[idx] = updated
                    entriesVersion++
                    onDataChanged()
                    statusMsg = "تم تعديل العملية وتحديث الكشف"
                    editingEntryIndex = null
                }
            )
        }
    }

    deletingEntryIndex?.let { idx ->
        val currentEntry = job.entries.getOrNull(idx)
        if (currentEntry != null) {
            AlertDialog(
                onDismissRequest = { deletingEntryIndex = null },
                title = { Text("تأكيد الحذف", fontWeight = FontWeight.Bold, color = CrimsonBanner) },
                text = { Text("هل تريد حذف العملية: \"${currentEntry.description}\"؟") },
                confirmButton = {
                    Button(
                        onClick = {
                            job.entries.removeAt(idx)
                            entriesVersion++
                            onDataChanged()
                            statusMsg = "تم حذف العملية وتحديث الكشف"
                            deletingEntryIndex = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonBanner)
                    ) {
                        Text("حذف")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingEntryIndex = null }) { Text("إلغاء") }
                }
            )
        }
    }
}

@Composable
private fun StatementPrintPreviewDialog(
    job: ClientJob,
    entriesSnapshot: List<LedgerEntry>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val html = remember(entriesSnapshot) { LedgerExporter.buildStatementHtml(job) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NavyDark)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("معاينة وطباعة PDF", color = Color.White, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = {
                            webViewRef?.let { wv ->
                                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                                val adapter = wv.createPrintDocumentAdapter("كشف_${job.clientName}")
                                printManager.print(
                                    "كشف حساب ${job.clientName}",
                                    adapter,
                                    PrintAttributes.Builder().build()
                                )
                            }
                        }) {
                            Icon(Icons.Default.Print, contentDescription = "طباعة", tint = Color.White)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            webViewClient = WebViewClient()
                            loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                )
            }
        }
    }
}

@Composable
private fun ActionCell(
    widthDp: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        border = BorderStroke(0.6.dp, Color(0xFFCFD8DC)),
        modifier = Modifier.width(widthDp.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "تعديل",
                    tint = NavyMid,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "حذف",
                    tint = CrimsonBanner,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
private fun EditEntryDialog(
    entry: LedgerEntry,
    onDismiss: () -> Unit,
    onSave: (LedgerEntry) -> Unit
) {
    var dateText by remember { mutableStateOf(entry.dateText) }
    var description by remember { mutableStateOf(entry.description) }
    var workCostInput by remember {
        mutableStateOf(if (entry.workCost == 0.0) "" else entry.workCost.toString())
    }
    var withdrawnInput by remember {
        mutableStateOf(if (entry.withdrawn == 0.0) "" else entry.withdrawn.toString())
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل العملية", fontWeight = FontWeight.Bold, color = NavyDark) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("التاريخ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; error = null },
                    label = { Text("وصف العمل / التفاصيل") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = workCostInput,
                    onValueChange = { workCostInput = it; error = null },
                    label = { Text("تكلفة العمل (له)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = withdrawnInput,
                    onValueChange = { withdrawnInput = it; error = null },
                    label = { Text("المبلغ المسحوب (عليه)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = CrimsonBanner, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = workCostInput.trim().ifEmpty { "0" }.toDoubleOrNull()
                    val withdrawn = withdrawnInput.trim().ifEmpty { "0" }.toDoubleOrNull()
                    if (cost == null || withdrawn == null) {
                        error = "أدخل أرقاماً صحيحة في المبالغ"
                        return@Button
                    }
                    if (description.isBlank() && cost == 0.0 && withdrawn == 0.0) {
                        error = "أدخل وصفاً أو مبلغاً واحداً على الأقل"
                        return@Button
                    }
                    onSave(
                        entry.copy(
                            dateText = dateText.trim().ifBlank { entry.dateText },
                            description = description.trim().ifBlank { "عمل كهربائي" },
                            workCost = cost,
                            withdrawn = withdrawn
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GreenAccent)
            ) {
                Text("حفظ التعديل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun HeaderCell(text: String, widthDp: Int) {
    Surface(
        color = Color.Transparent,
        border = BorderStroke(0.6.dp, Color(0xFFB0BEC5)),
        modifier = Modifier.width(widthDp.dp)
    ) {
        Box(modifier = Modifier.padding(6.dp), contentAlignment = Alignment.Center) {
            Text(text, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = NavyDark, maxLines = 1)
        }
    }
}

@Composable
private fun BodyCell(text: String, widthDp: Int, color: Color, bold: Boolean = false) {
    Surface(
        color = Color.Transparent,
        border = BorderStroke(0.6.dp, Color(0xFFCFD8DC)),
        modifier = Modifier.width(widthDp.dp)
    ) {
        Box(modifier = Modifier.padding(6.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = color,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun fmtNum(v: Double): String = String.format(Locale.US, "%,.0f", v)

private fun saveJobs(context: Context, jobs: List<ClientJob>) {
    val arr = JSONArray()
    jobs.forEach { job ->
        val obj = JSONObject().apply {
            put("id", job.id)
            put("clientName", job.clientName)
            put("jobType", job.jobType)
            put("phone", job.phone)
            put("address", job.address)
            put("currency", job.currency)
            val entriesArr = JSONArray()
            job.entries.forEach { e ->
                entriesArr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("dateText", e.dateText)
                        put("description", e.description)
                        put("workCost", e.workCost)
                        put("withdrawn", e.withdrawn)
                    }
                )
            }
            put("entries", entriesArr)
        }
        arr.put(obj)
    }
    context.getSharedPreferences("elec_ledger_prefs", Context.MODE_PRIVATE)
        .edit()
        .putString("jobs_json", arr.toString())
        .apply()
}

private fun loadJobs(context: Context): List<ClientJob> {
    val raw = context.getSharedPreferences("elec_ledger_prefs", Context.MODE_PRIVATE)
        .getString("jobs_json", null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            val entries = mutableListOf<LedgerEntry>()
            val entriesArr = obj.optJSONArray("entries") ?: JSONArray()
            for (j in 0 until entriesArr.length()) {
                val eObj = entriesArr.getJSONObject(j)
                entries.add(
                    LedgerEntry(
                        id = eObj.optString("id"),
                        dateText = eObj.optString("dateText"),
                        description = eObj.optString("description"),
                        workCost = eObj.optDouble("workCost", 0.0),
                        withdrawn = eObj.optDouble("withdrawn", 0.0)
                    )
                )
            }
            ClientJob(
                id = obj.optString("id"),
                clientName = obj.optString("clientName"),
                jobType = obj.optString("jobType"),
                phone = obj.optString("phone"),
                address = obj.optString("address"),
                currency = obj.optString("currency", "ريال"),
                entries = entries
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
