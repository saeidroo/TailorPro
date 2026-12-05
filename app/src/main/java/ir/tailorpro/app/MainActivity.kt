package ir.tailorpro.app

import com.ibm.icu.text.SimpleDateFormat
import com.ibm.icu.util.PersianCalendar
import com.ibm.icu.util.Calendar as IcuCalendar
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.io.File
import org.json.JSONObject
import java.text.NumberFormat

private val Cream = Color(0xFFF5EFE4)
private val Paper = Color(0xFFFFFCF6)
private val Brown = Color(0xFF6F4E37)
private val DarkBrown = Color(0xFF3E2B20)
private val MutedBrown = Color(0xFF9B8069)
private val Gold = Color(0xFFD6AD62)
private val SoftGold = Color(0xFFF2E4C9)
private val Line = Color(0xFFE9DFD1)

// مقادیر تجاری پس از تعیین توسط مدیر در همین تنظیمات/سرور قرار می‌گیرند.
private const val MONTHLY_PRICE_LABEL = "۲۰۰٬۰۰۰ تومان / ماه"
private const val RUBIKA_SUPPORT_ID = "آیدی پشتیبانی هنوز تنظیم نشده"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TailorReminderScheduler.schedule(this)
        setContent {
            val showSplash = remember { mutableStateOf(true) }
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Brown, onPrimary = Color.White, secondary = MutedBrown,
                background = Cream, surface = Paper, onSurface = DarkBrown
            )) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (showSplash.value) TailorProSplash { showSplash.value = false }
                    else TailorProApp()
                }
            }
        }
    }
}

private enum class AppPage { HOME, SUBSCRIPTION, REGISTER, SUPPORT, ORDERS, CALENDAR, REMINDERS, CUSTOMERS, CUSTOMER_PROFILE, MEASUREMENTS, PROFILE, TRAINING, FABRIC_CALCULATOR }

@Composable
private fun TailorProApp() {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val prefs = remember { context.getSharedPreferences("tailorpro_user", 0) }
    val database = remember { TailorDatabase(context) }
    val customers = remember { mutableStateListOf<TailorCustomer>() }
    val orders = remember { mutableStateListOf<TailorOrder>() }
    val payments = remember { mutableStateListOf<TailorPayment>() }
    val expenses = remember { mutableStateListOf<TailorExpense>() }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        customers.addAll(database.getCustomers())
        orders.addAll(database.getOrders())
        payments.addAll(database.getPayments())
        expenses.addAll(database.getExpenses())
    }
    var selectedCustomerId by remember { mutableLongStateOf(-1L) }
    var measurementRefresh by remember { mutableIntStateOf(0) }
    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId }
    var firstName by remember { mutableStateOf(prefs.getString("first_name", "") ?: "") }
    var lastName by remember { mutableStateOf(prefs.getString("last_name", "") ?: "") }
    var phone by remember { mutableStateOf(prefs.getString("phone", "") ?: "") }
    var userId by remember { mutableStateOf(prefs.getString("user_id", "") ?: "") }
    var page by remember { mutableStateOf(AppPage.HOME) }
    val pageHistory = remember { mutableStateListOf<AppPage>() }
    var showExitDialog by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(target: AppPage, clearBackStack: Boolean = false) {
        if (target == page) return
        if (clearBackStack) pageHistory.clear() else pageHistory.add(page)
        page = target
    }

    BackHandler(enabled = true) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            pageHistory.isNotEmpty() -> page = pageHistory.removeAt(pageHistory.lastIndex)
            page != AppPage.HOME -> page = AppPage.HOME
            else -> showExitDialog = true
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("خروج از برنامه") },
            text = { Text("آیا مطمئن هستید که می‌خواهید از برنامه خارج شوید؟") },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    (context as? android.app.Activity)?.finish()
                }) { Text("خروج") }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text("ماندن در برنامه") }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Paper,
                drawerShape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Box(Modifier.size(58.dp).clip(CircleShape).background(SoftGold), contentAlignment = Alignment.Center) {
                        Text("✂", color = Brown, fontSize = 29.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(if (firstName.isBlank()) "به TailorPro خوش آمدید" else "سلام، $firstName عزیز",
                        color = DarkBrown, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text("TailorPro  •  دستیار هوشمند خیاطی", color = MutedBrown, fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Cream), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(persianToday(), color = Brown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("امروز", color = MutedBrown, fontSize = 10.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    DrawerEntry("⌂", "صفحه اصلی") { navigateTo(AppPage.HOME, clearBackStack = true); scope.launch { drawerState.close() } }
                    DrawerEntry("▣", "خرید اشتراک ماهانه") { navigateTo(AppPage.SUBSCRIPTION); scope.launch { drawerState.close() } }
                    DrawerEntry("♙", "ثبت‌نام / اطلاعات حساب") { navigateTo(AppPage.REGISTER); scope.launch { drawerState.close() } }
                    DrawerEntry("☏", "پشتیبانی روبیکا") { navigateTo(AppPage.SUPPORT); scope.launch { drawerState.close() } }
                    Divider(color = Line, modifier = Modifier.padding(vertical = 8.dp))
                    DrawerEntry("▤", "سفارش‌ها") { navigateTo(AppPage.ORDERS); scope.launch { drawerState.close() } }
                    DrawerEntry("◷", "یادآوری‌ها") { navigateTo(AppPage.REMINDERS); scope.launch { drawerState.close() } }
                    DrawerEntry("♧", "مشتریان") { navigateTo(AppPage.CUSTOMERS); scope.launch { drawerState.close() } }
                    DrawerEntry("⚙", "حساب کاربری") { navigateTo(AppPage.PROFILE); scope.launch { drawerState.close() } }
                    Spacer(Modifier.weight(1f))
                    Text("نسخه ۰.۲.۰", color = MutedBrown, fontSize = 10.sp)
                }
            }
        }
    ) {
        Scaffold(containerColor = Cream) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("☰", color = Brown, fontSize = 26.sp, modifier = Modifier.clickable { scope.launch { drawerState.open() } })
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (firstName.isBlank()) "TailorPro" else firstName, color = Brown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(persianToday(), color = MutedBrown, fontSize = 10.sp)
                    }
                }
                when (page) {
                    AppPage.TRAINING -> TrainingPage()
                    AppPage.FABRIC_CALCULATOR -> FabricCalculatorPage(
                        customers = customers,
                        database = database,
                        initialCustomerId = selectedCustomerId.takeIf { it > 0L }
                    )
                    AppPage.HOME -> TailorProHome(
                        firstName = firstName,
                        customerCount = customers.size,
                        activeOrderCount = orders.count { it.status != "تحویل‌شده" && it.status != "لغوشده" },
                        readyOrderCount = orders.count { it.status == "آماده تحویل" },
                        recentOrders = orders.take(3),
                        onOpenPage = { navigateTo(it) },
                        onOpenDrawer = { scope.launch { drawerState.open() } }
                    )
                    AppPage.REGISTER -> RegistrationPage(
                        firstName, lastName, phone, userId,
                        onSave = { f, l, p ->
                            val id = userId.ifBlank { "TP-" + UUID.randomUUID().toString().replace("-", "").take(10).uppercase(Locale.ROOT) }
                            firstName = f; lastName = l; phone = p; userId = id
                            prefs.edit().putString("first_name", f).putString("last_name", l)
                                .putString("phone", p).putString("user_id", id).apply()
                            navigateTo(AppPage.PROFILE)
                        }
                    )
                    AppPage.SUBSCRIPTION -> SubscriptionPage(firstName, userId, onRegister = { navigateTo(AppPage.REGISTER) })
                    AppPage.SUPPORT -> SupportPage(userId)
                    AppPage.PROFILE -> ProfilePage(firstName, lastName, phone, userId, onRegister = { navigateTo(AppPage.REGISTER) }, onSubscription = { navigateTo(AppPage.SUBSCRIPTION) })
                    AppPage.CALENDAR -> WorkshopCalendarPage(orders = orders, onOpenOrders = { navigateTo(AppPage.ORDERS) })
                    AppPage.REMINDERS -> ReminderCenterPage(orders = orders, onOpenOrders = { navigateTo(AppPage.ORDERS) })
                    AppPage.ORDERS -> OrdersPage(
                        customers = customers,
                        orders = orders,
                        onAddOrder = { customerId, customerName, garment, description, dueDate, total, deposit, notes ->
                            database.addOrder(customerId, customerName, garment, description, dueDate, total, deposit, notes)
                            orders.clear()
                            orders.addAll(database.getOrders())
                            payments.clear()
                            payments.addAll(database.getPayments())
                        },
                        onStatusChange = { order, status ->
                            database.updateOrderStatus(order.id, status)
                            orders.clear()
                            orders.addAll(database.getOrders())
                        }
                    )
                    AppPage.CUSTOMERS -> CustomersPage(
                        customers = customers,
                        onAddCustomer = { first, last, mobile, notes ->
                            database.addCustomer(first, last, mobile, notes)
                            customers.clear()
                            customers.addAll(database.getCustomers())
                        },
                        onOpenCustomer = { customer ->
                            selectedCustomerId = customer.id
                            navigateTo(AppPage.CUSTOMER_PROFILE)
                        }
                    )
                    AppPage.CUSTOMER_PROFILE -> {
                        val customer = selectedCustomer
                        if (customer == null) SimplePage("پرونده مشتری", "مشتری انتخاب‌شده پیدا نشد")
                        else CustomerProfilePage(
                            customer = customer,
                            orders = orders.filter { it.customerId == customer.id },
                            measurements = database.getMeasurements(customer.id),
                            payments = payments.filter { it.customerId == customer.id },
                            onUpdateCustomer = { id, first, last, mobile, notes ->
                                database.updateCustomer(id, first, last, mobile, notes)
                                customers.clear()
                                customers.addAll(database.getCustomers())
                            },
                            onPhotoPathChanged = { id, path ->
                                database.updateCustomerPhotoPath(id, path)
                                customers.clear()
                                customers.addAll(database.getCustomers())
                            },
                            onOpenMeasurements = { navigateTo(AppPage.MEASUREMENTS) },
                            onOpenPattern = { navigateTo(AppPage.FABRIC_CALCULATOR) },
                            onBack = { navigateTo(AppPage.CUSTOMERS) }
                        )
                    }
                    AppPage.MEASUREMENTS -> {
                        val customer = selectedCustomer
                        if (customer == null) SimplePage("پرونده مشتری", "مشتری انتخاب‌شده پیدا نشد")
                        else MeasurementsPage(
                            customer = customer,
                            measurements = if (measurementRefresh >= 0) database.getMeasurements(customer.id) else emptyList(),
                            onSave = { values, notes ->
                                val capturedAt = System.currentTimeMillis()
                                val sessionId = UUID.randomUUID().toString()
                                val bodyObservations = values
                                    .filterKeys { MeasurementCatalog.definition(it).kind == MeasurementValueKind.BODY }
                                    .map { (key, value) ->
                                        val protocol = MeasurementProtocolCatalog.definition(key)
                                        MeasurementObservation(
                                            observationId = UUID.randomUUID().toString(),
                                            sessionId = sessionId,
                                            measurementKey = key,
                                            valueCm = value,
                                            side = when {
                                                key.name.endsWith("_LEFT") -> MeasurementSide.LEFT
                                                key.name.endsWith("_RIGHT") -> MeasurementSide.RIGHT
                                                else -> null
                                            },
                                            startLandmarkId = protocol.startLandmarkId,
                                            endLandmarkId = protocol.endLandmarkId,
                                            techniqueId = protocol.techniqueId,
                                            origin = MeasurementObservationOrigin.DIRECT
                                        )
                                    }
                                database.addMeasurementSession(
                                    session = MeasurementSession(
                                        sessionId = sessionId,
                                        customerId = customer.id,
                                        capturedAt = capturedAt,
                                        schemaVersion = 1,
                                        method = MeasurementCaptureMethod.BODY_TAPE,
                                        conditions = notes.trim(),
                                        posture = MeasurementPosture.UNKNOWN,
                                        status = MeasurementSessionStatus.IN_PROGRESS
                                    ),
                                    observations = bodyObservations,
                                    legacyValues = values,
                                    notes = notes
                                )
                                measurementRefresh++
                                navigateTo(AppPage.MEASUREMENTS)
                            },
                            onUpdate = { measurementId, values, notes ->
                                val updated = database.updateDetailedMeasurement(customer.id, measurementId, values, notes)
                                if (updated) measurementRefresh++
                                updated
                            },
                            onBack = { navigateTo(AppPage.CUSTOMER_PROFILE) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerEntry(symbol: String, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(symbol, color = Gold, fontSize = 20.sp)
        Text(title, color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)    }
}

@Composable
private fun TailorProSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 2600))
        onFinished()
    }
    Column(Modifier.fillMaxSize().background(DarkBrown), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painter = painterResource(id = R.drawable.splash_tailorpro),
            contentDescription = "صفحه شروع TailorPro",
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentScale = ContentScale.Fit
        )
        Box(Modifier.fillMaxWidth(0.72f).padding(bottom = 30.dp).height(5.dp)
            .clip(RoundedCornerShape(50)).background(Color(0xFF725A43))) {
            Box(Modifier.fillMaxWidth(progress.value).fillMaxSize().clip(RoundedCornerShape(50)).background(Gold))
        }
    }
}

