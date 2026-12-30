package com.shawali.optical

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.FirebaseFirestore

private val Gold = Color(0xFFC5A15A)
private val GoldDark = Color(0xFF98763A)
private val Paper = Color(0xFFFAF9F6)
private val White = Color.White
private val Ink = Color(0xFF24231F)
private val Muted = Color(0xFF827F77)
private val Line = Color(0xFFEAE6DD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent { ShawaliApp() }
    }
}

private enum class AppPage(val title: String) {
    Dashboard("Dashboard"), Clients("Clients"), Sales("Sales"), Exams("Eye Exams"), Staff("Employees"), Attendance("Attendance"), Lens("Lens Converter"), Encyclopedia("Eye Encyclopedia")
}

@Composable
fun ShawaliApp() {
    var page by remember { mutableStateOf(AppPage.Dashboard) }
    var showLogin by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var signedInEmail by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser?.email.orEmpty()) }
    var role by remember { mutableStateOf("pending") }
    val auth = remember { FirebaseAuth.getInstance() }
    DisposableEffect(auth.currentUser?.uid) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            role = "pending"
            onDispose { }
        } else {
            val registration: ListenerRegistration = FirebaseFirestore.getInstance().collection("users").document(uid)
                .addSnapshotListener { snapshot, _ ->
                    role = snapshot?.getString("role")?.lowercase() ?: "pending"
                }
            onDispose { registration.remove() }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = GoldDark, background = Paper, surface = White)) {
        Column(Modifier.fillMaxSize().background(Paper)) {
            Header(signedInEmail, onLogin = { showLogin = true }, onLogout = {
                auth.signOut(); signedInEmail = ""; notice = "You have signed out."
            })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (showLogin) {
                    LoginPanel(email, { email = it }, password, { password = it }, notice, {
                        if (email.isBlank() || password.isBlank()) notice = "Enter your email and password."
                        else auth.signInWithEmailAndPassword(email.trim(), password)
                            .addOnCompleteListener { task ->
                                if (task.isSuccessful) {
                                    signedInEmail = auth.currentUser?.email.orEmpty()
                                    notice = "Signed in successfully."
                                    showLogin = false
                                } else notice = task.exception?.localizedMessage ?: "Sign-in failed."
                            }
                    }, onBack = { showLogin = false })
                } else {
                    when (page) {
                        AppPage.Dashboard -> Dashboard(onSelect = { page = it }, signedIn = signedInEmail.isNotBlank())
                        AppPage.Clients -> RecordsPage("Clients", "clients", listOf(ModuleField("name", "Customer full name"), ModuleField("phone", "Phone number"), ModuleField("email", "Email", false), ModuleField("dateOfBirth", "Date of birth", false), ModuleField("notes", "Customer notes", false)), signedIn = signedInEmail.isNotBlank())
                        AppPage.Sales -> RecordsPage("Sales", "sales", listOf(ModuleField("customer", "Customer name"), ModuleField("item", "Item / service"), ModuleField("amount", "Amount"), ModuleField("paymentMethod", "Payment method")), signedIn = signedInEmail.isNotBlank())
                        AppPage.Exams -> RecordsPage("Eye Exams", "eye_exams", listOf(ModuleField("patient", "Patient name"), ModuleField("rightSph", "Right eye SPH"), ModuleField("rightCyl", "Right eye CYL", false), ModuleField("rightAxis", "Right eye AXIS", false), ModuleField("leftSph", "Left eye SPH"), ModuleField("leftCyl", "Left eye CYL", false), ModuleField("leftAxis", "Left eye AXIS", false), ModuleField("add", "ADD", false), ModuleField("pd", "PD", false), ModuleField("notes", "Clinical notes", false)), signedIn = signedInEmail.isNotBlank())
                        AppPage.Staff -> RecordsPage("Employees", "employees", listOf(ModuleField("name", "Employee name"), ModuleField("email", "Employee email"), ModuleField("role", "Role (Manager / Employee)"), ModuleField("phone", "Phone")), signedIn = signedInEmail.isNotBlank(), managerOnly = true, isManager = role == "manager")
                        AppPage.Attendance -> AttendancePage(signedIn = signedInEmail.isNotBlank())
                        AppPage.Lens -> LensConverterPage()
                        AppPage.Encyclopedia -> EncyclopediaPage()
                    }
                }
            }
            if (!showLogin) BottomNav(page = page, onSelect = { page = it })
        }
    }
}

