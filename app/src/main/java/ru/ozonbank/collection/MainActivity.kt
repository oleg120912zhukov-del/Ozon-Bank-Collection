package ru.ozonbank.collection

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val ORDER_URL = "https://ozon.ru/fintech/promo/ref/OAAG0NYEZ"

data class CatalogItem(
    val id: String,
    val name: String,
    val description: String,
    val designs: List<Design>,
    val isSticker: Boolean = false
)
data class Design(
    val id: String,
    val name: String,
    val description: String,
    val frontAsset: String? = null,
    val chipAsset: String? = null,
    val backAsset: String? = null
)

private fun loadCatalog(context: android.content.Context): Pair<List<CatalogItem>, List<CatalogItem>> {
    val root = org.json.JSONObject(context.assets.open("catalog.json").bufferedReader().use { it.readText() })
    fun parseItems(key: String, sticker: Boolean): List<CatalogItem> {
        val array = root.getJSONArray(key)
        return (0 until array.length()).map { index ->
            val obj = array.getJSONObject(index)
            val designsJson = obj.getJSONArray("designs")
            val designs = (0 until designsJson.length()).map { designIndex ->
                val design = designsJson.getJSONObject(designIndex)
                Design(
                    id = design.getString("id"),
                    name = design.getString("name"),
                    description = design.optString("description", "")
                )
            }
            CatalogItem(
                id = obj.getString("id"),
                name = obj.getString("name"),
                description = obj.optString("description", ""),
                designs = designs,
                isSticker = sticker
            )
        }
    }
    return parseItems("cards", false) to parseItems("stickers", true)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OzonApp() }
    }
}

