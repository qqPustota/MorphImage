package com.qqpustota.morphimage

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import java.util.Locale

private data class PickedImage(val uri: Uri, val name: String)

private enum class OutputFormat(val label: String, val extension: String, val mime: String) {
    JPEG("JPG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WEBP", "webp", "image/webp"),
    BMP("BMP", "bmp", "image/bmp"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(247, 246, 255)
        window.navigationBarColor = android.graphics.Color.rgb(247, 246, 255)
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent { MorphImageApp(this) }
    }
}

@Composable
private fun MorphImageApp(context: Context) {
    val files = remember { mutableStateListOf<PickedImage>() }
    var format by remember { mutableStateOf(OutputFormat.PNG) }
    var menuOpen by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf(92f) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Добавьте изображения для конвертации") }
    var converted by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = queryDisplayName(context, uri) ?: "image_${files.size + 1}"
            if (files.none { it.uri == uri }) files.add(PickedImage(uri, name))
        }
        if (uris.isNotEmpty()) status = "Выбрано файлов: ${files.size}"
    }

    MaterialTheme(
        colorScheme = androidx.compose.material3.lightColorScheme(
            primary = ComposeColor(0xFF7057F5),
            secondary = ComposeColor(0xFF13B8A6),
            background = ComposeColor(0xFFF7F6FF),
            surface = ComposeColor.White
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = ComposeColor(0xFFF7F6FF)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp).then(if (files.isEmpty()) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp))
                            .background(Brush.linearGradient(listOf(ComposeColor(0xFF8067FF), ComposeColor(0xFF36C9B6)))),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Image, null, tint = ComposeColor.White, modifier = Modifier.size(27.dp))
                    }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text("MorphImage", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = ComposeColor(0xFF24213A))
                        Text("Конвертер изображений", fontSize = 12.sp, color = ComposeColor(0xFF89869E))
                    }
                    Box(
                        Modifier.clip(CircleShape).background(ComposeColor(0xFFE6FAF4)).padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            androidx.compose.material3.Icon(Icons.Default.Lock, null, tint = ComposeColor(0xFF159C7F), modifier = Modifier.size(13.dp))
                            Text("OFFLINE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ComposeColor(0xFF159C7F))
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = ComposeColor.Transparent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        Modifier.background(Brush.linearGradient(listOf(ComposeColor(0xFF7158F4), ComposeColor(0xFF9A65E8), ComposeColor(0xFF26BFAE))))
                            .fillMaxWidth().padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Любой формат.\nТвои правила.", fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = ComposeColor.White)
                            Text("Преобразуй изображения прямо на телефоне — без загрузки в интернет.", fontSize = 13.sp, color = ComposeColor.White.copy(alpha = .88f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Быстро", color = ComposeColor.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("  •  Приватно  •  Без сервера", color = ComposeColor.White.copy(alpha = .88f), fontSize = 11.sp)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Изображения", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ComposeColor(0xFF28253D), modifier = Modifier.weight(1f))
                    Text("${files.size} файлов", fontSize = 12.sp, color = ComposeColor(0xFF89869E))
                }

                if (files.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = ComposeColor.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ComposeColor(0xFFE6E2F4))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(Modifier.size(68.dp).clip(CircleShape).background(ComposeColor(0xFFF0EDFF)), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.Icon(Icons.Default.AddPhotoAlternate, null, tint = ComposeColor(0xFF7057F5), modifier = Modifier.size(32.dp))
                            }
                            Text("Выбери фото", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ComposeColor(0xFF302C49))
                            Text("JPG, PNG, WEBP, HEIC и другие форматы, которые поддерживает телефон", fontSize = 12.sp, color = ComposeColor(0xFF89869E), lineHeight = 18.sp)
                            Button(
                                onClick = { picker.launch(arrayOf("image/*")) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF7057F5))
                            ) {
                                androidx.compose.material3.Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Добавить изображения", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                } else {
                    Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                        LazyColumn(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(files, key = { it.uri.toString() }) { file ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ComposeColor(0xFFF8F7FC)).padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(ComposeColor(0xFFEDE9FF)), contentAlignment = Alignment.Center) {
                                        androidx.compose.material3.Icon(Icons.Default.Image, null, tint = ComposeColor(0xFF7057F5))
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(file.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ComposeColor(0xFF302C49), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Готово к обработке", fontSize = 11.sp, color = ComposeColor(0xFF9995AA))
                                    }
                                    androidx.compose.material3.Icon(Icons.Default.DeleteOutline, "Удалить", tint = ComposeColor(0xFFAAA6B8), modifier = Modifier.clickable(enabled = !busy) { files.remove(file) }.padding(5.dp))
                                }
                            }
                            item {
                                OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                    androidx.compose.material3.Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                                    Text("  Добавить ещё")
                                }
                            }
                        }
                    }
                }

                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = ComposeColor.White)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Формат на выходе", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ComposeColor(0xFF302C49))
                        Box {
                            OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                                Text("${format.label}   ·   .${format.extension}", modifier = Modifier.weight(1f), color = ComposeColor(0xFF302C49))
                                androidx.compose.material3.Icon(Icons.Default.ArrowForward, null, tint = ComposeColor(0xFF7057F5))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                OutputFormat.values().forEach { option ->
                                    DropdownMenuItem(text = { Text("${option.label}  (.${option.extension})") }, onClick = { format = option; menuOpen = false })
                                }
                            }
                        }
                        if (format == OutputFormat.JPEG || format == OutputFormat.WEBP) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Качество", fontSize = 12.sp, color = ComposeColor(0xFF77738C), modifier = Modifier.weight(1f))
                                Text("${quality.toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ComposeColor(0xFF7057F5))
                            }
                            Slider(value = quality, onValueChange = { quality = it }, valueRange = 50f..100f, enabled = !busy)
                        }
                    }
                }

                Button(
                    onClick = {
                        if (files.isEmpty() || busy) return@Button
                        busy = true
                        converted = 0
                        status = "Конвертация..."
                        scope.launch {
                            val results = withContext(Dispatchers.IO) {
                                files.map { file ->
                                    runCatching {
                                        val bitmap = context.contentResolver.openInputStream(file.uri)?.use { input -> BitmapFactory.decodeStream(input) }
                                            ?: error("Телефон не смог прочитать этот формат изображения")
                                        try {
                                            saveConverted(context, bitmap, file.name, format, quality.toInt())
                                        } finally {
                                            bitmap.recycle()
                                        }
                                    }
                                }
                            }
                            converted = results.count { it.isSuccess }
                            val failed = results.count { it.isFailure }
                            val firstError = results.firstOrNull { it.isFailure }?.exceptionOrNull()
                            status = if (failed == 0) {
                                "Готово! Сохранено в Download: " + converted
                            } else {
                                "Сохранено: " + converted + " · Ошибка: " + (firstError?.localizedMessage ?: "неизвестная ошибка")
                            }
                            busy = false
                        }
                    },
                    enabled = files.isNotEmpty() && !busy,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF7057F5), disabledContainerColor = ComposeColor(0xFFBDB5E9))
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = ComposeColor.White, strokeWidth = 2.dp)
                    else {
                        androidx.compose.material3.Icon(Icons.Default.Refresh, null, modifier = Modifier.size(19.dp))
                        Text("  Конвертировать ${files.size} файлов", fontWeight = FontWeight.Bold)
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(if (converted > 0 && !busy) Icons.Default.CheckCircle else Icons.Default.Lock, null, tint = if (converted > 0 && !busy) ComposeColor(0xFF18A783) else ComposeColor(0xFF9B96B0), modifier = Modifier.size(15.dp))
                    Text("  $status", fontSize = 11.sp, color = ComposeColor(0xFF89869E), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (files.isNotEmpty() && !busy) Text("Очистить", fontSize = 11.sp, color = ComposeColor(0xFF7057F5), modifier = Modifier.clickable { files.clear(); converted = 0; status = "Добавьте изображения для конвертации" }.padding(4.dp))
                }
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

private fun saveConverted(context: Context, bitmap: Bitmap, originalName: String, format: OutputFormat, quality: Int): Uri {
    val baseName = originalName.substringBeforeLast('.', originalName).ifBlank { "image" }
    val outputName = "$baseName.${format.extension}"
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, outputName)
        put(MediaStore.Images.Media.MIME_TYPE, format.mime)
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Download")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val collection = if (Build.VERSION.SDK_INT >= 29) MediaStore.Downloads.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val uri = resolver.insert(collection, values) ?: error("Не удалось создать файл в папке Download")
    try {
        val stream = resolver.openOutputStream(uri) ?: error("Не удалось сохранить файл")
        stream.use { out ->
            when (format) {
                OutputFormat.BMP -> writeBmp(bitmap, out)
                OutputFormat.JPEG -> {
                    val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                    Canvas(flattened).apply { drawColor(Color.WHITE); drawBitmap(bitmap, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG)) }
                    try {
                        check(flattened.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "Не удалось создать JPEG" }
                    } finally {
                        flattened.recycle()
                    }
                }
                OutputFormat.PNG -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "Не удалось создать PNG" }
                OutputFormat.WEBP -> check(bitmap.compress(Bitmap.CompressFormat.WEBP, quality, out)) { "Не удалось создать WEBP" }
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        return uri
    } catch (error: Throwable) {
        resolver.delete(uri, null, null)
        throw error
    }
}

