package com.example.clcbd

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val historyStore = HistoryStore(this)

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0B0C0E)
            ) {
                ClcBdScreen(historyStore = historyStore)
            }
        }
    }
}

private fun insertAtCursor(current: String, cursor: Int, text: String): Pair<String, Int> {
    val safeCursor = cursor.coerceIn(0, current.length)
    val updated = current.substring(0, safeCursor) + text + current.substring(safeCursor)
    return updated to (safeCursor + text.length)
}

private fun backspaceAtCursor(current: String, cursor: Int): Pair<String, Int> {
    if (current.isEmpty()) return "" to 0
    val safeCursor = cursor.coerceIn(0, current.length)
    return if (safeCursor == 0) {
        current to 0
    } else {
        val updated = current.substring(0, safeCursor - 1) + current.substring(safeCursor)
        updated to (safeCursor - 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClcBdScreen(historyStore: HistoryStore) {
    val context = LocalContext.current

    var isBangla by remember { mutableStateOf(historyStore.isBangla()) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var expression by remember { mutableStateOf("") }
    var cursorIndex by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(historyStore.getAll()) }
    var bgUri by remember { mutableStateOf(historyStore.getBgPhotoUri()) }
    var bgDim by remember { mutableFloatStateOf(historyStore.getBgDim()) }

    val displayScrollState = rememberScrollState()

    LaunchedEffect(expression, cursorIndex) {
        displayScrollState.animateScrollTo(displayScrollState.maxValue)
    }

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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src).asImageBitmap()
            } else {
                @Suppress("DEPRECATION")
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    val tiroBanglaFont = remember {
        val candidates = listOf("tiro_bangla", "bornomala_bold")
        val foundId = candidates.firstNotNullOfOrNull { name ->
            context.resources.getIdentifier(name, "font", context.packageName).takeIf { it != 0 }
        } ?: 0
        if (foundId != 0) FontFamily(Font(foundId, FontWeight.SemiBold)) else FontFamily.SansSerif
    }

    val englishFont = remember {
        val candidates = listOf("inter_semibold", "poppins_semibold", "roboto_medium")
        val foundId = candidates.firstNotNullOfOrNull { name ->
            context.resources.getIdentifier(name, "font", context.packageName).takeIf { it != 0 }
        } ?: 0
        if (foundId != 0) FontFamily(Font(foundId, FontWeight.SemiBold)) else FontFamily.SansSerif
    }

    val activeFont = if (isBangla) tiroBanglaFont else englishFont

    fun fmt(text: String): String =
        if (isBangla) CalcEngine.toBanglaDigits(text) else CalcEngine.toEnglishDigits(text)

    val liveResult = CalcEngine.evaluateLive(expression)
    val termCount = remember(expression) {
        if (expression.isBlank()) 0
        else expression.split('+', '−', '-', '×', '*', '÷', '/').count { it.isNotBlank() }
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
                .background(Color.Black.copy(alpha = if (bgBitmap != null) bgDim else 0.96f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showSettings = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = Color(0xFFE5E7EB),
                        modifier = Modifier.size(26.dp)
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
                        color = Color(0xFF93C5FD),
                        fontFamily = activeFont,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isBangla) "মুছুন" else "Clear",
                            color = Color(0xFFF87171),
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
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (history.isEmpty()) {
                        item {
                            Text(
                                text = if (isBangla) "কোনো হিসাব নেই" else "No history yet",
                                color = Color(0xFF9CA3AF),
                                fontFamily = activeFont
                            )
                        }
                    } else {
                        items(history) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1A1D24).copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                                    .clickable {
                                        expression = item.result
                                        cursorIndex = expression.length
                                        showHistory = false
                                    }
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = fmt(item.expression),
                                    color = Color(0xFFD1D5DB),
                                    fontFamily = activeFont,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "= ${fmt(item.result)}",
                                    color = Color(0xFF93C5FD),
                                    fontFamily = activeFont,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                // Editable & Scrollable Display Area (no maxLines truncation)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.End
                ) {
                    val safeCursor = cursorIndex.coerceIn(0, expression.length)
                    val displayFontSize = when {
                        expression.length > 28 -> 28.sp
                        expression.length > 16 -> 36.sp
                        else -> 48.sp
                    }

                    val annotatedExpr = buildAnnotatedString {
                        if (expression.isEmpty()) {
                            append(fmt("0"))
                        } else {
                            val before = fmt(expression.substring(0, safeCursor))
                            val after = fmt(expression.substring(safeCursor))
                            append(before)
                            withStyle(SpanStyle(color = Color(0xFF8AB4F8), fontWeight = FontWeight.Bold)) {
                                append("|")
                            }
                            append(after)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(displayScrollState)
                            .clickable {
                                // Cycle cursor backwards step-by-step on tap for easy mid-expression editing
                                cursorIndex = if (expression.isEmpty()) {
                                    0
                                } else if (cursorIndex <= 0) {
                                    expression.length
                                } else {
                                    cursorIndex - 1
                                }
                            },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Text(
                            text = annotatedExpr,
                            color = Color.White,
                            fontFamily = activeFont,
                            fontSize = displayFontSize,
                            lineHeight = (displayFontSize.value * 1.18f).sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.End,
                            softWrap = false
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (termCount > 0) {
                                if (isBangla) "সংখ্যা: ${fmt(termCount.toString())}টি" else "Terms: $termCount"
                            } else "",
                            color = Color(0xFF6B7280),
                            fontFamily = activeFont,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (liveResult != null) fmt(liveResult) else "",
                            color = Color(0xFF9CA3AF),
                            fontFamily = activeFont,
                            fontSize = 28.sp,
                            textAlign = TextAlign.End
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF1F242D).copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                                .clickable {
                                    history = historyStore.getAll()
                                    showHistory = true
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color(0xFFD1D5DB),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isBangla) "হিস্ট্রি" else "History",
                                    color = Color(0xFFE5E7EB),
                                    fontFamily = activeFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .background(Color(0xFF1F242D).copy(alpha = 0.85f), RoundedCornerShape(999.dp))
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
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isBangla) "মিনি" else "Mini",
                                    color = Color(0xFF93C5FD),
                                    fontFamily = activeFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Quick cursor-end reset chip when editing mid-expression
                        if (cursorIndex < expression.length && expression.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF1E3A5F).copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                                    .clickable { cursorIndex = expression.length }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (isBangla) "শেষে যান" else "End",
                                    color = Color(0xFF93C5FD),
                                    fontFamily = activeFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .background(Color(0xFF1F242D).copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                            .clickable {
                                isBangla = !isBangla
                                historyStore.setBangla(isBangla)
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (isBangla) "EN" else "বাংলা",
                            color = Color(0xFF93C5FD),
                            fontFamily = activeFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.10f))
                )
                Spacer(modifier = Modifier.height(10.dp))

                val rows = listOf(
                    listOf("AC", "⌫", "+/-", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"),
                    listOf("1", "2", "3", "+"),
                    listOf("%", "0", ".", "=")
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { key ->
                                val isEquals = key == "="
                                val isAction = key in listOf("AC", "⌫", "+/-", "÷", "×", "−", "+", "%")
                                val containerColor = when {
                                    isEquals -> Color(0xFF8AB4F8).copy(alpha = 0.92f)
                                    isAction -> Color(0xFF1F242D).copy(alpha = 0.82f)
                                    else -> Color(0xFF15181E).copy(alpha = 0.78f)
                                }
                                val textColor = when {
                                    isEquals -> Color(0xFF0B0C0E)
                                    key == "AC" -> Color(0xFFF87171)
                                    isAction -> Color(0xFF93C5FD)
                                    else -> Color.White
                                }

                                Button(
                                    onClick = {
                                        when (key) {
                                            "AC" -> {
                                                expression = ""
                                                cursorIndex = 0
                                            }
                                            "⌫" -> {
                                                val (nextExpr, nextCursor) = backspaceAtCursor(expression, cursorIndex)
                                                expression = nextExpr
                                                cursorIndex = nextCursor
                                            }
                                            "+/-" -> {
                                                val toggled = CalcEngine.toggleSign(expression)
                                                expression = toggled
                                                cursorIndex = toggled.length
                                            }
                                            "=" -> {
                                                val res = CalcEngine.evaluateLive(expression)
                                                if (res != null) {
                                                    historyStore.add(expression, res)
                                                    history = historyStore.getAll()
                                                    expression = res
                                                    cursorIndex = res.length
                                                }
                                            }
                                            else -> {
                                                val (nextExpr, nextCursor) = insertAtCursor(expression, cursorIndex, key)
                                                expression = nextExpr
                                                cursorIndex = nextCursor
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = containerColor)
                                ) {
                                    val label = if (key in listOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")) {
                                        fmt(key)
                                    } else key
                                    Text(
                                        text = label,
                                        color = textColor,
                                        fontFamily = activeFont,
                                        fontSize = if (isEquals || isAction) 24.sp else 28.sp,
                                        fontWeight = FontWeight.SemiBold,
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
                containerColor = Color(0xFF161920)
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
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D))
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
