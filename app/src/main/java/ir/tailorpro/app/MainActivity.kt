package ir.tailorpro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Cream = Color(0xFFF5EFE4)
private val Paper = Color(0xFFFFFCF6)
private val Brown = Color(0xFF6F4E37)
private val DarkBrown = Color(0xFF3E2B20)
private val MutedBrown = Color(0xFF9B8069)
private val Gold = Color(0xFFD6AD62)
private val SoftGold = Color(0xFFF2E4C9)
private val Line = Color(0xFFE9DFD1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val showSplash = remember { mutableStateOf(true) }
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Brown,
                    onPrimary = Color.White,
                    secondary = MutedBrown,
                    background = Cream,
                    surface = Paper,
                    onSurface = DarkBrown
                )
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    if (showSplash.value) {
                        TailorProSplash(onFinished = { showSplash.value = false })
                    } else {
                        TailorProHome()
                    }
                }
            }
        }
    }
}

@Composable
private fun TailorProSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 2600))
        onFinished()
    }
    Column(
        modifier = Modifier.fillMaxSize().background(DarkBrown),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.splash_tailorpro),
            contentDescription = "صفحه شروع TailorPro",
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentScale = ContentScale.Fit
        )
        Box(
            modifier = Modifier.fillMaxWidth(0.72f).padding(bottom = 30.dp)
                .height(5.dp).clip(RoundedCornerShape(50)).background(Color(0xFF725A43))
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(progress.value).fillMaxSize()
                    .clip(RoundedCornerShape(50)).background(Gold)
            )
        }
    }
}

@Composable
private fun TailorProHome() {
    val selectedNav = remember { mutableIntStateOf(0) }
    val selectedModule = remember { mutableStateOf("") }

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            NavigationBar(containerColor = Paper, tonalElevation = 8.dp) {
                val items = listOf("خانه" to "⌂", "سفارش‌ها" to "▤", "مشتریان" to "♙", "پروفایل" to "◉")
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedNav.intValue == index,
                        onClick = { selectedNav.intValue = index },
                        icon = { Text(item.second, fontSize = 20.sp, color = if (selectedNav.intValue == index) Brown else MutedBrown) },
                        label = { Text(item.first, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 18.dp)
                .padding(top = 18.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            HomeHeader()
            NewOrderBanner()
            WorkshopOverview()
            QuickAccessSection(onSelect = { selectedModule.value = it })
            if (selectedModule.value.isNotEmpty()) {
                Text(
                    text = "«${selectedModule.value}» انتخاب شد؛ این بخش در مراحل بعدی به قابلیت‌های کامل متصل می‌شود.",
                    color = Brown,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(SoftGold).padding(12.dp)
                )
            }
            RecentOrdersSection()
            Text(
                "TailorPro  •  نسخه ۰.۱.۰",
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                color = MutedBrown,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun HomeHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("TailorPro", color = Brown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("سلام، به کارگاهت خوش اومدی", color = DarkBrown, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text("امروز وقت خلق یک زیبایی تازه‌ست", color = MutedBrown, fontSize = 11.sp)
        }
        Box(
            modifier = Modifier.size(46.dp).clip(CircleShape).background(SoftGold),
            contentAlignment = Alignment.Center
        ) {
            Text("✂", color = Brown, fontSize = 23.sp)
        }
    }
}

@Composable
private fun NewOrderBanner() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DarkBrown),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("شروع یک سفارش تازه", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("ایده‌ات رو به لباس تبدیل کن", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("ثبت مشتری، اندازه‌گیری و طراحی مدل در یک مسیر ساده", color = Color(0xFFE8DCCB), fontSize = 11.sp, lineHeight = 18.sp)
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Gold)
                        .clickable { }.padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text("＋  سفارش جدید", color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.size(66.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF59402F)),
                contentAlignment = Alignment.Center
            ) {
                Text("🧵", fontSize = 34.sp)
            }
        }
    }
}

@Composable
private fun WorkshopOverview() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeading("نمای کلی کارگاه", "آمار امروز")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            StatCard("مشتریان", "۲۸", "پرونده ثبت‌شده", "♙", Modifier.weight(1f))
            StatCard("سفارش فعال", "۰۶", "در حال دوخت", "✂", Modifier.weight(1f))
            StatCard("آماده تحویل", "۰۳", "تکمیل‌شده", "✓", Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, caption: String, symbol: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Paper),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(symbol, color = Gold, fontSize = 18.sp)
            Text(value, color = DarkBrown, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(title, color = Brown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(caption, color = MutedBrown, fontSize = 9.sp)
        }
    }
}

@Composable
private fun QuickAccessSection(onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeading("دسترسی سریع", "همه ابزارهای خیاطی")
        val modules = listOf(
            ModuleItem("مشتریان", "پرونده و سوابق", "♙"),
            ModuleItem("اندازه‌گیری", "دفتر اندازه‌ها", "⌁"),
            ModuleItem("طراحی لباس", "مدل و جزئیات", "✧"),
            ModuleItem("الگوسازی", "الگو و اصلاح", "⌗"),
            ModuleItem("محاسبه پارچه", "متراژ موردنیاز", "▤"),
            ModuleItem("عکس به الگو", "تحلیل تصویر لباس", "▧"),
            ModuleItem("آموزش خیاطی", "یادگیری مرحله‌ای", "✎"),
            ModuleItem("تقویم و سفارش‌ها", "پیگیری تحویل", "◷")
        )
        modules.chunked(2).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { item ->
                    ModuleCard(item, Modifier.weight(1f)) { onSelect(item.title) }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private data class ModuleItem(val title: String, val subtitle: String, val symbol: String)

@Composable
private fun ModuleCard(item: ModuleItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Paper),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier.size(39.dp).clip(RoundedCornerShape(12.dp)).background(SoftGold),
                contentAlignment = Alignment.Center
            ) {
                Text(item.symbol, color = Brown, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, color = DarkBrown, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(item.subtitle, color = MutedBrown, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun RecentOrdersSection() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeading("پیگیری سفارش‌ها", "نمای نمونه")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Paper)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OrderRow("مانتو کتی", "مشتری: نمونه", "در حال دوخت", Gold)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                OrderRow("پیراهن مجلسی", "مشتری: نمونه", "آماده پرو", Brown)
            }
        }
    }
}

@Composable
private fun OrderRow(name: String, customer: String, status: String, statusColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, color = DarkBrown, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(customer, color = MutedBrown, fontSize = 10.sp)
        }
        Text(
            status,
            color = DarkBrown,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .background(statusColor.copy(alpha = 0.22f)).padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun SectionHeading(title: String, action: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(action, color = MutedBrown, fontSize = 10.sp)
    }
}