@Composable
private fun TrainingPage() {
    val topics = listOf(
        "آموزش دوخت تی‌شرت مردانه",
        "آموزش دوخت پیراهن رسمی مردانه",
        "آموزش دوخت هودی",
        "آموزش دوخت کت‌شلوار مردانه",
        "آموزش دوخت شلوار پارچه‌ای مردانه",
        "آموزش دوخت بلوز زنانه",
        "آموزش دوخت شلوار جین زنانه",
        "آموزش دوخت شلوار پارچه‌ای زنانه",
        "آموزش دوخت دامن پلیسه",
        "آموزش دوخت پیراهن کوتاه زنانه",
        "آموزش دوخت پیراهن بلند زنانه",
        "آموزش دوخت مانتو",
        "آموزش دوخت عبایه",
        "آموزش دوخت بادی نوزاد",
        "آموزش دوخت پیراهن دخترانه",
        "آموزش دوخت کت‌شلوار پسرانه"
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("آموزش خیاطی", color = DarkBrown, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Text("موضوعات پرکاربرد و منتخب", color = MutedBrown, fontSize = 12.sp)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = DarkBrown)) {
            Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("آموزش‌های جدید به‌زودی", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("درس‌های تازه در به‌روزرسانی‌های بعدی به برنامه اضافه می‌شوند.", color = Color.White, fontSize = 11.sp)
            }
        }
        topics.forEachIndexed { index, topic ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${index + 1}", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(topic, color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("به‌زودی", color = MutedBrown, fontSize = 10.sp)
                }
            }
        }
    }
}
@Composable
private fun FabricCalculatorPage(
    customers: List<TailorCustomer>,
    database: TailorDatabase,
    initialCustomerId: Long? = null
) {
    val context = LocalContext.current
    var selectedCustomerId by remember(customers, initialCustomerId) {
        mutableStateOf(
            initialCustomerId?.takeIf { id -> customers.any { it.id == id } }
                ?: customers.firstOrNull()?.id
        )
    }
    var customerMenuExpanded by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf("") }
    var patternMessage by remember { mutableStateOf("") }
    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId }
    var selectedGroup by remember { mutableStateOf(GarmentGroup.WOMENS) }
    var selectedGarment by remember { mutableStateOf(GarmentCatalog.inGroup(GarmentGroup.WOMENS).first()) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var garmentMenuExpanded by remember { mutableStateOf(false) }
    var quantityText by remember { mutableStateOf("1") }
    var sizeLabel by remember { mutableStateOf("سایز سفارشی") }
    var validationMessages by remember { mutableStateOf<List<String>>(emptyList()) }
    var validationPassed by remember { mutableStateOf(false) }
    val measurementValues = remember(selectedCustomerId) {
        val storedBodyValues = selectedCustomer?.let { customer ->
            CustomerPatternDraftAdapter.latestKnownBodyValues(
                database.getMeasurements(customer.id).map { it.detailedValues() }
            )
        }.orEmpty()
        mutableStateMapOf<GarmentMeasurementKey, String>().apply {
            storedBodyValues.forEach { (key, value) -> put(key, value.toString()) }
        }
    }
    // Prefilled values remain available to the pattern engine, but are not treated
    // as newly measured until the user edits the corresponding body field.
    val editedMeasurementKeys = remember(selectedCustomerId) {
        mutableSetOf<GarmentMeasurementKey>()
    }
    val garmentDimensionProfile = GarmentDimensionPolicy.profileFor(selectedGarment)
    val dimensionModes = remember(selectedGarment.id) {
        mutableStateMapOf<GarmentMeasurementKey, GarmentDimensionMode>()
    }
    val rawMeasurementValues = measurementValues.mapNotNull { (key, raw) ->
        raw.toDoubleOrNull()?.let { key to it }
    }.toMap()
    val parsedMeasurementValues = GarmentDimensionPolicy.resolveValues(
        rules = garmentDimensionProfile.rules,
        modes = dimensionModes,
        enteredValuesCm = rawMeasurementValues
    )
    val patternProfile = PatternEngineCatalog.profileFor(selectedGarment)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        PageTitle("محاسبه‌گر متراژ پارچه", "ابتدا مشتری، سپس گروه و مدل لباس را انتخاب کنید")

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("۱. انتخاب مشتری", color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (customers.isEmpty()) {
                    Text("هنوز مشتری ثبت نشده است. ابتدا از بخش مشتریان، پرونده مشتری را ایجاد کنید.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                } else {
                    Box {
                        OutlinedButton(
                            onClick = { customerMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(selectedCustomer?.fullName ?: "انتخاب مشتری", modifier = Modifier.weight(1f), color = DarkBrown)
                            Text("⌄", color = Brown)
                        }
                        DropdownMenu(
                            expanded = customerMenuExpanded,
                            onDismissRequest = { customerMenuExpanded = false },
                            modifier = Modifier.heightIn(max = 320.dp)
                        ) {
                            customers.forEach { customer ->
                                DropdownMenuItem(
                                    text = { Text(customer.fullName, color = DarkBrown) },
                                    onClick = {
                                        selectedCustomerId = customer.id
                                        saveMessage = ""
                                        validationMessages = emptyList()
                                        validationPassed = false
                                        customerMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "اندازه‌های بدنی ذخیره‌شدهٔ این مشتری، در صورت وجود، برای مدل انتخابی بارگذاری می‌شوند.",
                        color = MutedBrown, fontSize = 10.sp
                    )
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text("دسته‌بندی لباس", color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(
                        onClick = { groupMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(selectedGroup.title, modifier = Modifier.weight(1f), color = DarkBrown)
                        Text("⌄", color = Brown)
                    }
                    DropdownMenu(expanded = groupMenuExpanded, onDismissRequest = { groupMenuExpanded = false }) {
                        GarmentCatalog.categories.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.title, color = DarkBrown) },
                                onClick = {
                                    selectedGroup = group
                                    selectedGarment = GarmentCatalog.inGroup(group).first()
                                    patternMessage = ""
                                    measurementValues.keys
                                        .filter { MeasurementCatalog.definition(it).kind != MeasurementValueKind.BODY }
                                        .forEach { measurementValues.remove(it) }
                                    validationMessages = emptyList()
                                    validationPassed = false
                                    groupMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Text("مدل لباس", color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(
                        onClick = { garmentMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(selectedGarment.name, modifier = Modifier.weight(1f), color = DarkBrown)
                        Text("⌄", color = Brown)
                    }
                    DropdownMenu(
                        expanded = garmentMenuExpanded,
                        onDismissRequest = { garmentMenuExpanded = false },
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        GarmentCatalog.inGroup(selectedGroup)
                            .groupBy { it.subcategory }
                            .forEach { (subcategory, garmentsInSubcategory) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            subcategory,
                                            color = Brown,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    onClick = {},
                                    enabled = false
                                )
                                garmentsInSubcategory.forEach { garment ->
                                    DropdownMenuItem(
                                        text = { Text(garment.name, color = DarkBrown) },
                                        onClick = {
                                            selectedGarment = garment
                                            patternMessage = ""
                                            measurementValues.keys
                                                .filter { MeasurementCatalog.definition(it).kind != MeasurementValueKind.BODY }
                                                .forEach { measurementValues.remove(it) }
                                            validationMessages = emptyList()
                                            validationPassed = false
                                            garmentMenuExpanded = false
                                        }
                                    )
                                }
                            }
                    }
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("اندازه‌های لازم برای ${selectedGarment.name}", color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("تمام اندازه‌ها بر حسب سانتی‌متر وارد شوند. فقط اندازه‌های موردنیاز همین مدل نمایش داده می‌شوند.", color = MutedBrown, fontSize = 10.sp)
                val selectedFields = MeasurementCatalog.fieldsFor(selectedGarment)
                val bodyFields = selectedFields.filter { it.kind == MeasurementValueKind.BODY }
                val garmentFields = selectedFields.filter { it.kind == MeasurementValueKind.GARMENT }

                Text("اندازه‌های بدن مشتری", color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    "این اندازه‌ها به پرونده مشتری تعلق دارند و پس از ذخیره در اندازه‌گیری‌های بعدی هم قابل استفاده‌اند.",
                    color = MutedBrown, fontSize = 10.sp
                )
                bodyFields.groupBy { it.section }.forEach { (section, sectionFields) ->
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(section.title, color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        sectionFields.forEach { field ->
                            OutlinedTextField(
                                value = measurementValues[field.key] ?: "",
                                onValueChange = { raw ->
                                    measurementValues[field.key] = normalizeMeasurementInput(raw).take(7)
                                    editedMeasurementKeys.add(field.key)
                                    patternMessage = ""
                                    validationMessages = emptyList()
                                    validationPassed = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(field.key.label) },
                                supportingText = { Text(field.instruction, fontSize = 9.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(11.dp)
                            )
                        }
                    }
                }
                if (garmentFields.isNotEmpty()) {
                    Divider(color = Color(0xFFE4D8C8))
                    Text("ابعاد نهایی لباس", color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "این مقادیر برای همین مدل لباس هستند؛ با اندازه‌های بدن مشتری مخلوط یا در دفتر بدن ذخیره نمی‌شوند.",
                        color = MutedBrown, fontSize = 10.sp
                    )
                    garmentFields.groupBy { it.section }.forEach { (section, sectionFields) ->
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(section.title, color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            sectionFields.forEach { field ->
                                val dimensionRule = garmentDimensionProfile.rules[field.key]
                                val selectedMode = dimensionModes[field.key] ?: GarmentDimensionMode.NORMAL
                                if (dimensionRule != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = selectedMode == GarmentDimensionMode.NORMAL,
                                            onClick = {
                                                dimensionModes[field.key] = GarmentDimensionMode.NORMAL
                                                patternMessage = ""
                                                validationMessages = emptyList()
                                                validationPassed = false
                                            },
                                            label = { Text("اندازه نرمال") }
                                        )
                                        FilterChip(
                                            selected = selectedMode == GarmentDimensionMode.CUSTOM,
                                            onClick = {
                                                dimensionModes[field.key] = GarmentDimensionMode.CUSTOM
                                                patternMessage = ""
                                                validationMessages = emptyList()
                                                validationPassed = false
                                            },
                                            label = { Text("اندازه دلخواه") }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = if (dimensionRule != null && selectedMode == GarmentDimensionMode.NORMAL) {
                                        dimensionRule.normalValueCm?.toString().orEmpty()
                                    } else {
                                        measurementValues[field.key] ?: ""
                                    },
                                    onValueChange = { raw ->
                                        if (dimensionRule == null || selectedMode == GarmentDimensionMode.CUSTOM) {
                                            measurementValues[field.key] = normalizeMeasurementInput(raw).take(7)
                                            patternMessage = ""
                                            validationMessages = emptyList()
                                            validationPassed = false
                                        }
                                    },
                                    enabled = dimensionRule == null || selectedMode == GarmentDimensionMode.CUSTOM,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = {
                                        Text(
                                            if (dimensionRule != null && selectedMode == GarmentDimensionMode.CUSTOM) {
                                                "${field.key.label} (سانتی‌متر)"
                                            } else field.key.label
                                        )
                                    },
                                    supportingText = { Text(field.instruction, fontSize = 9.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(11.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("تعداد و سایزبندی", color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(
                        value = sizeLabel,
                        onValueChange = { sizeLabel = it.take(24); validationMessages = emptyList(); validationPassed = false },
                        modifier = Modifier.weight(1f),
                        label = { Text("عنوان سایز") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = normalizeMeasurementInput(it).filter(Char::isDigit).take(3); validationMessages = emptyList(); validationPassed = false },
                        modifier = Modifier.weight(1f),
                        label = { Text("تعداد لباس") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val parsedValues = parsedMeasurementValues
                        val errors = MeasurementCatalog.validate(selectedGarment, parsedValues).toMutableList()
                        if (selectedCustomer == null) errors.add("ابتدا مشتری را انتخاب کنید.")
                        val quantity = quantityText.toIntOrNull()
                        if (sizeLabel.isBlank()) errors.add("عنوان سایز را وارد کنید.")
                        if (quantity == null || quantity <= 0) errors.add("تعداد لباس باید حداقل یک عدد باشد.")
                        validationMessages = errors
                        validationPassed = errors.isEmpty()
                        saveMessage = ""
                        if (errors.isEmpty() && selectedCustomer != null) {
                            val bodyValues = MeasurementCatalog.bodyValuesChangedForSave(
                                editedMeasurementKeys, parsedValues
                            )
                            if (bodyValues.isNotEmpty()) {
                                database.addDetailedMeasurement(selectedCustomer.id, bodyValues)
                                editedMeasurementKeys.clear()
                                saveMessage = "فقط اندازه‌های بدنیِ تغییرکرده در سابقه جدید ثبت شدند."
                            } else {
                                saveMessage = "اندازه‌های قبلی برای این سفارش استفاده شدند؛ اندازه بدنی جدیدی تغییر نکرد تا سابقه تازه‌ای ساخته شود."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Brown),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("بررسی و ذخیره اندازه‌های مشتری") }
                if (validationPassed) {
                    Text("اندازه‌ها و تعداد ورودی معتبر هستند. هنوز متراژ محاسبه نشده؛ برای آن به الگوی تأییدشده و مشخصات پارچه نیاز است.", color = Brown, fontSize = 11.sp)
                    Text(saveMessage, color = Brown, fontSize = 11.sp)
                    if (patternProfile != null) {
                        Button(
                            onClick = {
                                if (selectedGarment.id in CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS) {
                                    val garmentLength = parsedMeasurementValues[GarmentMeasurementKey.DRESS_LENGTH]
                                    if (garmentLength == null) {
                                        patternMessage = "قد نهایی لباس را جداگانه وارد کنید."
                                    } else {
                                        runCatching {
                                            val document = CustomerPatternDraftAdapter.draft(
                                                garmentId = selectedGarment.id,
                                                measurementsCm = parsedMeasurementValues,
                                                garmentLengthCm = garmentLength
                                            )
                                            PatternSvgRenderer.render(document)
                                        }.onSuccess { svg ->
                                            context.startActivity(
                                                NativePatternPreviewActivity.intent(
                                                    context = context,
                                                    title = selectedGarment.name,
                                                    svg = svg
                                                )
                                            )
                                            patternMessage = "پیش‌نویس پایه ساخته شد؛ پیش از برش باید توسط خیاط بازبینی و پرو شود."
                                        }.onFailure { error ->
                                            patternMessage = when (error) {
                                                is PatternSleeveCapFitOutOfRangeException -> error.toPersianUserMessage()
                                                else -> error.message ?: "ساخت پیش‌نویس الگو ناموفق بود."
                                            }
                                        }
                                    }
                                } else {
                                    val engineValues = PatternEngineCatalog.mapMeasurements(selectedGarment, parsedMeasurementValues)
                                    if (engineValues == null) {
                                        patternMessage = "اندازه‌های لازم برای این الگو کامل نیستند؛ الگو ساخته نشد."
                                    } else {
                                        val json = JSONObject().apply {
                                            engineValues.forEach { (key, value) -> put(key, value) }
                                        }.toString()
                                        val categoryKey = when (selectedGroup) {
                                            GarmentGroup.WOMENS -> "WOMEN"
                                            GarmentGroup.MENS -> "MEN"
                                            GarmentGroup.KIDS -> "CHILDREN"
                                        }
                                        context.startActivity(
                                            TailorProPatternActivity.intent(
                                                context = context,
                                                customerId = requireNotNull(selectedCustomer).id,
                                                garmentId = selectedGarment.id,
                                                garmentCategory = categoryKey,
                                                garmentName = selectedGarment.name,
                                                measurementsJson = json,
                                                model = patternProfile.engineModel
                                            )
                                        )
                                        patternMessage = ""
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkBrown),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("ساخت الگو") }
                    } else {
                        Text("موتور رسم هنوز برای این مدل اتصال تأییدشده ندارد؛ اندازه‌های پیش‌فرض به‌جای اندازه‌های مشتری استفاده نمی‌شوند.", color = MutedBrown, fontSize = 10.sp)
                    }
                }
                if (patternMessage.isNotBlank()) Text(patternMessage, color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                validationMessages.forEach { message ->
                    Text("• $message", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = DarkBrown)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("محاسبه نهایی متراژ", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("پس از تکمیل اندازه‌ها، مشخصات پارچه و الگوی تأییدشده، کل متراژ بر حسب متر با فونت بزرگ در همین قسمت نمایش داده می‌شود.", color = Color.White, fontSize = 11.sp)
                Text("موتور محاسبه دقیق و چیدمان الگو هنوز در حال ساخت است؛ فعلاً عدد تخمینیِ غیرقابل اتکا نمایش داده نمی‌شود.", color = Color(0xFFE8DCCB), fontSize = 10.sp)
            }
        }
    }
}

private fun normalizeMeasurementInput(value: String): String = buildString {
    value.forEach { char ->
        when (char) {
            in '۰'..'۹' -> append(('0'.code + (char.code - '۰'.code)).toChar())
            in '٠'..'٩' -> append(('0'.code + (char.code - '٠'.code)).toChar())
            '٫', ',' -> append('.')
            '٬', ' ' -> Unit
            else -> if (char.isDigit() || char == '.') append(char)
        }
    }
}.let { normalized ->
    val firstDot = normalized.indexOf('.')
    if (firstDot < 0) normalized else normalized.substring(0, firstDot + 1) +
        normalized.substring(firstDot + 1).replace(".", "")
}

private fun formatMeters(value: Double): String =
    NumberFormat.getNumberInstance(Locale("fa", "IR")).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(value)

@Composable
private fun TailorProHome(firstName: String, customerCount: Int, activeOrderCount: Int, readyOrderCount: Int, recentOrders: List<TailorOrder>, onOpenPage: (AppPage) -> Unit, onOpenDrawer: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("TailorPro", color = Brown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(if (firstName.isBlank()) "سلام، به کارگاهت خوش اومدی" else "سلام $firstName جان، خوش اومدی",
                color = DarkBrown, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text("امروز وقت خلق یک زیبایی تازه‌ست", color = MutedBrown, fontSize = 11.sp)
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = DarkBrown)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("شروع یک سفارش تازه", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("ایده‌ات رو به لباس تبدیل کن", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("ثبت مشتری، اندازه‌گیری و طراحی مدل در یک مسیر ساده", color = Color(0xFFE8DCCB), fontSize = 11.sp)
                    Text("＋  سفارش جدید", color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Gold).clickable { onOpenPage(AppPage.ORDERS) }.padding(horizontal = 14.dp, vertical = 9.dp))
                }
                Text("🧵", fontSize = 38.sp)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeading("نمای کلی کارگاه", "آمار کارگاه")
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                StatCard("مشتریان", customerCount.toString(), "پرونده ثبت‌شده", "♙", Modifier.weight(1f))
                StatCard("سفارش فعال", activeOrderCount.toString(), "در حال انجام", "✂", Modifier.weight(1f))
                StatCard("آماده تحویل", readyOrderCount.toString(), "منتظر تحویل", "✓", Modifier.weight(1f))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeading("دسترسی سریع", "ابزارهای خیاطی")
            val modules = listOf(
                ModuleItem("مشتریان", "پرونده و سوابق", "♙", AppPage.CUSTOMERS),
                ModuleItem("اندازه‌گیری", "دفتر اندازه‌ها", "⌁", AppPage.CUSTOMERS),
                ModuleItem("طراحی لباس", "مدل و جزئیات", "✧", AppPage.HOME),
                ModuleItem("الگوسازی", "الگو و اصلاح", "⌗", AppPage.HOME),
                ModuleItem("محاسبه پارچه", "متراژ موردنیاز", "▤", AppPage.FABRIC_CALCULATOR),
                ModuleItem("عکس به الگو", "تحلیل تصویر لباس", "▧", AppPage.HOME),
                ModuleItem("آموزش خیاطی", "آموزش‌های منتخب", "✎", AppPage.TRAINING),
                ModuleItem("تقویم و سفارش‌ها", "برنامه تحویل", "◷", AppPage.CALENDAR)
            )
            modules.chunked(2).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { item -> ModuleCard(item, Modifier.weight(1f)) { onOpenPage(item.page) } }
                }
            }
        }
        Card(Modifier.fillMaxWidth().clickable { onOpenPage(AppPage.SUBSCRIPTION) }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = SoftGold)) {
            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("اشتراک ماهانه TailorPro", color = DarkBrown, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("برای دسترسی به امکانات حرفه‌ای", color = Brown, fontSize = 11.sp)
                }
                Text("خرید اشتراک  ←", color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        RecentOrdersSection(recentOrders, onOpenOrders = { onOpenPage(AppPage.ORDERS) })
        Text("TailorPro  •  نسخه ۰.۲.۰", Modifier.fillMaxWidth(), color = MutedBrown, fontSize = 10.sp)
    }
}

private data class ModuleItem(val title: String, val subtitle: String, val symbol: String, val page: AppPage)

@Composable
private fun ModuleCard(item: ModuleItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Paper), elevation = CardDefaults.cardElevation(1.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(39.dp).clip(RoundedCornerShape(12.dp)).background(SoftGold), contentAlignment = Alignment.Center) {
                Text(item.symbol, color = Brown, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(item.subtitle, color = MutedBrown, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, caption: String, symbol: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Paper), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(symbol, color = Gold, fontSize = 18.sp)
            Text(value, color = DarkBrown, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(title, color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(caption, color = MutedBrown, fontSize = 9.sp)
        }
    }
}

@Composable
private fun SectionHeading(title: String, action: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(action, color = MutedBrown, fontSize = 10.sp)
    }
}

@Composable
private fun RecentOrdersSection(orders: List<TailorOrder>, onOpenOrders: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("پیگیری سفارش‌ها", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("مشاهده همه  ←", color = MutedBrown, fontSize = 10.sp, modifier = Modifier.clickable(onClick = onOpenOrders))
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            if (orders.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("هنوز سفارشی ثبت نشده", color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("بعد از ثبت اولین سفارش، وضعیت آن را همین‌جا می‌بینی.", color = MutedBrown, fontSize = 10.sp)
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    orders.forEachIndexed { index, order ->
                        OrderRow(order.garmentType, "مشتری: " + order.customerName, order.status, if (order.status == "آماده تحویل") Gold else Brown)
                        if (index != orders.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                    }
                }
            }
        }
    }
}
@Composable
private fun OrderRow(name: String, customer: String, status: String, statusColor: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(customer, color = MutedBrown, fontSize = 10.sp)
        }
        Text(status, color = DarkBrown, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(statusColor.copy(alpha = 0.22f)).padding(horizontal = 9.dp, vertical = 6.dp))
    }
}

@Composable
private fun RegistrationPage(firstName: String, lastName: String, phone: String, userId: String, onSave: (String, String, String) -> Unit) {
    var first by remember(firstName) { mutableStateOf(firstName) }
    var last by remember(lastName) { mutableStateOf(lastName) }
    var mobile by remember(phone) { mutableStateOf(phone) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PageTitle("ثبت‌نام و ساخت شناسه", "برای ساخت حساب کاربری اطلاعات زیر را وارد کن")
        OutlinedTextField(first, { first = it }, Modifier.fillMaxWidth(), label = { Text("نام") }, singleLine = true)
        OutlinedTextField(last, { last = it }, Modifier.fillMaxWidth(), label = { Text("نام خانوادگی") }, singleLine = true)
        OutlinedTextField(mobile, { mobile = it }, Modifier.fillMaxWidth(), label = { Text("شماره تلفن همراه") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        if (userId.isNotBlank()) {
            InfoCard("شناسه اختصاصی شما", userId, "این شناسه برای پیگیری حساب و اشتراک شماست.")
        }
        Button(
            onClick = { if (first.isNotBlank() && last.isNotBlank() && mobile.length >= 10) onSave(first.trim(), last.trim(), mobile.trim()) },
            modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown),
            shape = RoundedCornerShape(13.dp)
        ) { Text(if (userId.isBlank()) "ثبت اطلاعات و ساخت شناسه" else "ذخیره تغییرات") }
        Text("اطلاعات حساب روی همین دستگاه ذخیره می‌شود. برای ثبت‌نام نهایی و بازیابی حساب روی دستگاه دیگر، اتصال به سرور لازم است.",
            color = MutedBrown, fontSize = 11.sp)
    }
}

@Composable
private fun SubscriptionPage(firstName: String, userId: String, onRegister: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageTitle("اشتراک ماهانه", if (firstName.isBlank()) "برای فعال‌سازی اشتراک ابتدا ثبت‌نام کن" else "اشتراک ویژه $firstName")
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = DarkBrown)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("TAILORPRO PREMIUM", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("یک ماه دسترسی حرفه‌ای", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Text(MONTHLY_PRICE_LABEL, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("پس از اتصال درگاه پرداخت، اشتراک فقط با تأیید موفق پرداخت از سمت سرور فعال خواهد شد.",
                    color = Color(0xFFE8DCCB), fontSize = 11.sp)
            }
        }
        InfoCard("وضعیت اشتراک", "غیرفعال", "تا زمان تأیید پرداخت، دسترسی اشتراکی فعال نمی‌شود.")
        if (userId.isNotBlank()) InfoCard("شناسه کاربری", userId, "این شناسه را هنگام پیگیری پرداخت نگه دار.")
        Button(onClick = onRegister, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown), shape = RoundedCornerShape(13.dp)) {
            Text(if (userId.isBlank()) "ثبت‌نام برای خرید اشتراک" else "ویرایش اطلاعات ثبت‌نام")
        }
        Text("درگاه پرداخت و پنل تأیید تراکنش هنوز به پروژه متصل نشده‌اند؛ بنابراین در این نسخه پرداخت آزمایشی انجام نمی‌شود و اشتراکی به‌صورت صوری فعال نخواهد شد.",
            color = MutedBrown, fontSize = 11.sp)
    }
}

@Composable
private fun SupportPage(userId: String) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageTitle("پشتیبانی", "برای راهنمایی، مشکل حساب یا پیگیری اشتراک")
        InfoCard("پشتیبانی در روبیکا", RUBIKA_SUPPORT_ID, "شناسه روبیکای رسمی پس از دریافت از مدیر در این قسمت قرار می‌گیرد.")
        if (userId.isNotBlank()) InfoCard("شناسه کاربری شما", userId, "این شناسه را برای پیگیری سریع‌تر ارسال کن.")
        Text("ساعات پاسخ‌گویی و راه ارتباطی تکمیلی بعداً از پنل مدیریت قابل تنظیم خواهد بود.", color = MutedBrown, fontSize = 11.sp)
    }
}

@Composable
private fun ProfilePage(firstName: String, lastName: String, phone: String, userId: String, onRegister: () -> Unit, onSubscription: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageTitle("حساب کاربری", "مشخصات و وضعیت اشتراک")
        InfoCard("نام و نام خانوادگی", "$firstName $lastName".trim().ifBlank { "ثبت نشده" }, "اطلاعات حساب")
        InfoCard("شماره تلفن", phone.ifBlank { "ثبت نشده" }, "شماره تماس ثبت‌شده")
        InfoCard("شناسه کاربری", userId.ifBlank { "هنوز ساخته نشده" }, "شناسه اختصاصی TailorPro")
        InfoCard("اشتراک", "غیرفعال", "پس از پرداخت تأییدشده فعال می‌شود.")
        Button(onClick = onRegister, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown)) { Text("ویرایش اطلاعات") }
        OutlinedButton(onClick = onSubscription, modifier = Modifier.fillMaxWidth()) { Text("مشاهده اشتراک ماهانه") }
    }
}

@Composable
private fun FinancePage(
    customers: List<TailorCustomer>,
    orders: List<TailorOrder>,
    payments: List<TailorPayment>,
    onAddPayment: (TailorOrder, Long, String, String) -> Unit
) {
    var selectedOrder by remember { mutableStateOf<TailorOrder?>(null) }
    var orderMenu by remember { mutableStateOf(false) }
    var paymentAmount by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("نقدی") }
    var paymentNotes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val outstanding = orders.filter { it.status != "لغوشده" }.sumOf { it.remaining }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PageTitle("حساب مشتریان", "ثبت دریافت‌ها و پیگیری مانده هر سفارش")
        FinanceSummaryCard("مجموع مانده قابل دریافت", moneyLabel(outstanding), SoftGold, Modifier.fillMaxWidth())
        Text("مانده حساب مشتریان", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        val customersWithBalance = customers.mapNotNull { customer ->            val customerOrders = orders.filter { it.customerId == customer.id && it.status != "لغوشده" }
            val balance = customerOrders.sumOf { it.remaining }
            if (balance > 0L || customerOrders.isNotEmpty()) Triple(customer, customerOrders, balance) else null
        }
        if (customersWithBalance.isEmpty()) {
            InfoCard("هنوز حسابی برای نمایش نیست", "بعد از ثبت سفارش اینجا می‌بینی", "مانده هر مشتری از روی سفارش‌ها و پرداخت‌های ثبت‌شده محاسبه می‌شود.")
        } else customersWithBalance.forEach { (customer, customerOrders, balance) ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(customer.fullName, color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(moneyLabel(balance), color = if (balance > 0L) Brown else MutedBrown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${customerOrders.size} سفارش • ${customer.phone.ifBlank { "بدون شماره تماس" }}", color = MutedBrown, fontSize = 10.sp)
                    customerOrders.filter { it.remaining > 0L }.forEach { order ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(order.garmentType + " • " + order.status, color = MutedBrown, fontSize = 10.sp)
                            Text(moneyLabel(order.remaining), color = Brown, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("ثبت دریافت از مشتری", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Box {
                    OutlinedTextField(
                        value = selectedOrder?.let { "${it.garmentType} • ${it.customerName} • مانده ${moneyLabel(it.remaining)}" } ?: "انتخاب سفارش",
                        onValueChange = {}, readOnly = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("سفارش مربوط به پرداخت") },
                        trailingIcon = { Text("⌄", color = Brown, modifier = Modifier.clickable { orderMenu = true }.padding(8.dp)) }
                    )
                    Box(Modifier.matchParentSize().clickable { orderMenu = true })
                    DropdownMenu(expanded = orderMenu, onDismissRequest = { orderMenu = false }) {
                        orders.filter { it.status != "لغوشده" && it.remaining > 0L }.forEach { order ->
                            DropdownMenuItem(
                                text = { Text("${order.garmentType} • ${order.customerName} • ${moneyLabel(order.remaining)}") },
                                onClick = { selectedOrder = order; orderMenu = false; error = "" }
                            )
                        }
                    }
                }
                OutlinedTextField(paymentAmount, { paymentAmount = it.toLatinDigits().filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("مبلغ دریافتی (تومان)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("نقدی", "کارت‌به‌کارت", "کارت‌خوان", "واریز").forEach { method ->
                        FilterChip(selected = paymentMethod == method, onClick = { paymentMethod = method }, label = { Text(method, fontSize = 10.sp) })
                    }
                }
                OutlinedTextField(paymentNotes, { paymentNotes = it }, Modifier.fillMaxWidth(), label = { Text("توضیحات دریافت") }, singleLine = true)
                if (error.isNotBlank()) Text(error, color = Color(0xFFB3261E), fontSize = 11.sp)
                Button(onClick = {
                    val amount = paymentAmount.toLongOrNull()
                    when {
                        selectedOrder == null -> error = "ابتدا سفارش مربوط به پرداخت را انتخاب کن."
                        amount == null || amount <= 0L -> error = "مبلغ دریافتی را درست وارد کن."
                        amount > (selectedOrder?.remaining ?: 0L) -> error = "مبلغ از مانده سفارش بیشتر است."
                        else -> {
                            onAddPayment(selectedOrder!!, amount, paymentMethod, paymentNotes)
                            paymentAmount = ""; paymentNotes = ""; error = ""; selectedOrder = null
                        }
                    }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown), shape = RoundedCornerShape(12.dp)) {
                    Text("＋ ثبت دریافت")
                }
            }
        }
        Text("سوابق دریافت", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (payments.isEmpty()) InfoCard("هنوز دریافتی ثبت نشده", "اولین پرداخت را ثبت کن", "هر دریافت همراه با سفارش، تاریخ و روش پرداخت ذخیره می‌شود.")
        else payments.take(12).forEach { item ->
            FinanceEntryCard(item.customerName.ifBlank { "مشتری ثبت‌نشده" }, item.method + " • " + persianDate(item.paidAt), moneyLabel(item.amount), item.notes)
        }
    }
}

@Composable
private fun FinanceSummaryCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Brown, fontSize = 10.sp)
            Text(value, color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun FinanceEntryCard(title: String, subtitle: String, amount: String, notes: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(subtitle + if (notes.isNotBlank()) " • " + notes else "", color = MutedBrown, fontSize = 10.sp)
            }
            Text(amount, color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ReminderCenterPage(orders: List<TailorOrder>, onOpenOrders: () -> Unit) {
    val reminders = orders.filter { it.status != "تحویل‌شده" && it.status != "لغوشده" && reminderCategory(it.dueDate) != null }
        .sortedBy { normalizeJalaliDate(it.dueDate) }
    val overdue = reminders.count { reminderCategory(it.dueDate) == "overdue" }
    val today = reminders.count { reminderCategory(it.dueDate) == "today" }
    val upcoming = reminders.count { reminderCategory(it.dueDate) == "soon" }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PageTitle("یادآوری‌های کارگاه", "موعد تحویل، سفارش‌های عقب‌افتاده و پیگیری کارها")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderCountCard("عقب‌افتاده", overdue.toString(), Color(0xFFF7DFDA), Modifier.weight(1f))
            ReminderCountCard("امروز", today.toString(), SoftGold, Modifier.weight(1f))
            ReminderCountCard("نزدیک", upcoming.toString(), Color(0xFFE5EBDD), Modifier.weight(1f))
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("اعلان‌های خودکار", color = DarkBrown, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("TailorPro برای موعد امروز، دو روز آینده و سفارش‌های عقب‌افتاده اعلان می‌فرستد. زمان اجرای اعلان‌ها به محدودیت‌های باتری و اعلان‌های گوشی بستگی دارد.", color = MutedBrown, fontSize = 11.sp)
            }
        }
        Text("موعدهای نیازمند پیگیری", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (reminders.isEmpty()) {
            InfoCard("فعلاً یادآوری فعالی نداری", "همه‌چیز مرتب است", "برای سفارش‌ها تاریخ تحویل ثبت کن تا در این بخش پیگیری شوند.")
        } else reminders.forEach { order ->
            val category = reminderCategory(order.dueDate)
            val label = when (category) {
                "overdue" -> "عقب‌افتاده"
                "today" -> "موعد امروز"
                else -> "نزدیک به تحویل"
            }
            val tone = if (category == "overdue") Color(0xFFF7DFDA) else if (category == "today") SoftGold else Color(0xFFE5EBDD)
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(order.garmentType, color = DarkBrown, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(label, color = Brown, fontSize = 10.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(tone).padding(horizontal = 9.dp, vertical = 6.dp))
                    }
                    Text(order.customerName, color = MutedBrown, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("تحویل: " + order.dueDate, color = MutedBrown, fontSize = 10.sp)
                        Text("مانده: " + moneyLabel(order.remaining), color = Brown, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Button(onClick = onOpenOrders, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown), shape = RoundedCornerShape(13.dp)) {
            Text("مدیریت سفارش‌ها")
        }
    }
}

@Composable
private fun ReminderCountCard(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Brown, fontSize = 10.sp)
            Text(value, color = DarkBrown, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private fun reminderCategory(value: String): String? {
    val due = parseJalaliDate(value) ?: return null
    val now = PersianCalendar(Locale("fa", "IR")).apply {
        time = Date()
        set(IcuCalendar.HOUR_OF_DAY, 0)
        set(IcuCalendar.MINUTE, 0)
        set(IcuCalendar.SECOND, 0)
        set(IcuCalendar.MILLISECOND, 0)
    }
    val diff = due.get(IcuCalendar.JULIAN_DAY) - now.get(IcuCalendar.JULIAN_DAY)
    return when {
        diff < 0 -> "overdue"
        diff == 0 -> "today"
        diff <= 2 -> "soon"
        else -> null
    }
}

private fun parseJalaliDate(value: String): PersianCalendar? {
    val digits = value.map { ch ->
        when (ch) {
            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
            else -> ch
        }
    }.joinToString("")
    val parts = digits.split('/', '-', '.', ' ').filter { it.isNotBlank() }
    if (parts.size != 3) return null
    val year = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    if (year !in 1300..1500 || month !in 1..12 || day !in 1..31) return null
    val parsed = runCatching {
        PersianCalendar(Locale("fa", "IR")).apply {
            clear()
            set(IcuCalendar.YEAR, year)
            set(IcuCalendar.MONTH, month - 1)
            set(IcuCalendar.DAY_OF_MONTH, day)
            set(IcuCalendar.HOUR_OF_DAY, 0)
            set(IcuCalendar.MINUTE, 0)
            set(IcuCalendar.SECOND, 0)
            set(IcuCalendar.MILLISECOND, 0)
        }
    }.getOrNull() ?: return null
    return parsed.takeIf {
        it.get(IcuCalendar.YEAR) == year &&
            it.get(IcuCalendar.MONTH) == month - 1 &&
            it.get(IcuCalendar.DAY_OF_MONTH) == day
    }
}

@Composable
private fun WorkshopCalendarPage(orders: List<TailorOrder>, onOpenOrders: () -> Unit) {
    val initial = remember {
        PersianCalendar().apply { time = Date(); set(IcuCalendar.DAY_OF_MONTH, 1) }.timeInMillis
    }
    var monthMillis by remember { mutableLongStateOf(initial) }
    val monthCalendar = remember(monthMillis) {
        PersianCalendar().apply { timeInMillis = monthMillis; set(IcuCalendar.DAY_OF_MONTH, 1) }
    }
    val year = monthCalendar.get(IcuCalendar.YEAR)
    val month = monthCalendar.get(IcuCalendar.MONTH)
    val daysInMonth = monthCalendar.getActualMaximum(IcuCalendar.DAY_OF_MONTH)
    val firstDayOffset = (monthCalendar.get(IcuCalendar.DAY_OF_WEEK) + 5) % 7
    val today = remember {
        PersianCalendar().apply { time = Date() }
    }
    var selectedDay by remember { mutableIntStateOf(today.get(IcuCalendar.DAY_OF_MONTH)) }
    val monthTitle = remember(monthMillis) {
        SimpleDateFormat("MMMM yyyy", Locale("fa", "IR")).apply {
            calendar = monthCalendar
        }.format(monthCalendar.time)
    }
    val selectedKey = jalaliDateKey(year, month + 1, selectedDay)
    val selectedOrders = orders.filter { normalizeJalaliDate(it.dueDate) == selectedKey }
    val scheduledCount = orders.count { normalizeJalaliDate(it.dueDate).startsWith("%04d/%02d".format(Locale.ROOT, year, month + 1)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageTitle("تقویم کارگاه", "برنامه تحویل و زمان‌بندی سفارش‌ها")
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("‹", color = Brown, fontSize = 26.sp, modifier = Modifier.clip(CircleShape).clickable {
                        val c = PersianCalendar().apply { timeInMillis = monthMillis; add(IcuCalendar.MONTH, -1); set(IcuCalendar.DAY_OF_MONTH, 1) }
                        monthMillis = c.timeInMillis
                        selectedDay = 1
                    }.padding(horizontal = 12.dp, vertical = 2.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(monthTitle, color = DarkBrown, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        Text("$scheduledCount سفارش با موعد این ماه", color = MutedBrown, fontSize = 10.sp)
                    }
                    Text("›", color = Brown, fontSize = 26.sp, modifier = Modifier.clip(CircleShape).clickable {
                        val c = PersianCalendar().apply { timeInMillis = monthMillis; add(IcuCalendar.MONTH, 1); set(IcuCalendar.DAY_OF_MONTH, 1) }
                        monthMillis = c.timeInMillis
                        selectedDay = 1
                    }.padding(horizontal = 12.dp, vertical = 2.dp))
                }
                val weekDays = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
                Row(Modifier.fillMaxWidth()) {
                    weekDays.forEach { day ->
                        Box(Modifier.weight(1f).height(30.dp), contentAlignment = Alignment.Center) {
                            Text(day, color = MutedBrown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                val cells = (0 until firstDayOffset).map { 0 } + (1..daysInMonth).toList()
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            val hasOrder = day > 0 && orders.any { normalizeJalaliDate(it.dueDate) == jalaliDateKey(year, month + 1, day) }
                            val isSelected = day == selectedDay
                            Box(
                                Modifier.weight(1f).padding(2.dp).height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) Brown else if (hasOrder) SoftGold else Color.Transparent)
                                    .then(if (day > 0) Modifier.clickable { selectedDay = day } else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day > 0) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(day.toString().toPersianDigits(), color = if (isSelected) Color.White else DarkBrown, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                                        if (hasOrder) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) Gold else Brown))
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) {
                            Spacer(Modifier.weight(1f).height(42.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("● موعد سفارش", color = Brown, fontSize = 10.sp)
                    Text("امروز: ${today.get(IcuCalendar.DAY_OF_MONTH).toString().toPersianDigits()}", color = MutedBrown, fontSize = 10.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("سفارش‌های روز انتخاب‌شده", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(jalaliDateKey(year, month + 1, selectedDay).toPersianDigits(), color = MutedBrown, fontSize = 11.sp)
            }
            TextButton(onClick = onOpenOrders) { Text("همه سفارش‌ها") }
        }
        if (selectedOrders.isEmpty()) {
            InfoCard("سفارشی برای این روز نیست", "روز دیگری را انتخاب کن", "روزهایی که موعد تحویل دارند با نقطه قهوه‌ای مشخص شده‌اند.")
        } else selectedOrders.forEach { order ->
            CalendarOrderItem(order)
        }
        Button(onClick = onOpenOrders, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown), shape = RoundedCornerShape(13.dp)) {
            Text("＋ ثبت یا مدیریت سفارش")
        }
    }
}

@Composable
private fun CalendarOrderItem(order: TailorOrder) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(order.garmentType, color = DarkBrown, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(order.status, color = Brown, fontSize = 10.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SoftGold).padding(horizontal = 9.dp, vertical = 5.dp))
            }
            Text(order.customerName, color = MutedBrown, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("مبلغ کل: " + moneyLabel(order.totalAmount), color = DarkBrown, fontSize = 10.sp)
                Text("مانده: " + moneyLabel(order.remaining), color = Brown, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (order.description.isNotBlank()) Text(order.description, color = MutedBrown, fontSize = 10.sp)
        }
    }
}

private fun jalaliDateKey(year: Int, month: Int, day: Int): String =
    "%04d/%02d/%02d".format(Locale.ROOT, year, month, day)

private fun normalizeJalaliDate(value: String): String {
    val date = parseJalaliDate(value) ?: return ""
    return jalaliDateKey(
        date.get(IcuCalendar.YEAR),
        date.get(IcuCalendar.MONTH) + 1,
        date.get(IcuCalendar.DAY_OF_MONTH)
    )
}

private fun String.toPersianDigits(): String = map { ch ->
    if (ch in '0'..'9') ('۰'.code + ch.code - '0'.code).toChar() else ch
}.joinToString("")

@Composable
private fun OrdersPage(
    customers: List<TailorCustomer>,
    orders: List<TailorOrder>,
    onAddOrder: (Long?, String, String, String, String, Long, Long, String) -> Unit,
    onStatusChange: (TailorOrder, String) -> Unit
) {
    var selectedCustomer by remember { mutableStateOf<TailorCustomer?>(null) }
    var customerMenu by remember { mutableStateOf(false) }
    var garmentMenu by remember { mutableStateOf(false) }
    var garment by remember { mutableStateOf("مانتو") }
    var description by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var deposit by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf("") }
    val garments = listOf("مانتو", "شلوار", "پیراهن", "لباس مجلسی", "کت و دامن", "لباس کودک", "سایر")
    val activeCount = orders.count { it.status != "تحویل‌شده" && it.status != "لغوشده" }
    val remainingTotal = orders.filter { it.status != "لغوشده" }.sumOf { it.remaining }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PageTitle("مدیریت سفارش‌ها", "ثبت سفارش، زمان تحویل و حساب مالی هر کار")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            SummaryMiniCard("سفارش‌های فعال", activeCount.toString(), Modifier.weight(1f))
            SummaryMiniCard("مانده دریافتی", moneyLabel(remainingTotal), Modifier.weight(1f))
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("ثبت سفارش تازه", color = DarkBrown, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Box {
                    OutlinedTextField(
                        value = selectedCustomer?.fullName ?: "بدون پرونده مشتری",
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth().clickable { customerMenu = true },
                        readOnly = true,
                        label = { Text("مشتری") },
                        trailingIcon = { Text("⌄", color = Brown, modifier = Modifier.clickable { customerMenu = true }.padding(8.dp)) }
                    )
                    DropdownMenu(expanded = customerMenu, onDismissRequest = { customerMenu = false }) {
                        DropdownMenuItem(text = { Text("بدون پرونده مشتری") }, onClick = { selectedCustomer = null; customerMenu = false })
                        customers.forEach { customer ->
                            DropdownMenuItem(text = { Text(customer.fullName) }, onClick = { selectedCustomer = customer; customerMenu = false })
                        }
                    }
                }
                Box {
                    OutlinedTextField(
                        value = garment, onValueChange = {}, readOnly = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("نوع لباس") },
                        trailingIcon = { Text("⌄", color = Brown, modifier = Modifier.clickable { garmentMenu = true }.padding(8.dp)) }
                    )
                    Box(Modifier.matchParentSize().clickable { garmentMenu = true })
                    DropdownMenu(expanded = garmentMenu, onDismissRequest = { garmentMenu = false }) {
                        garments.forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { garment = item; garmentMenu = false }) }
                    }
                }
                OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("شرح سفارش / مدل") }, minLines = 2)
                OutlinedTextField(dueDate, { dueDate = it }, Modifier.fillMaxWidth(), label = { Text("تاریخ تحویل (مثلاً ۱۴۰۵/۰۹/۱۵)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(total, { total = it.toLatinDigits().filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("مبلغ کل (تومان)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(deposit, { deposit = it.toLatinDigits().filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("بیعانه (تومان)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("یادداشت کارگاه") }, minLines = 2)
                if (formError.isNotBlank()) Text(formError, color = Color(0xFFB3261E), fontSize = 11.sp)
                Button(
                    onClick = {
                        val totalValue = total.toLongOrNull()
                        val depositValue = deposit.toLongOrNull() ?: 0L
                        when {
                            garment.isBlank() -> formError = "نوع لباس را مشخص کن."
                            dueDate.isNotBlank() && parseJalaliDate(dueDate) == null -> formError = "تاریخ تحویل را به شکل معتبر سال/ماه/روز وارد کن."
                            totalValue == null || totalValue <= 0L -> formError = "مبلغ کل سفارش را به تومان وارد کن."
                            depositValue > totalValue -> formError = "بیعانه نمی‌تواند بیشتر از مبلغ کل باشد."
                            else -> {
                                onAddOrder(selectedCustomer?.id, selectedCustomer?.fullName ?: "مشتری ثبت‌نشده", garment, description, dueDate, totalValue, depositValue, notes)
                                description = ""; dueDate = ""; total = ""; deposit = ""; notes = ""; formError = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Brown),
                    shape = RoundedCornerShape(13.dp)
                ) { Text("＋ ثبت سفارش") }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("فهرست سفارش‌ها", color = DarkBrown, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("${orders.size} سفارش", color = MutedBrown, fontSize = 11.sp)
        }
        if (orders.isEmpty()) {
            InfoCard("هنوز سفارشی ثبت نشده", "اولین سفارش کارگاه را بساز", "سفارش‌ها همراه با مبلغ، بیعانه و موعد تحویل در اینجا نگهداری می‌شوند.")
        } else orders.forEach { order ->
            OrderCard(order = order, onStatusChange = { next -> onStatusChange(order, next) })
        }
    }
}

@Composable
private fun SummaryMiniCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = SoftGold)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Brown, fontSize = 10.sp)
            Text(value, color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun OrderCard(order: TailorOrder, onStatusChange: (String) -> Unit) {
    val statuses = listOf("ثبت‌شده", "در حال برش", "در حال دوخت", "آماده پرو", "آماده تحویل", "تحویل‌شده", "لغوشده")
    var menuExpanded by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Paper), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(order.garmentType, color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(order.customerName, color = MutedBrown, fontSize = 11.sp)
                }
                Box {
                    Text(order.status + "  ⌄", color = Brown, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(SoftGold).clickable { menuExpanded = true }.padding(horizontal = 10.dp, vertical = 8.dp))
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        statuses.forEach { status ->
                            DropdownMenuItem(text = { Text(status) }, onClick = { onStatusChange(status); menuExpanded = false })
                        }
                    }
                }
            }
            if (order.description.isNotBlank()) Text(order.description, color = DarkBrown, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("تحویل: " + order.dueDate.ifBlank { "تعیین نشده" }, color = MutedBrown, fontSize = 10.sp)
                Text("کل: ${moneyLabel(order.totalAmount)}", color = DarkBrown, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
            Divider(color = Line)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("بیعانه: ${moneyLabel(order.deposit)}", color = MutedBrown, fontSize = 10.sp)
                Text("مانده: ${moneyLabel(order.remaining)}", color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (order.notes.isNotBlank()) Text("یادداشت: ${order.notes}", color = MutedBrown, fontSize = 10.sp)
        }
    }
}

private fun String.toLatinDigits(): String = map { ch ->
    when (ch) {
        in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
        in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
        else -> ch
    }
}.joinToString("")

private fun moneyLabel(amount: Long): String =
    NumberFormat.getIntegerInstance(Locale("fa", "IR")).format(amount) + " تومان"


@Composable
private fun CustomersPage(
    customers: List<TailorCustomer>,
    onAddCustomer: (String, String, String, String) -> Unit,
    onOpenCustomer: (TailorCustomer) -> Unit
) {
    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageTitle("دفتر مشتریان", "پرونده مشتری‌ها و سوابق اندازه‌گیری")
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("ثبت مشتری جدید", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(first, { first = it }, Modifier.fillMaxWidth(), label = { Text("نام") }, singleLine = true)
                OutlinedTextField(last, { last = it }, Modifier.fillMaxWidth(), label = { Text("نام خانوادگی") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("شماره تماس") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("یادداشت اولیه (اختیاری)") }, minLines = 2)
                Button(onClick = {
                    if (first.isNotBlank() && last.isNotBlank()) {
                        onAddCustomer(first.trim(), last.trim(), phone.trim(), notes.trim())
                        first = ""; last = ""; phone = ""; notes = ""
                    }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brown), shape = RoundedCornerShape(12.dp)) {
                    Text("＋ ثبت مشتری")
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("مشتریان ثبت‌شده", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("${customers.size} پرونده", color = MutedBrown, fontSize = 11.sp)
        }
        if (customers.isEmpty()) {
            InfoCard("هنوز مشتری ثبت نشده", "اولین پرونده را بساز", "بعد از ثبت مشتری، می‌توانی اندازه‌ها و سوابق او را نگهداری کنی.")
        } else customers.forEach { customer ->
            Card(Modifier.fillMaxWidth().clickable { onOpenCustomer(customer) }, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(SoftGold), contentAlignment = Alignment.Center) { Text("♙", color = Brown, fontSize = 21.sp) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(customer.fullName, color = DarkBrown, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(customer.phone.ifBlank { "شماره تماس ثبت نشده" }, color = MutedBrown, fontSize = 11.sp)
                    }
                    Text("پرونده و اندازه‌ها  ←", color = Brown, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CustomerProfilePage(
    customer: TailorCustomer,
    orders: List<TailorOrder>,
    measurements: List<TailorMeasurement>,
    payments: List<TailorPayment>,
    onUpdateCustomer: (Long, String, String, String, String) -> Unit,
    onPhotoPathChanged: (Long, String) -> Unit,
    onOpenMeasurements: () -> Unit,
    onOpenPattern: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var editMode by remember(customer.id) { mutableStateOf(false) }
    var firstName by remember(customer.id) { mutableStateOf(customer.firstName) }
    var lastName by remember(customer.id) { mutableStateOf(customer.lastName) }
    var phone by remember(customer.id) { mutableStateOf(customer.phone) }
    var notes by remember(customer.id) { mutableStateOf(customer.notes) }
    var photoError by remember(customer.id) { mutableStateOf("") }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            var createdFile: File? = null
            try {
                val photoDirectory = File(context.filesDir, "customer_photos").apply { mkdirs() }
                val destination = File(photoDirectory, "${UUID.randomUUID()}.img")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("امکان خواندن تصویر انتخاب‌شده وجود ندارد")
                createdFile = destination
                val oldPath = customer.photoPath
                onPhotoPathChanged(customer.id, "customer_photos/${destination.name}")
                if (oldPath.isNotBlank()) {
                    val oldFile = File(context.filesDir, oldPath).canonicalFile
                    if (oldFile.parentFile == photoDirectory.canonicalFile) oldFile.delete()
                }
                photoError = ""
            } catch (error: Exception) {
                createdFile?.delete()
                photoError = "ذخیره عکس انجام نشد؛ دوباره تلاش کن"
            }
        }
    }
    val photoBitmap = remember(customer.photoPath) {
        if (customer.photoPath.isBlank()) null
        else BitmapFactory.decodeFile(File(context.filesDir, customer.photoPath).absolutePath)?.asImageBitmap()
    }
    val activeOrders = orders.filter { it.status != "لغوشده" }
    val balance = activeOrders.sumOf { it.remaining }
    val customerPayments = payments.sortedByDescending { it.paidAt }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("‹ بازگشت به مشتریان", color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
            Column(Modifier.fillMaxWidth().padding(17.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(88.dp).clip(CircleShape).background(SoftGold), contentAlignment = Alignment.Center) {
                    if (photoBitmap != null) {
                        Image(photoBitmap, contentDescription = "عکس مشتری", modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Text("♙", color = Brown, fontSize = 35.sp)
                    }
                }
                Text(customer.fullName, color = DarkBrown, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(customer.phone.ifBlank { "شماره تماس ثبت نشده" }, color = MutedBrown, fontSize = 12.sp)
                Text("عضویت از " + persianDate(customer.createdAt), color = MutedBrown, fontSize = 10.sp)
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (photoBitmap == null) "＋ افزودن عکس مشتری" else "تغییر عکس مشتری") }
                if (photoError.isNotBlank()) Text(photoError, color = MaterialTheme.colorScheme.error, fontSize = 10.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            PageTitle("اطلاعات مشتری", "مشخصات و یادداشت‌های پرونده")
            TextButton(onClick = { editMode = !editMode }) { Text(if (editMode) "انصراف" else "ویرایش") }
        }
        if (editMode) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(firstName, { firstName = it }, Modifier.fillMaxWidth(), label = { Text("نام") }, singleLine = true)
                    OutlinedTextField(lastName, { lastName = it }, Modifier.fillMaxWidth(), label = { Text("نام خانوادگی") }, singleLine = true)
                    OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("شماره تماس") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("یادداشت پرونده") }, minLines = 2)
                    Button(
                        onClick = {
                            onUpdateCustomer(customer.id, firstName.trim(), lastName.trim(), phone.trim(), notes.trim())
                            editMode = false
                        },
                        enabled = firstName.isNotBlank() && lastName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Brown),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("ذخیره تغییرات") }
                }
            }
        } else {
            InfoCard("نام و نام خانوادگی", customer.fullName, "نام ثبت‌شده در دفتر مشتریان")
            InfoCard("شماره تماس", customer.phone.ifBlank { "ثبت نشده" }, "راه ارتباطی مشتری")
            if (customer.notes.isNotBlank()) InfoCard("یادداشت پرونده", customer.notes, "یادداشت‌های ثبت‌شده برای این مشتری")
        }
        PageTitle("خلاصه حساب", "مانده سفارش‌های غیرلغوشده")
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = SoftGold)) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("مانده قابل دریافت", color = Brown, fontSize = 11.sp)
                Text(moneyLabel(balance), color = DarkBrown, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Text(activeOrders.size.toString() + " سفارش فعال یا تکمیل‌شده", color = MutedBrown, fontSize = 10.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("سفارش‌های مشتری", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(orders.size.toString() + " سفارش", color = MutedBrown, fontSize = 10.sp)
        }
        if (orders.isEmpty()) InfoCard("هنوز سفارشی ثبت نشده", "سفارش‌های این مشتری اینجا نمایش داده می‌شود", "هنگام ثبت سفارش، این پرونده به‌صورت خودکار به‌روز می‌شود.")
        else orders.sortedByDescending { it.createdAt }.forEach { order ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(order.garmentType, color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(order.status, color = Brown, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    if (order.description.isNotBlank()) Text(order.description, color = MutedBrown, fontSize = 10.sp)
                    Text("موعد تحویل: " + order.dueDate.ifBlank { "تعیین نشده" }, color = MutedBrown, fontSize = 10.sp)
                    Divider(color = Line)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("مبلغ کل: " + moneyLabel(order.totalAmount), color = DarkBrown, fontSize = 10.sp)
                        Text("پرداخت‌شده: " + moneyLabel(order.deposit), color = MutedBrown, fontSize = 10.sp)
                    }
                    Text("مانده: " + moneyLabel(order.remaining), color = if (order.remaining > 0L) Brown else MutedBrown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("اندازه‌گیری‌های اخیر", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenMeasurements) { Text("ثبت / مشاهده همه") }
                TextButton(onClick = onOpenPattern) { Text("انتخاب مدل و ساخت الگو") }
            }
        }
        if (measurements.isEmpty()) InfoCard("اندازه‌ای ثبت نشده", "دفتر اندازه‌گیری خالی است", "اندازه‌های جدید را از همین پرونده ثبت کن.")
        else measurements.take(3).forEach { item ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(persianDate(item.measuredAt), color = Brown, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(listOf("سینه: " + item.bust, "کمر: " + item.waist, "باسن: " + item.hip, "سرشانه: " + item.shoulder, "قد آستین: " + item.sleeve, "قد لباس: " + item.dressLength).filterNot { it.endsWith(": ") }.joinToString("  •  "), color = DarkBrown, fontSize = 10.sp)
                }
            }
        }
        Text("سوابق دریافت", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (customerPayments.isEmpty()) InfoCard("دریافتی ثبت نشده", "سوابق پرداخت اینجا نمایش داده می‌شود", "بیعانه و دریافت‌های بعدی در پرونده مشتری نگهداری می‌شوند.")
        else customerPayments.take(5).forEach { payment ->
            FinanceEntryCard(payment.method + " • " + persianDate(payment.paidAt), payment.notes.ifBlank { "پرداخت ثبت‌شده" }, moneyLabel(payment.amount), "")
        }
    }
}

@Composable
private fun MeasurementsPage(
    customer: TailorCustomer,
    measurements: List<TailorMeasurement>,
    onSave: (Map<GarmentMeasurementKey, Double>, String) -> Unit,
    onUpdate: (Long, Map<GarmentMeasurementKey, Double>, String) -> Boolean,
    onBack: () -> Unit
) {
    val storedBodyValues = remember(customer.id, measurements) {
        CustomerPatternDraftAdapter.latestKnownBodyValues(
            measurements.sortedWith(compareByDescending<TailorMeasurement> { it.measuredAt }.thenByDescending { it.id })
                .map { it.detailedValues() }
        )
    }
    val values = remember(customer.id) {
        mutableStateMapOf<GarmentMeasurementKey, String>().apply {
            storedBodyValues.forEach { (key, value) -> put(key, value.toString()) }
        }
    }
    val editedMeasurementKeys = remember(customer.id) { mutableSetOf<GarmentMeasurementKey>() }
    var selectedGroup by remember(customer.id) { mutableStateOf(GarmentGroup.WOMENS) }
    var selectedGarment by remember(customer.id) {
        mutableStateOf(GarmentCatalog.inGroup(GarmentGroup.WOMENS).first())
    }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var garmentMenuExpanded by remember { mutableStateOf(false) }
    var notes by remember(customer.id) { mutableStateOf("") }
    var measurementError by remember(customer.id) { mutableStateOf("") }
    var editingMeasurementId by remember(customer.id) { mutableStateOf<Long?>(null) }

    val activeFields = if (editingMeasurementId != null) {
        MeasurementCatalog.fields.filter {
            it.key in values.keys && it.kind == MeasurementValueKind.BODY
        }
    } else {
        MeasurementCatalog.fieldsFor(selectedGarment).filter {
            it.kind == MeasurementValueKind.BODY
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "‹ بازگشت به پرونده مشتری",
            color = Brown,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onBack)
        )
        PageTitle(customer.fullName, "ثبت فقط اندازه‌های ضروری مدل انتخابی • واحد سانتی‌متر")

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("انتخاب لباس مشتری", color = DarkBrown, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "ابتدا گروه و مدل لباسی را که مشتری سفارش داده انتخاب کن؛ فقط اندازه‌های بدنی لازم برای همان مدل نمایش داده می‌شوند.",
                    color = MutedBrown,
                    fontSize = 10.sp
                )
                Box {
                    OutlinedButton(
                        onClick = { groupMenuExpanded = true },
                        enabled = editingMeasurementId == null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(selectedGroup.title, modifier = Modifier.weight(1f), color = DarkBrown)
                        Text("⌄", color = Brown)
                    }
                    DropdownMenu(
                        expanded = groupMenuExpanded,
                        onDismissRequest = { groupMenuExpanded = false }
                    ) {
                        GarmentCatalog.categories.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.title, color = DarkBrown) },
                                onClick = {
                                    selectedGroup = group
                                    GarmentCatalog.inGroup(group).firstOrNull()?.let { selectedGarment = it }
                                    measurementError = ""
                                    groupMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { garmentMenuExpanded = true },
                        enabled = editingMeasurementId == null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(selectedGarment.name, modifier = Modifier.weight(1f), color = DarkBrown)
                        Text("⌄", color = Brown)
                    }
                    DropdownMenu(
                        expanded = garmentMenuExpanded,
                        onDismissRequest = { garmentMenuExpanded = false },
                        modifier = Modifier.heightIn(max = 380.dp)
                    ) {
                        GarmentCatalog.inGroup(selectedGroup)
                            .groupBy { it.subcategory }
                            .forEach { (subcategory, garments) ->
                                DropdownMenuItem(
                                    text = { Text(subcategory, color = Brown, fontWeight = FontWeight.Bold) },
                                    onClick = {},
                                    enabled = false
                                )
                                garments.forEach { garment ->
                                    DropdownMenuItem(
                                        text = { Text(garment.name, color = DarkBrown) },
                                        onClick = {
                                            selectedGarment = garment
                                            measurementError = ""
                                            garmentMenuExpanded = false
                                        }
                                    )
                                }
                            }
                    }
                }
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (editingMeasurementId == null) "اندازه‌های لازم برای " + selectedGarment.name else "ویرایش اندازه‌های همین سابقه",
                    color = DarkBrown,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (editingMeasurementId == null)
                        "اندازه‌های قبلی مشتری خودکار پر می‌شوند. فقط مواردی را که برای این مدل جدید لازم است و هنوز ثبت نشده یا تغییر کرده‌اند وارد کن؛ فقط مقادیر تغییرکرده ذخیره می‌شوند."
                    else
                        "در این حالت فقط اندازه‌هایی نمایش داده می‌شوند که در همین سابقه ثبت شده‌اند.",
                    color = MutedBrown,
                    fontSize = 10.sp
                )

                if (activeFields.isEmpty()) {
                    InfoCard("اندازه‌ای برای نمایش وجود ندارد", "مدل دیگری انتخاب کن", "برای این مدل هنوز اندازه بدنی مشخصی در کاتالوگ ثبت نشده است.")
                } else {
                    activeFields.groupBy { it.section }.forEach { (section, sectionFields) ->
                        Text(section.title, color = Brown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        sectionFields.forEach { field ->
                            MeasurementField(
                                label = field.key.label + " (cm)",
                                value = values[field.key].orEmpty(),
                                onValueChange = {
                                    values[field.key] = it
                                    editedMeasurementKeys.add(field.key)
                                    measurementError = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(field.instruction, color = MutedBrown, fontSize = 10.sp)
                        }
                    }
                }

                OutlinedTextField(
                    notes,
                    { notes = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("توضیح تکمیلی (اختیاری)") },
                    minLines = 2
                )
                if (measurementError.isNotBlank()) {
                    Text(measurementError, color = Color(0xFFB3261E), fontSize = 11.sp)
                }
                Button(
                    onClick = {
                        val keysToSave = if (editingMeasurementId == null) {
                            editedMeasurementKeys.intersect(activeFields.map { it.key }.toSet())
                        } else {
                            activeFields.map { it.key }.toSet()
                        }
                        val parsed = linkedMapOf<GarmentMeasurementKey, Double>()
                        val invalid = mutableListOf<String>()
                        activeFields.filter { it.key in keysToSave }.forEach { field ->
                            val raw = values[field.key].orEmpty().trim()
                            if (raw.isNotEmpty()) {
                                val value = parseMeasurementCentimeters(raw)
                                if (value == null) invalid += field.key.label
                                else parsed[field.key] = value
                            }
                        }
                        when {
                            keysToSave.isEmpty() ->
                                measurementError = "اندازه جدیدی تغییر نکرده است؛ مقادیر ذخیره‌شده قبلی قابل استفاده‌اند."
                            invalid.isNotEmpty() ->
                                measurementError = "این اندازه‌ها عدد معتبر بر حسب سانتی‌متر نیستند: " + invalid.joinToString("، ")
                            parsed.isEmpty() ->
                                measurementError = "حداقل یک اندازه معتبر وارد کن."
                            else -> {
                                val editingId = editingMeasurementId
                                val saved = if (editingId == null) {
                                    onSave(parsed, notes)
                                    true
                                } else {
                                    onUpdate(editingId, parsed, notes)
                                }
                                if (saved) {
                                    if (editingId != null) {
                                        values.clear()
                                        storedBodyValues.forEach { (key, value) -> values[key] = value.toString() }
                                        parsed.forEach { (key, value) -> values[key] = value.toString() }
                                    }
                                    // Preserve edits made for another garment that were not
                                    // part of this save; only mark the committed keys as clean.
                                    editedMeasurementKeys.removeAll(keysToSave)
                                    notes = ""
                                    editingMeasurementId = null
                                    measurementError = ""
                                } else {
                                    measurementError = "این سابقه دیگر در پرونده مشتری پیدا نشد؛ اطلاعات واردشده حفظ شد."
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Brown),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (editingMeasurementId == null) "ذخیره اندازه‌های جدید مشتری" else "ثبت اصلاحات سابقه")
                }
                if (editingMeasurementId != null) {
                    TextButton(onClick = {
                        values.clear()
                        storedBodyValues.forEach { (key, value) -> values[key] = value.toString() }
                        editedMeasurementKeys.clear()
                        notes = ""
                        editingMeasurementId = null
                        measurementError = ""
                    }) { Text("لغو ویرایش") }
                }
            }
        }

        Text("سوابق اندازه‌گیری مشتری", color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (measurements.isEmpty()) {
            InfoCard(
                "هنوز اندازه‌ای ثبت نشده",
                "اولین سفارش را انتخاب و اندازه‌های لازم را وارد کن",
                "هر بار فقط اندازه‌های جدید یا اصلاح‌شده ذخیره می‌شوند و مقادیر قبلی برای مدل‌های بعدی حفظ خواهند شد."
            )
        } else measurements.forEach { item ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                colors = CardDefaults.cardColors(containerColor = Paper)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(persianDate(item.measuredAt), color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            editingMeasurementId = item.id
                            values.clear()
                            val snapshot = item.detailedValues().filterKeys {
                                MeasurementCatalog.isBodyMeasurement(it)
                            }
                            snapshot.forEach { (key, value) -> values[key] = value.toString() }
                            editedMeasurementKeys.clear()
                            editedMeasurementKeys.addAll(snapshot.keys)
                            notes = item.notes
                            measurementError = ""
                        }) { Text("ویرایش") }
                    }
                    val savedValues = item.detailedValues()
                    val displayValues = MeasurementCatalog.fields
                        .filter { it.key != GarmentMeasurementKey.FRONT_CROSS_BACK }
                        .mapNotNull { field ->
                            savedValues[field.key]?.let { value ->
                                field.key.label + ": " + NumberFormat.getNumberInstance(Locale("fa", "IR")).apply {
                                    maximumFractionDigits = 2
                                }.format(value) + " cm"
                            }
                        }
                    if (displayValues.isNotEmpty()) {
                        Text(displayValues.joinToString("  •  "), color = DarkBrown, fontSize = 11.sp)
                    } else {
                        Text("مقدار تفصیلی برای این سابقه موجود نیست.", color = MutedBrown, fontSize = 10.sp)
                    }
                    if (item.notes.isNotBlank()) Text(item.notes, color = MutedBrown, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun MeasurementField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value,
        onValueChange,
        modifier = modifier,
        label = { Text(label, fontSize = 10.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

private fun persianDate(timestamp: Long): String {
    val calendar = PersianCalendar()
    calendar.time = Date(timestamp)
    val formatter = SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale("fa", "IR"))
    formatter.calendar = calendar
    return formatter.format(calendar.time)
}

@Composable
private fun SimplePage(title: String, subtitle: String) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageTitle(title, subtitle)
        InfoCard("در حال آماده‌سازی", "این بخش در مرحله بعد تکمیل می‌شود", "ساختار صفحه اصلی و منو آماده شده است.")
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = DarkBrown, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = MutedBrown, fontSize = 12.sp)
    }
}

@Composable
private fun InfoCard(title: String, value: String, description: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Paper)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = MutedBrown, fontSize = 11.sp)
            Text(value, color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(description, color = MutedBrown, fontSize = 10.sp)
        }
    }
}

private fun persianToday(): String {
    val calendar = PersianCalendar()
    calendar.time = Date()
    val formatter = SimpleDateFormat("EEEE d MMMM yyyy", Locale("fa", "IR"))
    formatter.calendar = calendar
    return formatter.format(calendar.time)
}