package com.example.clcbd

import android.content.Intent
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val historyStore = HistoryStore(this)

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF141036)
            ) {
                ClcBdScreen(historyStore = historyStore)
            }
        }
    }
}

private fun insertAtSelection(field: TextFieldValue, text: String): TextFieldValue {
    val raw = field.text
    val start = field.selection.min.coerceIn(0, raw.length)
    val end = field.selection.max.coerceIn(0, raw.length)
    val nextText = raw.substring(0, start) + text + raw.substring(end)
    val nextCursor = start + text.length
    return TextFieldValue(text = nextText, selection = TextRange(nextCursor))
}

private fun backspaceAtSelection(field: TextFieldValue): TextFieldValue {
    val raw = field.text
    if (raw.isEmpty()) return TextFieldValue("", TextRange(0))
    val start = field.selection.min.coerceIn(0, raw.length)
    val end = field.selection.max.coerceIn(0, raw.length)

    return if (start != end) {
        val nextText = raw.substring(0, start) + raw.substring(end)
        TextFieldValue(text = nextText, selection = TextRange(start))
    } else if (start > 0) {
        val nextText = raw.substring(0, start - 1) + raw.substring(start)
        TextFieldValue(text = nextText, selection = TextRange(start - 1))
    } else {
        field
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClcBdScreen(historyStore: HistoryStore) {
    val context = LocalContext.current

    var isBangla by remember { mutableStateOf(historyStore.isBangla()) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var fieldValue by remember { mutableStateOf(TextFieldValue("", TextRange(0))) }
    var history by remember { mutableStateOf(historyStore.getAll()) }
    var bgUri by remember { mutableStateOf(historyStore.getBgPhotoUri()) }
    var bgDim by remember { mutableFloatStateOf(historyStore.getBgDim()) }

    val displayScrollState = rememberScrollState()

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val uriStr = uri.toString()
            historyStore.setBgPhotoUri(uriStr)
            bgUri = uriStr
        }
    }

    val bgBitmap: ImageBitmap? = remember(bgUri) {
        val raw = bgUri ?: return@remember null
        try {
            val uri = Uri.parse(raw)
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val tiroBanglaFont = remember {
        val candidates = listOf("tiro_bangla", "bornomala_bold")
        val foundId = candidates.firstNotNullOfOrNull { name ->
            context.resources.getIdentifier(name, "font", context.packageName).takeIf { it != 0 }
        } ?: 0
        if (foundId != 0) FontFamily(Font(foundId, FontWeight.Bold)) else FontFamily.SansSerif
    }

    val englishFont = remember {
        val candidates = listOf("inter_semibold", "poppins_semibold", "roboto_medium")
        val foundId = candidates.firstNotNullOfOrNull { name ->
            context.resources.getIdentifier(name, "font", context.packageName).takeIf { it != 0 }
        } ?: 0
        if (foundId != 0) FontFamily(Font(foundId, FontWeight.Bold)) else FontFamily.SansSerif
    }

    val activeFont = if (isBangla) tiroBanglaFont else englishFont

    fun fmt(text: String): String =
        if (isBangla) CalcEngine.toBanglaDigits(text) else CalcEngine.toEnglishDigits(text)

    val expression = fieldValue.text
    val liveResult = CalcEngine.evaluateLive(expression)
    val termCount = remember(expression) {
        if (expression.isBlank()) 0
        else expression.split('+', '−', '-', '×', '*', '÷', '/').count { it.isNotBlank() }
    }

    LaunchedEffect(expression.length) {
        displayScrollState.animateScrollTo(displayScrollState.maxValue)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (bgBitmap != null) {
            Image(
                bitmap = bgBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF141036).copy(alpha = if (bgBitmap != null) bgDim else 0.96f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CLC_BD",
                    color = Color.White,
                    fontFamily = activeFont,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp)
                )
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = Color(0xFFE5E7EB),
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            if (showHistory) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBangla) "হিসাবের হিস্ট্রি" else "History",
                        color = Color(0xFFC4B5FD),
                        fontFamily = activeFont,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isBangla) "মুছুন" else "Clear",
                            color = Color(0xFFFCA5A5),
                            fontFamily = activeFont,
                            modifier = Modifier.clickable {
                                historyStore.clear()
                                history = emptyList()
                            }
                        )
                        Text(
                            text = if (isBangla) "বন্ধ" else "Close",
                            color = Color.White,
                            fontFamily = activeFont,
                            modifier = Modifier.clickable { showHistory = false }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (history.isEmpty()) {
                        item {
                            Text(
                                text = if (isBangla) "কোনো হিসাব নেই" else "No history yet",
                                color = Color(0xFFA5B4FC),
                                fontFamily = activeFont
                            )
                        }
                    } else {
                        items(history) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF231D59).copy(alpha = 0.9f), RoundedCornerShape(16.dp))
                                    .clickable {
                                        fieldValue = TextFieldValue(item.result, TextRange(item.result.length))
                                        showHistory = false
                                    }
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = fmt(item.expression),
                                    color = Color(0xFFE0E7FF),
                                    fontFamily = activeFont,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "= ${fmt(item.result)}",
                                    color = Color(0xFFC4B5FD),
                                    fontFamily = activeFont,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                val displayFontSize = when {
                    expression.length > 44 -> 28.sp
                    expression.length > 26 -> 36.sp
                    else -> 46.sp
                }

                val formattedField = TextFieldValue(
                    text = if (expression.isEmpty()) "" else fmt(expression),
                    selection = TextRange(
                        fieldValue.selection.min.coerceIn(0, expression.length),
                        fieldValue.selection.max.coerceIn(0, expression.length)
                    )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF12122B).copy(alpha = 0.94f), RoundedCornerShape(22.dp))
                        .border(BorderStroke(1.5.dp, Color(0xFF5C52B8)), RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(displayScrollState),
                        contentAlignment = Alignment.TopEnd
                    ) {
                        if (expression.isEmpty()) {
                            Text(
                                text = fmt("0"),
                                color = Color.White,
                                fontFamily = activeFont,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        BasicTextField(
                            value = formattedField,
                            onValueChange = { updated ->
                                val normalizedText = CalcEngine.toEnglishDigits(updated.text)
                                fieldValue = TextFieldValue(
                                    text = normalizedText,
                                    selection = updated.selection
                                )
                            },
                            textStyle = TextStyle(
                                color = Color.White,
                                fontFamily = activeFont,
                                fontSize = displayFontSize,
                                lineHeight = (displayFontSize.value * 1.25f).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End
                            ),
                            cursorBrush = SolidColor(Color(0xFFC4B5FD)),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = if (termCount > 0) {
                                if (isBangla) "সংখ্যা: ${fmt(termCount.toString())}টি" else "Terms: $termCount"
                            } else "",
                            color = Color(0xFFA5B4FC),
                            fontFamily = activeFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (liveResult != null) "= ${fmt(liveResult)}" else "",
                            color = Color(0xFFE0E7FF),
                            fontFamily = activeFont,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF2B2675), RoundedCornerShape(999.dp))
                                .clickable {
                                    history = historyStore.getAll()
                                    showHistory = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isBangla) "হিস্ট্রি" else "History",
                                    color = Color.White,
                                    fontFamily = activeFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .background(Color(0xFF3F30A8), RoundedCornerShape(999.dp))
                                .clickable {
                                    if (!Settings.canDrawOverlays(context)) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
                                    } else {
                                        val svcIntent = Intent(context, FloatingCalcService::class.java)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            context.startForegroundService(svcIntent)
                                        } else {
                                            context.startService(svcIntent)
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isBangla) "মিনি" else "Mini",
                                    color = Color.White,
                                    fontFamily = activeFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .background(Color(0xFF3F30A8), RoundedCornerShape(999.dp))
                            .clickable {
                                isBangla = !isBangla
                                historyStore.setBangla(isBangla)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isBangla) "বাং/EN" else "EN/বাং",
                            color = Color.White,
                            fontFamily = activeFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                val rows = listOf(
                    listOf("AC", "⌫", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"),
                    listOf("1", "2", "3", "+"),
                    listOf("00", "0", ".", "=")
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { key ->
                                val isEquals = key == "="
                                val isAc = key == "AC"
                                val isOp = key in listOf("⌫", "%", "÷", "×", "−", "+")
                                val isDigitKey = key in listOf("00", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9")
                                val containerColor = when {
                                    isEquals -> Color(0xFF7B2EFF)
                                    isAc -> Color(0xFF7A1616)
                                    isOp -> Color(0xFF3F30A8)
                                    else -> Color(0xFF2B2675)
                                }

                                Button(
                                    onClick = {
                                        when (key) {
                                            "AC" -> fieldValue = TextFieldValue("", TextRange(0))
                                            "⌫" -> fieldValue = backspaceAtSelection(fieldValue)
                                            "00" -> fieldValue = insertAtSelection(fieldValue, "00")
                                            "=" -> {
                                                val res = CalcEngine.evaluateLive(expression)
                                                if (res != null) {
                                                    historyStore.add(expression, res)
                                                    history = historyStore.getAll()
                                                    fieldValue = TextFieldValue(res, TextRange(res.length))
                                                }
                                            }
                                            else -> fieldValue = insertAtSelection(fieldValue, key)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(66.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = containerColor)
                                ) {
                                    val label = if (isDigitKey) fmt(key) else key
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontFamily = activeFont,
                                        fontSize = when {
                                            isDigitKey -> 34.sp
                                            key == "." -> 36.sp
                                            key in listOf("+", "−", "×", "÷", "%", "=") -> 32.sp
                                            else -> 26.sp
                                        },
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showSettings) {
            ModalBottomSheet(
                onDismissRequest = { showSettings = false },
                containerColor = Color(0xFF1B144A)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isBangla) "সেটিংস ও ব্যাকগ্রাউন্ড" else "Settings & Background",
                        color = Color.White,
                        fontFamily = activeFont,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBangla) "বাংলা ডিজিট ও ফন্ট" else "Bangla Digits & Font",
                            color = Color(0xFFE5E7EB),
                            fontFamily = activeFont
                        )
                        Switch(
                            checked = isBangla,
                            onCheckedChange = {
                                isBangla = it
                                historyStore.setBangla(it)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (isBangla) "গ্যালারি থেকে ছবি" else "Pick Photo",
                                fontFamily = activeFont
                            )
                        }
                        if (bgUri != null) {
                            Button(
                                onClick = {
                                    historyStore.setBgPhotoUri(null)
                                    bgUri = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7A1616))
                            ) {
                                Text(
                                    text = if (isBangla) "ছবি মুছুন" else "Remove",
                                    color = Color.White,
                                    fontFamily = activeFont
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = if (isBangla) "ব্যাকগ্রাউন্ড ডার্কনেস: ${(bgDim * 100).toInt()}%" else "Overlay Dim: ${(bgDim * 100).toInt()}%",
                            color = Color(0xFFD1D5DB),
                            fontFamily = activeFont,
                            fontSize = 14.sp
                        )
                        Slider(
                            value = bgDim,
                            onValueChange = {
                                bgDim = it
                                historyStore.setBgDim(it)
                            },
                            valueRange = 0.25f..0.92f
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
