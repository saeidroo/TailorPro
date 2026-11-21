package ir.tailorpro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween

private val Cream = Color(0xFFF5EFE4)
private val Paper = Color(0xFFFFFCF6)
private val Brown = Color(0xFF6F4E37)
private val DarkBrown = Color(0xFF3E2B20)
private val MutedBrown = Color(0xFF9B8069)
private val Gold = Color(0xFFD6AD62)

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
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2600)
        )
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBrown),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.splash_tailorpro),
            contentDescription = "صفحه شروع TailorPro",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentScale = ContentScale.Fit
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .padding(bottom = 30.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF725A43))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.value)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(50))
                    .background(Gold)
            )
        }
    }
}

@Composable
private fun TailorProHome() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Cream
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "TailorPro",
                    color = Brown,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "هنر خیاطی، با دقتی حرفه‌ای",
                    color = DarkBrown,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "کارگاه هوشمند طراحی، اندازه‌گیری و الگوسازی",
                    color = MutedBrown,
                    fontSize = 13.sp
                )
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Brown),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("شروع یک پروژه جدید", color = Color(0xFFE9D9C5), fontSize = 13.sp)
                    Text(
                        "از اندازه‌گیری تا الگوی اختصاصی",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "مشتری را انتخاب کنید، اندازه‌ها را ثبت کنید و طراحی لباس را آغاز کنید.",
                        color = Color(0xFFF3EADF),
                        fontSize = 13.sp,
                        lineHeight = 21.sp
                    )
                }
            }

            Text("بخش‌های اصلی", color = DarkBrown, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FeatureCard("مشتریان و اندازه‌ها", "پرونده مشتری، سوابق و اندازه‌گیری‌های دقیق")
                FeatureCard("طراحی لباس", "مدل لباس، یقه، آستین، جیب و جزئیات")
                FeatureCard("الگوسازی", "ساخت و اصلاح الگو با متدهای مختلف")
                FeatureCard("محاسبه پارچه", "برآورد متراژ بر اساس مدل و عرض پارچه")
                FeatureCard("آموزش خیاطی", "راهنمای اندازه‌گیری، برش و دوخت")
                FeatureCard("عکس به الگو", "تحلیل تصویر لباس و آماده‌سازی الگوی قابل ویرایش")
            }

            Text(
                "نسخه آغازین ۰.۱.۰",
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                color = MutedBrown,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Paper),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = DarkBrown, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(description, color = MutedBrown, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Text("‹", color = Brown, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}
