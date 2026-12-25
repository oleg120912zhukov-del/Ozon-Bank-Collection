package ru.ozonbank.collection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val cardQuizImages = listOf(
    "_11_106.jpg", "_11_129.jpg", "_19_87.jpg", "_1_1_7.jpg",
    "_1_219.jpg", "_1_247.jpg", "_1_299.jpg", "_23_95.jpg",
    "_3_185.jpg", "_5_139.jpg", "_5_194.jpg", "_7_131.jpg",
    "_7_157.jpg", "_9_121.jpg", "_9_144.jpg", "design.webp"
)

@Composable
fun QuizScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var stickersSelected by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<String, String>() }
    val images = if (stickersSelected) emptyList() else cardQuizImages

    Column(Modifier.fillMaxSize().background(Color(0xFFF5F6FA)).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад") }
            Column {
                Text("Тест-каталог", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Впиши название под каждой фотографией", color = Color(0xFF777E8D), fontSize = 12.sp)
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(4.dp)) {
            listOf("Карты", "Стикеры").forEachIndexed { index, label ->
                val active = stickersSelected == (index == 1)
                TextButton(
                    onClick = { stickersSelected = index == 1 },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = if (active) Color(0xFF1769F5) else Color.Transparent,
                        contentColor = if (active) Color.White else Color(0xFF697181)
                    )
                ) { Text(label, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (stickersSelected) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Text("Фотографии стикеров", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))
                Text("Шесть фотографий стикеров пока прикреплены к переписке, но ещё не загружены в assets репозитория. Добавь их в app/src/main/assets/ с именами sticker_01.webp … sticker_06.webp — и они появятся здесь.", color = Color(0xFF697181), fontSize = 14.sp)
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                images.forEachIndexed { index, filename ->
                    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(12.dp)) {
                        Text("Карта ${index + 1}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.height(8.dp))
                        AsyncImage(
                            model = "file:///android_asset/$filename",
                            contentDescription = "Фотография карты ${index + 1}",
                            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = answers[filename] ?: "",
                            onValueChange = { answers[filename] = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Название этой карты") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        val report = images.mapIndexed { i, file -> "Карта ${i + 1}: ${answers[file].orEmpty()}" }.joinToString("\n")
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "Ответы теста Ozon Банка")
                            putExtra(android.content.Intent.EXTRA_TEXT, report)
                        }
                        // Share sheet is launched by the hosting activity through the current context.
                        context.startActivity(android.content.Intent.createChooser(intent, "Отправить ответы"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp)
                ) { Text("Отправить ответы") }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