@Composable
private fun Header(email: String, onLogin: () -> Unit, onLogout: () -> Unit) {
    Surface(color = White, shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SHAWALI", color = GoldDark, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text("OPTICAL", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            }
            if (email.isBlank()) {
                TextButton(onClick = onLogin) { Text("STAFF LOGIN", color = GoldDark, fontWeight = FontWeight.Bold) }
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(email, color = Ink, fontSize = 11.sp)
                    TextButton(onClick = onLogout, contentPadding = PaddingValues(0.dp)) { Text("Sign out", color = GoldDark, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun Dashboard(onSelect: (AppPage) -> Unit, signedIn: Boolean) {
    var clientCount by remember { mutableStateOf<Int?>(null) }
    var examCount by remember { mutableStateOf<Int?>(null) }
    var salesCount by remember { mutableStateOf<Int?>(null) }
    var salesTotal by remember { mutableStateOf<Double?>(null) }

    DisposableEffect(signedIn) {
        if (!signedIn) {
            clientCount = null
            examCount = null
            salesCount = null
            salesTotal = null
            onDispose { }
        } else {
            val db = FirebaseFirestore.getInstance()
            val clientsListener = db.collection("clients").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) clientCount = snapshot.size()
            }
            val examsListener = db.collection("eye_exams").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) examCount = snapshot.size()
            }
            val salesListener = db.collection("sales").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    salesCount = snapshot.size()
                    salesTotal = snapshot.documents.sumOf { doc ->
                        doc.getString("amount")?.trim()?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
                    }
                }
            }
            onDispose {
                clientsListener.remove()
                examsListener.remove()
                salesListener.remove()
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(top = 20.dp, bottom = 18.dp)) {
        item {
            Text("Welcome back", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Shawali Optical Management", color = Muted, fontSize = 14.sp)
        }
        item {
            Surface(color = Ink, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("MANAGEMENT OVERVIEW", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(7.dp))
                    Text("Your store.\\nBeautifully managed.", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(7.dp))
                    Text("Sales  •  Eye exams  •  Team  •  Attendance", color = Color(0xFFD8D4CB), fontSize = 12.sp)
                }
            }
        }
        if (signedIn) {
            item { Text("LIVE OVERVIEW", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Clients", clientCount?.toString() ?: "—", Modifier.weight(1f))
                    MetricCard("Eye exams", examCount?.toString() ?: "—", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("Sales", salesCount?.toString() ?: "—", Modifier.weight(1f))
                    MetricCard("Sales total", salesTotal?.let { "%.2f".format(it) } ?: "—", Modifier.weight(1f))
                }
            }
        }
        item { Text("WORKSPACE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp) }
        item { FeatureCard("Clients", "Customer profiles and contact details", Icons.Default.PersonSearch) { onSelect(AppPage.Clients) } }
        item { FeatureCard("Sales", "Register sales and track transactions", Icons.Default.PointOfSale) { onSelect(AppPage.Sales) } }
        item { FeatureCard("Eye Exams", "Prescriptions and examination records", Icons.Default.Visibility) { onSelect(AppPage.Exams) } }
        item { FeatureCard("Employees", "Staff profiles and permissions", Icons.Default.Groups) { onSelect(AppPage.Staff) } }
        item { FeatureCard("Attendance", "Clock-in and clock-out in store", Icons.Default.Schedule) { onSelect(AppPage.Attendance) } }
        item { FeatureCard("Spectacle to Contact Lens", "Convert prescription power", Icons.Default.RemoveRedEye) { onSelect(AppPage.Lens) } }
        item { FeatureCard("Eye Encyclopedia", "Vision and eye-care reference", Icons.Default.MenuBook) { onSelect(AppPage.Encyclopedia) } }
        if (!signedIn) item {
            Surface(color = Color(0xFFF1EBDD), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Sign in with your Firebase staff account to enable protected staff features.", color = Ink, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, color = Muted, fontSize = 11.sp)
            Text(value, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeatureCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, color = White, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color(0xFFF5F0E5), shape = RoundedCornerShape(12.dp)) {
                Icon(icon, contentDescription = null, tint = GoldDark, modifier = Modifier.padding(11.dp).size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = GoldDark)
        }
    }
}

@Composable
private fun PlaceholderPage(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(title, color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Surface(color = White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.Start) {
                Icon(icon, contentDescription = null, tint = GoldDark, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(12.dp))
                Text(description, color = Ink, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Text("Module setup in progress", color = GoldDark, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LensConverterPage() {
    var rSph by remember { mutableStateOf("") }
    var rCyl by remember { mutableStateOf("") }
    var rAxis by remember { mutableStateOf("") }
    var lSph by remember { mutableStateOf("") }
    var lCyl by remember { mutableStateOf("") }
    var lAxis by remember { mutableStateOf("") }
    var vertex by remember { mutableStateOf("12") }
    var result by remember { mutableStateOf("") }

    fun parse(value: String): Double? = value.trim().replace(',', '.').toDoubleOrNull()
    fun convert(sph: Double, cyl: Double, axis: Double, distanceMm: Double): String {
        val d = distanceMm / 1000.0
        fun vertexPower(power: Double): Double {
            val denominator = 1.0 - d * power
            require(denominator > 0.0) { "Invalid vertex distance for entered power." }
            return power / denominator
        }
        val meridianOne = vertexPower(sph)
        val meridianTwo = vertexPower(sph + cyl)
        val newSphere = meridianOne
        val newCylinder = meridianTwo - meridianOne
        val roundedSphere = kotlin.math.round(newSphere * 4.0) / 4.0
        val roundedCylinder = kotlin.math.round(newCylinder * 4.0) / 4.0
        return "SPH ${"%.2f".format(roundedSphere)} D   CYL ${"%.2f".format(roundedCylinder)} D   AXIS ${axis.toInt()}°"
    }

    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(11.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text("Spectacle to Contact Lens", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Vertex-adjust each principal meridian for both eyes.", color = Muted, fontSize = 13.sp)
        }
        item {
            OutlinedTextField(value = vertex, onValueChange = { vertex = it }, label = { Text("Vertex distance (mm)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        item { Text("RIGHT EYE (OD)", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        item { OutlinedTextField(value = rSph, onValueChange = { rSph = it }, label = { Text("SPH (D)") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { OutlinedTextField(value = rCyl, onValueChange = { rCyl = it }, label = { Text("CYL (D), enter 0 if none") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { OutlinedTextField(value = rAxis, onValueChange = { rAxis = it }, label = { Text("AXIS (degrees)") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { Text("LEFT EYE (OS)", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        item { OutlinedTextField(value = lSph, onValueChange = { lSph = it }, label = { Text("SPH (D)") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { OutlinedTextField(value = lCyl, onValueChange = { lCyl = it }, label = { Text("CYL (D), enter 0 if none") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { OutlinedTextField(value = lAxis, onValueChange = { lAxis = it }, label = { Text("AXIS (degrees)") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item {
            Button(onClick = {
                val rs = parse(rSph); val rc = parse(rCyl); val ra = parse(rAxis)
                val ls = parse(lSph); val lc = parse(lCyl); val la = parse(lAxis)
                val vd = parse(vertex)
                result = try {
                    require(rs != null && rc != null && ra != null && ls != null && lc != null && la != null && vd != null) { "Complete all fields with valid numbers. Enter 0 for no cylinder." }
                    require(vd in 8.0..16.0) { "Vertex distance must be between 8 and 16 mm." }
                    require(ra in 0.0..180.0 && la in 0.0..180.0) { "Axis must be between 0 and 180 degrees." }
                    "RIGHT EYE: " + convert(rs, rc, ra, vd) + "\\nLEFT EYE: " + convert(ls, lc, la, vd)
                } catch (e: IllegalArgumentException) { e.message ?: "Check the entered values." }
            }, colors = ButtonDefaults.buttonColors(containerColor = GoldDark, contentColor = White), modifier = Modifier.fillMaxWidth()) { Text("Calculate both eyes") }
        }
        if (result.isNotBlank()) item {
            Surface(color = White, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) {
                Text(result, color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(16.dp))
            }
        }
        item {
            Text("Clinical limitation: this is a vertex-distance estimate only, not a contact-lens prescription. Toric lens availability, axis rotation, fitting, corneal measurements, tear film, lens material and eye health require professional assessment. Do not dispense lenses from this calculation alone.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LoginPanel(email: String, onEmail: (String) -> Unit, password: String, onPassword: (String) -> Unit, notice: String, onSubmit: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("Staff Sign In", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Access your Shawali Optical workspace.", color = Muted)
        OutlinedTextField(value = email, onValueChange = onEmail, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = password, onValueChange = onPassword, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = onSubmit, colors = ButtonDefaults.buttonColors(containerColor = GoldDark, contentColor = White), modifier = Modifier.fillMaxWidth()) { Text("Sign In") }
        if (notice.isNotBlank()) Text(notice, color = Muted, fontSize = 12.sp)
        TextButton(onClick = onBack) { Text("Back to dashboard", color = GoldDark) }
    }
}

@Composable
private fun BottomNav(page: AppPage, onSelect: (AppPage) -> Unit) {
    NavigationBar(containerColor = White, contentColor = GoldDark) {
        val items = listOf(AppPage.Dashboard, AppPage.Clients, AppPage.Sales, AppPage.Exams)
        items.forEach { item ->
            NavigationBarItem(selected = page == item, onClick = { onSelect(item) }, icon = {
                Icon(when (item) {
                    AppPage.Dashboard -> Icons.Default.Dashboard
                    AppPage.Clients -> Icons.Default.People
                    AppPage.Sales -> Icons.Default.PointOfSale
                    AppPage.Exams -> Icons.Default.Visibility
                    else -> Icons.Default.Groups
                }, contentDescription = item.title)
            }, label = { Text(item.title, fontSize = 10.sp) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = GoldDark, selectedTextColor = GoldDark, indicatorColor = Color(0xFFF2EBDD), unselectedIconColor = Muted, unselectedTextColor = Muted))
        }
    }
}