@Composable
private fun OzonApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var section by remember { mutableStateOf(false) }
    var quizOpen by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<CatalogItem?>(null) }
    var selectedDesign by remember { mutableStateOf<Design?>(null) }
    val prefs = remember { context.getSharedPreferences("ozon_collection", android.content.Context.MODE_PRIVATE) }
    val owned = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("owned_ids", emptySet()) ?: emptySet()) } }
    val personalPhotos = remember { mutableStateMapOf<String, String>().apply {
        putAll(prefs.getStringSet("personal_photos", emptySet())?.mapNotNull {
            val parts = it.split("|", limit = 2)
            if (parts.size == 2) parts[0] to parts[1] else null
        }?.toMap() ?: emptyMap())
    } }
    fun saveOwned() { prefs.edit().putStringSet("owned_ids", owned.toSet()).apply() }
    fun savePersonalPhotos() { prefs.edit().putStringSet("personal_photos", personalPhotos.map { it.key + "|" + it.value }.toSet()).apply() }
    val catalog = remember { loadCatalog(context) }
    val items = if (section) catalog.second else catalog.first

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF1769F5),
            background = Color(0xFFF5F6FA),
            surface = Color.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F6FA)) {
            if (quizOpen) {
                QuizScreen(onBack = { quizOpen = false })
            } else AnimatedContent(
                targetState = Triple(section, selectedItem?.id, selectedDesign?.id),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "navigation"
            ) { target ->
                when {
                    target.third != null && selectedDesign != null && selectedItem != null ->
                        DesignScreen(
                            item = selectedItem!!,
                            design = selectedDesign!!,
                            isOwned = owned.contains(selectedDesign!!.id),
                            onBack = { selectedDesign = null },
                            personalPhotoUri = personalPhotos[selectedDesign!!.id],
                            onPhotoSelected = { uri ->
                                try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                                personalPhotos[selectedDesign!!.id] = uri.toString()
                                savePersonalPhotos()
                            },
                            onOwn = {
                                if (!owned.contains(selectedDesign!!.id)) owned.add(selectedDesign!!.id)
                                saveOwned()
                            },
                            onOrder = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ORDER_URL))) }
                        )
                    target.second != null && selectedItem != null ->
                        if (selectedItem!!.designs.size > 1) DesignPicker(
                            item = selectedItem!!,
                            owned = owned,
                            onBack = { selectedItem = null },
                            onSelect = { selectedDesign = it }
                        ) else {
                            LaunchedEffect(selectedItem!!.id) { selectedDesign = selectedItem!!.designs.first() }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    else -> HomeScreen(
                        stickerMode = section,
                        items = items,
                        owned = owned,
                        onSection = { section = it },
                        onQuiz = { quizOpen = true },
                        onOpen = { item ->
                            selectedItem = item
                            if (item.designs.size == 1) selectedDesign = item.designs.first()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    stickerMode: Boolean,
    items: List<CatalogItem>,
    owned: List<String>,
    onSection: (Boolean) -> Unit,
    onQuiz: () -> Unit,
    onOpen: (CatalogItem) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("ozon банк", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF151923))
        Text("Твоя коллекция", color = Color(0xFF777E8D), fontSize = 14.sp)
        Spacer(Modifier.height(22.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            SectionTab("Карты", !stickerMode, Modifier.weight(1f)) { onSection(false) }
            SectionTab("Стикеры", stickerMode, Modifier.weight(1f)) { onSection(true) }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onQuiz, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Text("Пройти тест по фотографиям")
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(if (stickerMode) "Платёжные стикеры" else "Банковские карты", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${items.size} моделей · ${owned.size} в коллекции", color = Color(0xFF858B98), fontSize = 12.sp)
            }
            Icon(if (stickerMode) Icons.Rounded.StickyNote2 else Icons.Rounded.CollectionsBookmark, null, tint = Color(0xFF1769F5))
        }
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items) { item ->
                val count = item.designs.count { owned.contains(it.id) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White)
                        .clickable { onOpen(item) }.padding(10.dp)
                ) {
                    CardArtwork(item, Modifier.fillMaxWidth().height(116.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("${item.designs.size} дизайн(а)", color = Color(0xFF858B98), fontSize = 12.sp)
                    if (count > 0) Text("В коллекции: $count", color = Color(0xFF16865B), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun SectionTab(label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(if (active) Color(0xFF1769F5) else Color.Transparent)
        .clickable(onClick = onClick).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (active) Color.White else Color(0xFF6F7786), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CardArtwork(item: CatalogItem, modifier: Modifier = Modifier) {
    val colors = when (item.id) {
        "birch" -> listOf(Color(0xFF17191D), Color(0xFF55585B))
        "sticker" -> listOf(Color(0xFFFF7770), Color(0xFFB91F2D))
        else -> listOf(Color(0xFF2386F8), Color(0xFF173DBB))
    }
    Box(modifier.clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(colors)).padding(12.dp)) {
        Text("ozon банк", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(if (item.isSticker) "STICKER" else "МИР", color = Color.White.copy(alpha = .8f),
            fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun DesignPicker(
    item: CatalogItem,
    owned: List<String>,
    onBack: () -> Unit,
    onSelect: (Design) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад") }
            Text(item.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("Выбери дизайн карты", color = Color(0xFF7C8492))
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(item.designs) { design ->
                Column(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White)
                    .clickable { onSelect(design) }.padding(10.dp)) {
                    Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF287AF0), Color(0xFF172E9A)))),
                        contentAlignment = Alignment.Center) {
                        Text("ozon банк", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(design.name, fontWeight = FontWeight.SemiBold)
                    if (owned.contains(design.id)) Text("Есть в коллекции", color = Color(0xFF16865B), fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun DesignScreen(
    item: CatalogItem,
    design: Design,
    isOwned: Boolean,
    personalPhotoUri: String?,
    onPhotoSelected: (Uri) -> Unit,
    onBack: () -> Unit,
    onOwn: () -> Unit,
    onOrder: () -> Unit
) {
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPhotoSelected(uri)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад") }
            Column {
                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(design.name, color = Color(0xFF7C8492), fontSize = 13.sp)
            }
        }
        rememberScrollState().let { scroll ->
            Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp)
                .clip(RoundedCornerShape(24.dp)).background(Color.White)
                .verticalScroll(scroll).padding(14.dp)) {
                CardArtwork(item, Modifier.fillMaxWidth().height(190.dp))
                Spacer(Modifier.height(18.dp))
                Text("Фотографии", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoPlaceholder("Чип", Modifier.weight(1f))
                    PhotoPlaceholder("Обратная сторона", Modifier.weight(1f))
                }
                Spacer(Modifier.height(18.dp))
                Text("Описание дизайна", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(design.description, color = Color(0xFF697181), fontSize = 14.sp)
                Spacer(Modifier.height(18.dp))
                Text("Личная фотография", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Добавить фотографию карты (опционально)", color = Color(0xFF697181), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                if (personalPhotoUri != null) {
                    AsyncImage(
                        model = personalPhotoUri,
                        contentDescription = "Личная фотография карты",
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Личная фотография добавлена", color = Color(0xFF16865B), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { photoPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(if (personalPhotoUri == null) "Выбрать фотографию" else "Изменить фотографию") }
                Text("Личное фото хранится отдельно и не заменяет общие изображения каталога.",
                    color = Color(0xFF9BA4B3), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onOwn, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) {
                Text(if (isOwned) "Уже есть ✓" else "У меня есть")
            }
            OutlinedButton(onClick = onOrder, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) {
                Text("Заказать")
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PhotoPlaceholder(label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFF2F4F8)).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(78.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CreditCard, null, tint = Color(0xFF9BA4B3), modifier = Modifier.size(32.dp))
        }
        Text(label, fontSize = 12.sp, color = Color(0xFF697181))
        Text("Фото добавит автор каталога", fontSize = 9.sp, color = Color(0xFF9BA4B3))
    }
}