private fun writeBmp(bitmap: Bitmap, output: OutputStream) {
    val width = bitmap.width
    val height = bitmap.height
    val rowBytes = (width * 3 + 3) and -4
    val imageSize = rowBytes * height
    val data = DataOutputStream(BufferedOutputStream(output))
    fun little(value: Int) {
        data.writeByte(value and 0xFF)
        data.writeByte((value ushr 8) and 0xFF)
        data.writeByte((value ushr 16) and 0xFF)
        data.writeByte((value ushr 24) and 0xFF)
    }
    data.writeByte('B'.code); data.writeByte('M'.code)
    little(54 + imageSize); little(0); little(54)
    little(40); little(width); little(height)
    data.writeByte(1); data.writeByte(0)
    data.writeByte(24); data.writeByte(0)
    little(0); little(imageSize); little(2835); little(2835); little(0); little(0)
    val pixels = IntArray(width)
    val padding = ByteArray(rowBytes - width * 3)
    for (y in height - 1 downTo 0) {
        bitmap.getPixels(pixels, 0, width, 0, y, width, 1)
        for (pixel in pixels) {
            data.writeByte(Color.blue(pixel))
            data.writeByte(Color.green(pixel))
            data.writeByte(Color.red(pixel))
        }
        if (padding.isNotEmpty()) data.write(padding)
    }
    data.flush()
}
