package com.shawali.optical

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.LayoutDirection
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


private fun myopiaOptions(): List<String> = (1..80).map { "-"+String.format(java.util.Locale.US, "%.2f", it * 0.25) }
private fun hyperopiaOptions(): List<String> = (1..80).map { "+"+String.format(java.util.Locale.US, "%.2f", it * 0.25) }
private fun cylinderOptions(): List<String> = listOf("0.00") + (1..48).map { "-"+String.format(java.util.Locale.US, "%.2f", it * 0.25) }
private fun axisOptions(): List<String> = (0..180).map { it.toString() }
private fun prescriptionCylinderOptions(): List<String> = buildList {
    add("0.00")
    for (i in 1..48) { val v = String.format(java.util.Locale.US, "%.2f", i * 0.25); add("-$v") }
}

private enum class AppPage(val title: String) {
    Dashboard("الرئيسية"), Clients("العملاء"), Sales("المبيعات"), Exams("فحوصات النظر"), Staff("الموظفون"), Attendance("الحضور والانصراف"), Inventory("المخزون"), Expenses("المصروفات"), Payroll("الرواتب"), Lens("تحويل مقاس العدسات"), Encyclopedia("موسوعة العيون"), TryOn("تجربة النظارة"), Settings("الإعدادات")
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
    var selectedBranch by remember { mutableStateOf("فرع شارع جلال") }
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
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(Modifier.fillMaxSize().background(Paper)) {
            Header(signedInEmail, onLogin = { showLogin = true }, onSettings = { page = AppPage.Settings }, onBack = { page = AppPage.Dashboard }, showBack = page != AppPage.Dashboard, onLogout = {
                auth.signOut(); signedInEmail = ""; notice = "تم تسجيل الخروج."
            })
            BranchPicker(selectedBranch, { selectedBranch = it }, signedInEmail.isNotBlank())
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (showLogin) {
                    LoginPanel(email, { email = it }, password, { password = it }, notice, {
                        if (email.isBlank() || password.isBlank()) notice = "أدخل البريد الإلكتروني وكلمة المرور."
                        else auth.signInWithEmailAndPassword(email.trim(), password)
                            .addOnCompleteListener { task ->
                                if (task.isSuccessful) {
                                    signedInEmail = auth.currentUser?.email.orEmpty()
                                    notice = "تم تسجيل الدخول بنجاح."
                                    showLogin = false
                                } else notice = task.exception?.localizedMessage ?: "فشل تسجيل الدخول."
                            }
                    }, onBack = { showLogin = false })
                } else {
                    when (page) {
                        AppPage.Dashboard -> Dashboard(onSelect = { page = it }, signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Clients -> RecordsPage("العملاء", "clients", listOf(ModuleField("name", "الاسم الكامل للعميل"), ModuleField("phone", "رقم الهاتف"), ModuleField("email", "البريد الإلكتروني", false), ModuleField("dateOfBirth", "تاريخ الميلاد", false), ModuleField("notes", "ملاحظات العميل", false)), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Sales -> RecordsPage("المبيعات", "sales", listOf(ModuleField("customer", "اسم العميل"), ModuleField("item", "المنتج / الخدمة"), ModuleField("rightPrescription", "مقاس العين اليمنى"), ModuleField("leftPrescription", "مقاس العين اليسرى"), ModuleField("lensType", "نوع عدسات النظارة", options = listOf("عدسات عادية", "مضادة للانعكاس", "بلو كت", "فوتوكروميك", "متعددة البؤر", "تدرجية", "بولي كربونيت", "رفيعة عالية الانكسار", "أخرى")), ModuleField("amount", "المبلغ"), ModuleField("paymentMethod", "طريقة الدفع")), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Exams -> RecordsPage("فحوصات النظر", "eye_exams", listOf(ModuleField("patient", "اسم المريض"), ModuleField("rightMyopia", "قصر النظر للعين اليمنى (سالب)", false, myopiaOptions()), ModuleField("rightHyperopia", "طول النظر للعين اليمنى (موجب)", false, hyperopiaOptions()), ModuleField("rightCyl", "استجماتيزم العين اليمنى CYL", false, cylinderOptions()), ModuleField("rightAxis", "محور العين اليمنى AXIS", false, axisOptions()), ModuleField("leftMyopia", "قصر النظر للعين اليسرى (سالب)", false, myopiaOptions()), ModuleField("leftHyperopia", "طول النظر للعين اليسرى (موجب)", false, hyperopiaOptions()), ModuleField("leftCyl", "استجماتيزم العين اليسرى CYL", false, cylinderOptions()), ModuleField("leftAxis", "محور العين اليسرى AXIS", false, axisOptions()), ModuleField("add", "إضافة ADD", false), ModuleField("pd", "المسافة بين الحدقتين PD", false), ModuleField("notes", "ملاحظات الفحص", false)), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Staff -> RecordsPage("الموظفون", "employees", listOf(ModuleField("name", "اسم الموظف"), ModuleField("email", "البريد الإلكتروني للموظف"), ModuleField("role", "الصلاحية (مدير / موظف)"), ModuleField("phone", "رقم الهاتف")), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Attendance -> AttendancePage(signedIn = signedInEmail.isNotBlank())
                        AppPage.Inventory -> RecordsPage("المخزون", "inventory", listOf(ModuleField("product", "اسم المنتج"), ModuleField("category", "التصنيف", options = listOf("إطارات", "عدسات نظارات", "عدسات لاصقة", "محاليل", "إكسسوارات", "أخرى")), ModuleField("quantity", "الكمية"), ModuleField("purchasePrice", "سعر الشراء"), ModuleField("salePrice", "سعر البيع"), ModuleField("minimumQuantity", "حد التنبيه عند النقص")), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Expenses -> RecordsPage("المصروفات", "expenses", listOf(ModuleField("description", "بيان المصروف"), ModuleField("category", "نوع المصروف", options = listOf("إيجار", "كهرباء ومياه", "مشتريات", "صيانة", "نقل", "أخرى")), ModuleField("amount", "المبلغ"), ModuleField("date", "التاريخ"), ModuleField("notes", "ملاحظات", false)), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Payroll -> RecordsPage("الرواتب", "payroll", listOf(ModuleField("employee", "اسم الموظف"), ModuleField("month", "الشهر"), ModuleField("salary", "الراتب المستحق"), ModuleField("paid", "المبلغ المدفوع"), ModuleField("remaining", "المتبقي"), ModuleField("paymentDate", "تاريخ الدفع", false), ModuleField("notes", "ملاحظات", false)), signedIn = signedInEmail.isNotBlank(), branch = selectedBranch)
                        AppPage.Lens -> LensConverterPage()
                        AppPage.Encyclopedia -> EncyclopediaPage()
                        AppPage.TryOn -> CameraTryOnPage()
                        AppPage.Settings -> SettingsPage(selectedBranch = selectedBranch, onBranchChange = { selectedBranch = it }, onBack = { page = AppPage.Dashboard }, onLogout = { auth.signOut(); signedInEmail = ""; page = AppPage.Dashboard; notice = "تم تسجيل الخروج." })
                    }
                }
            }
            if (!showLogin) BottomNav(page = page, onSelect = { page = it })
        }
        }
    }
}

@Composable
private fun BranchPicker(selected: String, onSelect: (String) -> Unit, signedIn: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val branches = listOf("فرع شارع جلال", "فرع الأقصى", "فرع النص", "كل الفروع")
    if (signedIn) {
        Box(Modifier.fillMaxWidth().background(White).padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.CenterEnd) {
            OutlinedButton(onClick = { expanded = true }) { Icon(Icons.Default.Store, contentDescription = null, tint = GoldDark); Spacer(Modifier.width(6.dp)); Text(selected); Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = GoldDark) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                branches.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { onSelect(item); expanded = false }) }
            }
        }
    }
}

@Composable
private fun Header(email: String, onLogin: () -> Unit, onSettings: () -> Unit, onBack: () -> Unit, showBack: Boolean, onLogout: () -> Unit) {
    Surface(color = White, shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showBack) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowForward, contentDescription = "رجوع", tint = GoldDark) } }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Image(
                    painter = painterResource(R.drawable.shawali_logo),
                    contentDescription = "شعار شوالي للبصريات",
                    modifier = Modifier.width(104.dp).height(58.dp),
                    contentScale = ContentScale.Fit
                )
            }
            if (email.isBlank()) {
                TextButton(onClick = onLogin) { Text("دخول الموظفين", color = GoldDark, fontWeight = FontWeight.Bold) }
            } else {
                IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = GoldDark, modifier = Modifier.size(21.dp)) }
            }
        }
    }
}

