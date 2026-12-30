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

internal data class ModuleField(val key: String, val label: String, val required: Boolean = true)

@Composable
internal fun RecordsPage(title: String, collection: String, fields: List<ModuleField>, actionLabel: String = "Save record", signedIn: Boolean, managerOnly: Boolean = false, isManager: Boolean = false) {
    val db = remember { FirebaseFirestore.getInstance() }
    val values = remember(collection) { mutableStateMapOf<String, String>() }
    var records by remember(collection) { mutableStateOf(listOf<Map<String, Any>>()) }
    var notice by remember(collection) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    val canReadRecords = signedIn && (!managerOnly || isManager)
    DisposableEffect(collection, canReadRecords) {
        if (!canReadRecords) {
            records = emptyList()
            onDispose { }
        } else {
            val registration: ListenerRegistration = db.collection(collection).limit(60).addSnapshotListener { snapshot, error ->
                if (error != null) notice = error.localizedMessage ?: "Unable to load records."
                else {
                    records = snapshot?.documents
                        ?.map { doc -> (doc.data ?: emptyMap()) + ("_id" to doc.id) }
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
            Text("Create and review ${title.lowercase()} records.", color = Color(0xFF827F77), fontSize = 13.sp)
        }
        if (!signedIn || (managerOnly && !isManager)) {
            item {
                Surface(color = Color(0xFFF1EBDD), shape = RoundedCornerShape(14.dp)) {
                    Text("This section requires manager access or an authorized staff sign-in.", modifier = Modifier.padding(14.dp), color = Color(0xFF24231F))
                }
            }
        } else {
            item {
                Surface(color = Color.White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("NEW RECORD", color = Color(0xFF98763A), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        fields.forEach { field ->
                            OutlinedTextField(value = values[field.key].orEmpty(), onValueChange = { values[field.key] = it }, label = { Text(if (field.required) field.label else "${field.label} (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        }
                        Button(onClick = {
                            val missing = fields.firstOrNull { it.required && values[it.key].isNullOrBlank() }
                            if (missing != null) notice = "Please enter ${missing.label}."
                            else {
                                saving = true
                                val data = mutableMapOf<String, Any>("createdAt" to System.currentTimeMillis(), "createdBy" to (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email ?: "staff"))
                                fields.forEach { data[it.key] = values[it.key].orEmpty().trim() }
                                db.collection(collection).add(data).addOnCompleteListener { task ->
                                    saving = false
                                    if (task.isSuccessful) { values.clear(); notice = "Record saved successfully." }
                                    else notice = task.exception?.localizedMessage ?: "Could not save record."
                                }
                            }
                        }, enabled = !saving, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF98763A)), modifier = Modifier.fillMaxWidth()) {
                            Text(if (saving) "Saving..." else actionLabel)
                        }
                    }
                }
            }
        }
        if (notice.isNotBlank()) item { Text(notice, color = Color(0xFF98763A), fontSize = 12.sp) }
        item { Text("RECENT RECORDS", color = Color(0xFF827F77), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
        if (records.isEmpty()) item { Text("No records yet.", color = Color(0xFF827F77), fontSize = 13.sp) }
        else items(records) { record ->
            Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
    var status by remember { mutableStateOf("Not clocked in") }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var branch by remember { mutableStateOf("Jalal Street") }
    var clockedBranch by remember { mutableStateOf("") }
    val branches = listOf("Jalal Street", "University College Street", "Al-Nass Roundabout")

    DisposableEffect(user?.uid, signedIn) {
        if (user == null || !signedIn) {
            status = "Not clocked in"
            clockedBranch = ""
            onDispose { }
        } else {
            val registration = db.collection("attendance").whereEqualTo("userId", user.uid).limit(100).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    notice = error.localizedMessage ?: "Unable to load attendance."
                } else {
                    val latest = snapshot?.documents?.maxByOrNull { it.getLong("timestamp") ?: 0L }
                    status = when (latest?.getString("type")) { "clock_in" -> "Clocked in"; "clock_out" -> "Clocked out"; else -> "Not clocked in" }
                    clockedBranch = if (latest?.getString("type") == "clock_in") latest.getString("branch").orEmpty() else ""
                    if (clockedBranch.isNotBlank()) branch = clockedBranch
                    notice = ""
                }
            }
            onDispose { registration.remove() }
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Attendance", color = Color(0xFF24231F), fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Record staff clock-in and clock-out.", color = Color(0xFF827F77), fontSize = 13.sp)
        Surface(color = Color.White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CURRENT STATUS", color = Color(0xFF98763A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(status, color = Color(0xFF24231F), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(user?.email ?: "Sign in required", color = Color(0xFF827F77), fontSize = 12.sp)
                Text("SELECT YOUR BRANCH", color = Color(0xFF98763A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                branches.forEach { item ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = branch == item, enabled = status != "Clocked in", onClick = { branch = item })
                        Text(item, color = Color(0xFF24231F), fontSize = 13.sp)
                    }
                }
                Button(onClick = {
                    val account = user
                    if (account == null) notice = "Please sign in first."
                    else {
                        busy = true
                        val type = if (status == "Clocked in") "clock_out" else "clock_in"
                        db.collection("attendance").add(mapOf("userId" to account.uid, "email" to (account.email ?: ""), "type" to type, "timestamp" to System.currentTimeMillis(), "branch" to branch)).addOnCompleteListener { task ->
                            busy = false
                            notice = if (task.isSuccessful) "Attendance saved." else (task.exception?.localizedMessage ?: "Save failed.")
                        }
                    }
                }, enabled = signedIn && !busy, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF98763A)), modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Saving..." else if (status == "Clocked in") "Clock Out" else "Clock In")
                }
                Text(if (status == "Clocked in") "You are clocked in at $branch. Clock out from this same branch." else "Choose your working branch. GPS verification is disabled.", color = Color(0xFF827F77), fontSize = 11.sp)
            }
        }
        if (notice.isNotBlank()) Text(notice, color = Color(0xFF98763A), fontSize = 12.sp)
    }
}

@Composable
internal fun EncyclopediaPage() {
    val topics = listOf(
        "Refractive errors" to "Myopia, hyperopia and astigmatism affect how light focuses on the retina. A comprehensive refraction helps determine the prescription.",
        "Dry eye" to "Dry eye may cause burning, irritation or fluctuating vision. Assessment should consider symptoms, tear film and eyelid health.",
        "Contact lens safety" to "Wash and dry hands before handling lenses. Never sleep in lenses unless specifically prescribed, and never expose lenses to tap water.",
        "Red flags" to "Sudden vision loss, severe eye pain, new flashes with a curtain-like shadow, or chemical injury require urgent eye-care assessment.",
        "Children's vision" to "Children may not recognize blurred vision. Squinting, sitting close to screens, headaches or school difficulties can warrant a professional eye examination."
    )
    LazyColumn(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text("Eye Encyclopedia", color = Color(0xFF24231F), fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Quick educational reference for the optical team.", color = Color(0xFF827F77), fontSize = 13.sp)
        }
        items(topics) { topic ->
            Surface(color = Color.White, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEAE6DD)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(topic.first, color = Color(0xFF98763A), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(topic.second, color = Color(0xFF24231F), fontSize = 13.sp)
                }
            }
        }
        item { Text("Educational content only; it does not replace clinical examination or professional judgment.", color = Color(0xFF827F77), fontSize = 11.sp) }
    }
}
