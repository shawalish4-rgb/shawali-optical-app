package com.shawali.optical

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class ModuleField(val key: String, val label: String, val required: Boolean = true, val options: List<String> = emptyList())

@Composable
internal fun RecordsPage(title: String, collection: String, fields: List<ModuleField>, actionLabel: String = "حفظ السجل", signedIn: Boolean, managerOnly: Boolean = false, isManager: Boolean = false, branch: String = "شارع الجلال") {
    val db = remember { FirebaseFirestore.getInstance() }
    val values = remember(collection) { mutableStateMapOf<String, String>() }
    var records by remember(collection) { mutableStateOf(listOf<Map<String, Any>>()) }
    var notice by remember(collection) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var search by remember(collection) { mutableStateOf("") }

    val canReadRecords = signedIn && (!managerOnly || isManager)
    DisposableEffect(collection, canReadRecords, branch) {
        if (!canReadRecords) {
            records = emptyList()
            onDispose { }
        } else {
            val registration: ListenerRegistration = db.collection(collection).limit(300).addSnapshotListener { snapshot, error ->
                if (error != null) notice = error.localizedMessage ?: "تعذر تحميل السجلات."
                else {
                    records = snapshot?.documents
                        ?.map { doc -> (doc.data ?: emptyMap()) + ("_id" to doc.id) }
                        ?.filter { branch == "كل الفروع" || it["branch"] == branch || (it["branch"] == null && branch == "شارع الجلال") }
                        ?.sortedByDescending { (it["createdAt"] as? Number)?.toLong() ?: 0L }
                        ?: emptyList()
                    notice = ""
                }
            }
            onDispose { registration.remove() }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp)) {
        item {
            Text(title, color = Color(0xFF24231F), fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("إنشاء ومراجعة سجلات ${title}.", color = Color(0xFF827F77), fontSize = 13.sp)
        }
        if (!signedIn || (managerOnly && !isManager)) {
            item {
                Surface(color = Color(0xFFF1EBDD), shape = RoundedCornerShape(14.dp)) {
                    Text("يتطلب هذا القسم صلاحية المدير أو تسجيل دخول موظف مخوّل.", modifier = Modifier.padding(14.dp), color = Color(0xFF24231F))
                }
            }
        } else {
            item {
                Surface(color = Color.White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("سجل جديد", color = Color(0xFF98763A), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        fields.forEach { field ->
                            if (field.options.isNotEmpty()) {
                                var expanded by remember(field.key, collection) { mutableStateOf(false) }
                                Box(Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (values[field.key].isNullOrBlank()) field.label else "${field.label}: ${values[field.key]}")
                                    }
                                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                                        field.options.forEach { option ->
                                            DropdownMenuItem(text = { Text(option) }, onClick = { values[field.key] = option; expanded = false })
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(value = values[field.key].orEmpty(), onValueChange = { values[field.key] = it }, label = { Text(if (field.required) field.label else "${field.label} (اختياري)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            }
                        }
                        Button(onClick = {
                            val missing = fields.firstOrNull { it.required && values[it.key].isNullOrBlank() }
                            if (branch == "كل الفروع") notice = "اختر فرعاً محدداً قبل حفظ السجل."                            else if (missing != null) notice = "يرجى إدخال ${missing.label}."
                            else {
                                saving = true
                                val data = mutableMapOf<String, Any>("createdAt" to System.currentTimeMillis(), "createdBy" to (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email ?: "staff"), "branch" to branch)
                                fields.forEach { data[it.key] = values[it.key].orEmpty().trim() }
                                db.collection(collection).add(data).addOnCompleteListener { task ->
                                    saving = false
                                    if (task.isSuccessful) { values.clear(); notice = "تم حفظ السجل بنجاح." }
                                    else notice = task.exception?.localizedMessage ?: "تعذر حفظ السجل."
                                }
                            }
                        }, enabled = !saving, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF98763A)), modifier = Modifier.fillMaxWidth()) {
                            Text(if (saving) "جارٍ الحفظ..." else actionLabel)
                        }
                    }
                }
            }
        }
        if (collection == "clients" && signedIn) {
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("ابحث عن عميل بالاسم أو رقم الهاتف أو البريد") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }
        if (notice.isNotBlank()) item { Text(notice, color = Color(0xFF98763A), fontSize = 12.sp) }
        item { Text(if (collection == "clients") "نتائج العملاء" else "أحدث السجلات", color = Color(0xFF827F77), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
        val visibleRecords = if (collection == "clients" && search.isNotBlank()) {
            records.filter { record ->
                listOf("name", "phone", "email").any { key ->
                    record[key]?.toString()?.contains(search.trim(), ignoreCase = true) == true
                }
            }
        } else records
        if (visibleRecords.isEmpty()) item { Text(if (search.isNotBlank() && collection == "clients") "لا توجد نتائج مطابقة." else "لا توجد سجلات حتى الآن.", color = Color(0xFF827F77), fontSize = 13.sp) }
        else items(visibleRecords) { record ->
            Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("الفرع: ${record["branch"]?.toString() ?: "شارع الجلال"}", color = Color(0xFF98763A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    fields.forEach { field ->
                        val value = record[field.key]?.toString().orEmpty()
                        if (value.isNotBlank()) Text("${field.label}: $value", color = Color(0xFF24231F), fontSize = 13.sp)
                    }
                    val timestamp = (record["createdAt"] as? Number)?.toLong()
                    if (timestamp != null) Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(timestamp)), color = Color(0xFF827F77), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
internal fun AttendancePage(signedIn: Boolean) {
    val db = remember { FirebaseFirestore.getInstance() }
    val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    var status by remember { mutableStateOf("لم يتم تسجيل الحضور") }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var branch by remember { mutableStateOf("شارع الجلال") }
    var clockedBranch by remember { mutableStateOf("") }
    val branches = listOf("شارع الجلال", "شارع الكلية الجامعية", "دوار النصر")

    DisposableEffect(user?.uid, signedIn) {
        if (user == null || !signedIn) {
            status = "لم يتم تسجيل الحضور"
            clockedBranch = ""
            onDispose { }
        } else {
            val registration = db.collection("attendance").whereEqualTo("userId", user.uid).limit(100).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    notice = error.localizedMessage ?: "تعذر تحميل سجل الحضور."
                } else {
                    val latest = snapshot?.documents?.maxByOrNull { it.getLong("timestamp") ?: 0L }
                    status = when (latest?.getString("type")) { "clock_in" -> "تم تسجيل الحضور"; "clock_out" -> "تم تسجيل الانصراف"; else -> "لم يتم تسجيل الحضور" }
                    clockedBranch = if (latest?.getString("type") == "clock_in") latest.getString("branch").orEmpty() else ""
                    if (clockedBranch.isNotBlank()) branch = clockedBranch
                    notice = ""
                }
            }
            onDispose { registration.remove() }
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("الحضور والانصراف", color = Color(0xFF24231F), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("تسجيل حضور الموظفين وانصرافهم.", color = Color(0xFF827F77), fontSize = 13.sp)
        Surface(color = Color.White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الحالة الحالية", color = Color(0xFF98763A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(status, color = Color(0xFF24231F), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(user?.email ?: "يجب تسجيل الدخول", color = Color(0xFF827F77), fontSize = 12.sp)
                Text("اختر الفرع", color = Color(0xFF98763A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                branches.forEach { item ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = branch == item, enabled = status != "تم تسجيل الحضور", onClick = { branch = item })
                        Text(item, color = Color(0xFF24231F), fontSize = 13.sp)
                    }
                }
                Button(onClick = {
                    val account = user
                    if (account == null) notice = "يرجى تسجيل الدخول أولاً."
                    else {
                        busy = true
                        val type = if (status == "تم تسجيل الحضور") "clock_out" else "clock_in"
                        db.collection("attendance").add(mapOf("userId" to account.uid, "email" to (account.email ?: ""), "type" to type, "timestamp" to System.currentTimeMillis(), "branch" to branch)).addOnCompleteListener { task ->
                            busy = false
                            notice = if (task.isSuccessful) "تم حفظ الحضور." else (task.exception?.localizedMessage ?: "فشل الحفظ.")
                        }
                    }
                }, enabled = signedIn && !busy, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF98763A)), modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "جارٍ الحفظ..." else if (status == "تم تسجيل الحضور") "تسجيل الانصراف" else "تسجيل الحضور")
                }
                Text(if (status == "تم تسجيل الحضور") "تم تسجيل حضورك في فرع $branch. سجّل الانصراف من الفرع نفسه." else "اختر فرع عملك. التحقق عبر GPS غير مفعّل.", color = Color(0xFF827F77), fontSize = 11.sp)
            }
        }
        if (notice.isNotBlank()) Text(notice, color = Color(0xFF98763A), fontSize = 12.sp)
    }
}

@Composable
internal fun EncyclopediaPage() {
    val topics = listOf(
        "أخطاء انكسار النظر" to "قصر النظر وطول النظر والاستجماتيزم تؤثر في تركيز الضوء على الشبكية. يساعد فحص الانكسار الشامل في تحديد الوصفة المناسبة.",
        "جفاف العين" to "قد يسبب جفاف العين حرقة وتهيجاً أو تشوشاً متغيراً في الرؤية. ينبغي أن يشمل التقييم الأعراض وطبقة الدموع وصحة الجفون.",
        "سلامة العدسات اللاصقة" to "اغسل وجفف يديك قبل لمس العدسات. لا تنم بالعدسات إلا إذا وُصفت لك تحديداً، ولا تعرضها لمياه الصنبور مطلقاً.",
        "علامات تستدعي الانتباه" to "فقدان الرؤية المفاجئ أو ألم العين الشديد أو ظهور ومضات جديدة مع ظل يشبه الستارة أو الإصابة الكيميائية تتطلب تقييماً عاجلاً للعين.",
        "نظر الأطفال" to "قد لا يلاحظ الأطفال ضعف وضوح الرؤية. تضييق العينين أو الاقتراب من الشاشات أو الصداع أو صعوبات الدراسة قد تستدعي فحصاً لدى مختص."
    )
    LazyColumn(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text("موسوعة العيون", color = Color(0xFF24231F), fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("مرجع تثقيفي سريع لفريق البصريات.", color = Color(0xFF827F77), fontSize = 13.sp)
        }
        items(topics) { topic ->
            Surface(color = Color.White, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(topic.first, color = Color(0xFF98763A), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(topic.second, color = Color(0xFF24231F), fontSize = 13.sp)
                }
            }
        }
        item { Text("محتوى تثقيفي فقط، ولا يغني عن الفحص السريري أو التقييم المهني.", color = Color(0xFF827F77), fontSize = 11.sp) }
    }
}