@Composable
private fun Dashboard(onSelect: (AppPage) -> Unit, signedIn: Boolean, branch: String) {
    var clientCount by remember { mutableStateOf<Int?>(null) }
    var examCount by remember { mutableStateOf<Int?>(null) }
    var salesCount by remember { mutableStateOf<Int?>(null) }
    var salesTotal by remember { mutableStateOf<Double?>(null) }

    DisposableEffect(signedIn, branch) {
        if (!signedIn) {
            clientCount = null; examCount = null; salesCount = null; salesTotal = null
            onDispose { }
        } else {
            val db = FirebaseFirestore.getInstance()
            val clientsQuery = if (branch == "كل الفروع") db.collection("clients") else db.collection("clients").whereEqualTo("branch", branch)
            val examsQuery = if (branch == "كل الفروع") db.collection("eye_exams") else db.collection("eye_exams").whereEqualTo("branch", branch)
            val salesQuery = if (branch == "كل الفروع") db.collection("sales") else db.collection("sales").whereEqualTo("branch", branch)
            val a = clientsQuery.addSnapshotListener { snapshot, _ -> if (snapshot != null) clientCount = snapshot.size() }
            val b = examsQuery.addSnapshotListener { snapshot, _ -> if (snapshot != null) examCount = snapshot.size() }
            val c = salesQuery.addSnapshotListener { snapshot, _ -> if (snapshot != null) { salesCount = snapshot.size(); salesTotal = snapshot.documents.sumOf { it.getString("amount")?.trim()?.replace(",", ".")?.toDoubleOrNull() ?: 0.0 } } }
            onDispose { a.remove(); b.remove(); c.remove() }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp)) {
        item {
            Text("SHAWALI OPTICAL", color = GoldDark, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp)
            Text("أهلاً بعودتك", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("إدارة متكاملة لمركز شوالي للبصريات", color = Muted, fontSize = 13.sp)
        }
        item {
            Surface(color = Ink, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 19.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SHAWALI OPTICAL  /  MANAGEMENT", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.25.sp)
                        Text("رؤية أوضح. إدارة أذكى.", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("كل تفاصيل مركزك، بتنظيم يليق باسم شوالي.", color = Color(0xFFD8D4CB), fontSize = 12.sp)
                    }
                    Surface(color = Color(0xFF393326), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Default.Visibility, contentDescription = "شوالي للبصريات", tint = Gold, modifier = Modifier.padding(12.dp).size(27.dp))
                    }
                }
            }
        }
        if (signedIn) {
            item { Text("مؤشرات الفرع • $branch", color = GoldDark, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("العملاء", clientCount?.toString() ?: "—", Modifier.weight(1f))
                    MetricCard("فحوصات النظر", examCount?.toString() ?: "—", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCard("عدد المبيعات", salesCount?.toString() ?: "—", Modifier.weight(1f))
                    MetricCard("إجمالي المبيعات", salesTotal?.let { "%.2f".format(it) } ?: "—", Modifier.weight(1f))
                }
            }
            item {
                Surface(onClick = { onSelect(AppPage.TryOn) }, color = Color(0xFFF0E7D5), shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = GoldDark, shape = RoundedCornerShape(14.dp)) { Icon(Icons.Default.CameraAlt, contentDescription = null, tint = White, modifier = Modifier.padding(13.dp).size(27.dp)) }
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text("استوديو تجربة النظارات", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("افتح الكاميرا وجرّب الإطارات على الوجه", color = Muted, fontSize = 11.sp)
                        }
                        Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = GoldDark)
                    }
                }
            }
        }
        item { Text("أقسام المركز", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        item { Text("اختر القسم لفتح مساحة العمل الخاصة به", color = Muted, fontSize = 12.sp) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureSquare("المبيعات", Icons.Default.PointOfSale, Modifier.weight(1f)) { onSelect(AppPage.Sales) }
                FeatureSquare("فحوصات النظر", Icons.Default.Visibility, Modifier.weight(1f)) { onSelect(AppPage.Exams) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureSquare("العدسات اللاصقة", Icons.Default.RemoveRedEye, Modifier.weight(1f)) { onSelect(AppPage.Inventory) }
                FeatureSquare("النظارات", Icons.Default.AutoAwesome, Modifier.weight(1f)) { onSelect(AppPage.Inventory) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureSquare("تحويل المقاس", Icons.Default.CompareArrows, Modifier.weight(1f)) { onSelect(AppPage.Lens) }
                FeatureSquare("المخزون", Icons.Default.Inventory2, Modifier.weight(1f)) { onSelect(AppPage.Inventory) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureSquare("شؤون الموظفين", Icons.Default.Groups, Modifier.weight(1f)) { onSelect(AppPage.Staff) }
                FeatureSquare("العملاء", Icons.Default.PersonSearch, Modifier.weight(1f)) { onSelect(AppPage.Clients) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureSquare("الحضور والانصراف", Icons.Default.Schedule, Modifier.weight(1f)) { onSelect(AppPage.Attendance) }
                FeatureSquare("المصروفات", Icons.Default.ReceiptLong, Modifier.weight(1f)) { onSelect(AppPage.Expenses) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureSquare("الرواتب", Icons.Default.Payments, Modifier.weight(1f)) { onSelect(AppPage.Payroll) }
                FeatureSquare("موسوعة العيون", Icons.Default.MenuBook, Modifier.weight(1f)) { onSelect(AppPage.Encyclopedia) }
            }
        }
        item { FeatureCard("الإعدادات والفروع", "إعدادات مساحة العمل", Icons.Default.Settings) { onSelect(AppPage.Settings) } }
        if (!signedIn) item {
            Surface(color = Color(0xFFF1EBDD), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("مساحة الموظفين", color = GoldDark, fontWeight = FontWeight.Bold)
                    Text("سجّل الدخول لعرض مؤشرات الفرع وفتح استوديو تجربة النظارات.", color = Ink, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun FeatureSquare(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = White,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
        shadowElevation = 2.dp,
        modifier = modifier.heightIn(min = 112.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                color = Color(0xFFF5F0E6),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = GoldDark, modifier = Modifier.size(23.dp))
                }
            }
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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
private fun FeatureCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, imageRes: Int = 0, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = White,
        shape = RoundedCornerShape(23.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE9E0CF)),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // A dedicated illustrated icon tile for every section, using its own meaningful symbol.
            Box(
                modifier = Modifier.size(50.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color(0xFFF5EEDF),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {}
                Surface(
                    color = Color(0xFFE9D9B8),
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (imageRes != 0) {
                            Image(painter = painterResource(imageRes), contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(icon, contentDescription = title, tint = GoldDark, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Surface(
                    color = Gold,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.size(8.dp).align(Alignment.TopEnd)
                ) {}
            }
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Text("فتح القسم", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
            Surface(
                color = Color(0xFFFAF7F0),
                shape = RoundedCornerShape(13.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEDE4D4))
            ) {
                Icon(
                    Icons.Default.ChevronLeft,
                    contentDescription = "فتح $title",
                    tint = GoldDark,
                    modifier = Modifier.padding(8.dp).size(19.dp)
                )
            }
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
                Text("إعداد القسم قيد التنفيذ", color = GoldDark, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ChoiceField(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember(label) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (value.isBlank()) label else "$label: $value")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 340.dp)) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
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
            require(denominator > 0.0) { "مسافة العدسة غير مناسبة للقوة المدخلة." }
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
            Text("تحويل مقاس النظارة إلى عدسات لاصقة", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("تحويل القوة وفق مسافة العدسة لكل محور رئيسي في العينين.", color = Muted, fontSize = 13.sp)
        }
        item {
            OutlinedTextField(value = vertex, onValueChange = { vertex = it }, label = { Text("المسافة بين العدسة والعين (مم)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        item { Text("العين اليمنى (OD)", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        item { ChoiceField("قصر النظر (سالب) SPH", rSph.takeIf { it.startsWith("-") }.orEmpty(), myopiaOptions(), { rSph = it }) }
        item { ChoiceField("طول النظر (موجب) SPH", rSph.takeIf { it.startsWith("+") }.orEmpty(), hyperopiaOptions(), { rSph = it }) }
        item { ChoiceField("الاستجماتيزم CYL", rCyl, cylinderOptions(), { rCyl = it }) }
        item { ChoiceField("المحور AXIS", rAxis, axisOptions(), { rAxis = it }) }
        item { Text("العين اليسرى (OS)", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        item { ChoiceField("قصر النظر (سالب) SPH", lSph.takeIf { it.startsWith("-") }.orEmpty(), myopiaOptions(), { lSph = it }) }
        item { ChoiceField("طول النظر (موجب) SPH", lSph.takeIf { it.startsWith("+") }.orEmpty(), hyperopiaOptions(), { lSph = it }) }
        item { ChoiceField("الاستجماتيزم CYL", lCyl, cylinderOptions(), { lCyl = it }) }
        item { ChoiceField("المحور AXIS", lAxis, axisOptions(), { lAxis = it }) }
        item {
            Button(onClick = {
                val rs = parse(rSph); val rc = parse(rCyl); val ra = parse(rAxis)
                val ls = parse(lSph); val lc = parse(lCyl); val la = parse(lAxis)
                val vd = parse(vertex)
                result = try {
                    require(rs != null && rc != null && ra != null && ls != null && lc != null && la != null && vd != null) { "أكمل جميع الحقول بأرقام صحيحة. أدخل 0 إذا لم يوجد استجماتيزم." }
                    require(vd in 8.0..16.0) { "يجب أن تكون المسافة بين 8 و16 مم." }
                    require(ra in 0.0..180.0 && la in 0.0..180.0) { "يجب أن يكون المحور بين 0 و180 درجة." }
                    "العين اليمنى: " + convert(rs, rc, ra, vd) + "\nالعين اليسرى: " + convert(ls, lc, la, vd)
                } catch (e: IllegalArgumentException) { e.message ?: "تحقق من القيم المدخلة." }
            }, colors = ButtonDefaults.buttonColors(containerColor = GoldDark, contentColor = White), modifier = Modifier.fillMaxWidth()) { Text("احسب العينين") }
        }
        if (result.isNotBlank()) item {
            Surface(color = White, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) {
                Text(result, color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(16.dp))
            }
        }
        item {
            Text("تنبيه سريري: هذه نتيجة تقديرية لتعديل مسافة العدسة وليست وصفة عدسات لاصقة. يجب تقييم توفر العدسات التوريك ودوران المحور والملاءمة وقياسات القرنية والدموع وصحة العين بواسطة مختص. لا تصرف العدسات اعتماداً على هذا الحساب وحده.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LoginPanel(email: String, onEmail: (String) -> Unit, password: String, onPassword: (String) -> Unit, notice: String, onSubmit: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("تسجيل دخول الموظفين", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("ادخل إلى مساحة عمل شوالي للبصريات.", color = Muted)
        OutlinedTextField(value = email, onValueChange = onEmail, label = { Text("البريد الإلكتروني") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = password, onValueChange = onPassword, label = { Text("كلمة المرور") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = onSubmit, colors = ButtonDefaults.buttonColors(containerColor = GoldDark, contentColor = White), modifier = Modifier.fillMaxWidth()) { Text("تسجيل الدخول") }
        if (notice.isNotBlank()) Text(notice, color = Muted, fontSize = 12.sp)
        TextButton(onClick = onBack) { Text("العودة إلى الرئيسية", color = GoldDark) }
    }
}

@Composable
private fun SettingsPage(selectedBranch: String, onBranchChange: (String) -> Unit, onBack: () -> Unit, onLogout: () -> Unit) {
    val branches = listOf("شارع الجلال", "شارع الكلية الجامعية", "دوار النص", "كل الفروع")
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp)) {
        item { Text("الإعدادات", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold); Text("تحكم بمساحة عمل شوالي للبصريات", color = Muted, fontSize = 13.sp) }
        item { Text("إعدادات الفرع", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        item { branches.forEach { branch -> Surface(onClick = { onBranchChange(branch) }, color = White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, if (selectedBranch == branch) Gold else Line), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Store, contentDescription = null, tint = GoldDark); Spacer(Modifier.width(12.dp)); Text(branch, color = Ink, modifier = Modifier.weight(1f)); if (selectedBranch == branch) Icon(Icons.Default.CheckCircle, contentDescription = "محدد", tint = GoldDark) else Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = Muted) } } } }
        item { Text("المظهر", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        item { SettingsInfoRow(Icons.Default.Palette, "هوية التطبيق", "أبيض عاجي وذهبي فاخر") }
        item { SettingsInfoRow(Icons.Default.Language, "لغة التطبيق", "العربية") }
        item { Text("معلومات التطبيق", color = GoldDark, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        item { SettingsInfoRow(Icons.Default.Business, "اسم المركز", "SHAWALI OPTICAL") }
        item { SettingsInfoRow(Icons.Default.Security, "الوصول", "حسابات الموظفين المسجلة") }
        item { OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Logout, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("تسجيل الخروج") } }
        item { OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.ArrowForward, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("العودة للرئيسية") } }
    }
}

@Composable
private fun SettingsInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
    Surface(color = White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, contentDescription = null, tint = GoldDark); Spacer(Modifier.width(12.dp)); Column { Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(value, color = Muted, fontSize = 12.sp) } } }
}

@Composable
private fun BottomNav(page: AppPage, onSelect: (AppPage) -> Unit) {
    NavigationBar(containerColor = White, contentColor = GoldDark) {
        val items = listOf(AppPage.Dashboard, AppPage.Clients, AppPage.Sales, AppPage.Exams, AppPage.Settings)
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
