package com.example.clcbd

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
                color = Color(0xFF101216)
            ) {
                ClcBdScreen(historyStore = historyStore)
            }
        }
    }
}

@Composable
fun ClcBdScreen(historyStore: HistoryStore) {
    val context = LocalContext.current

    var isBangla by remember { mutableStateOf(true) }
    var showHistory by remember { mutableStateOf(false) }
    var expression by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(historyStore.getAll()) }

    val banglaFont = remember {
        val resId = context.resources.getIdentifier("tiro_bangla", "font", context.packageName)
            .takeIf { it != 0 }
            ?: context.resources.getIdentifier("bornomala_bold", "font", context.packageName)
        if (resId != 0) FontFamily(Font(resId, FontWeight.Bold)) else FontFamily.SansSerif
    }
    val activeFont = if (isBangla) banglaFont else FontFamily.SansSerif

    fun fmt(text: String): String =
        if (isBangla) CalcEngine.toBanglaDigits(text) else CalcEngine.toEnglishDigits(text)

    val liveResult = CalcEngine.evaluateLive(expression)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Top Bar: App Name, Language Toggle, History, Mini Mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CLC-BD",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionChip(
                    label = if (isBangla) "EN" else "বাংলা",
                    fontFamily = activeFont,
                    onClick = { isBangla = !isBangla }
                )
                SmallActionChip(
                    label = if (isBangla) "হিস্ট্রি" else "History",
                    fontFamily = activeFont,
                    onClick = {
                        history = historyStore.getAll()
                        showHistory = !showHistory
                    }
                )
                SmallActionChip(
                    label = if (isBangla) "মিনি" else "Mini",
                    fontFamily = activeFont,
                    onClick = {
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
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (showHistory) {
            // History Panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBangla) "হিসাবের হিস্ট্রি" else "Calculation History",
                    color = Color(0xFF93C5FD),
                    fontFamily = activeFont,
                    fontSize = 16.sp
                )
                Text(
                    text = if (isBangla) "মুছুন" else "Clear",
                    color = Color(0xFFF87171),
                    fontFamily = activeFont,
                    modifier = Modifier.clickable {
                        historyStore.clear()
                        history = emptyList()
                    }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF1A1E26), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (history.isEmpty()) {
                    item {
                        Text(
                            text = if (isBangla) "কোনো হিসাব সংরক্ষিত নেই" else "No saved history yet",
                            color = Color(0xFF9CA3AF),
                            fontFamily = activeFont
                        )
                    }
                } else {
                    items(history) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expression = item.result
                                    showHistory = false
                                }
                                .background(Color(0xFF242A36), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = fmt(item.expression),
                                color = Color(0xFFD1D5DB),
                                fontFamily = activeFont,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "= ${fmt(item.result)}",
                                color = Color(0xFF4ADE80),
                                fontFamily = activeFont,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            // Display Box with Live Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.38f)
                    .background(Color(0xFF1A1E26), RoundedCornerShape(20.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (expression.isEmpty()) fmt("0") else fmt(expression),
                    color = Color.White,
                    fontFamily = activeFont,
                    fontSize = 36.sp,
                    textAlign = TextAlign.End,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (liveResult != null) "= ${fmt(liveResult)}" else "",
                    color = Color(0xFF7DD3FC),
                    fontFamily = activeFont,
                    fontSize = 22.sp,
                    textAlign = TextAlign.End
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Keypad
            val rows = listOf(
                listOf("C", "⌫", "÷", "×"),
                listOf("7", "8", "9", "−"),
                listOf("4", "5", "6", "+"),
                listOf("1", "2", "3", "="),
                listOf("0", ".", "(", ")")
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.62f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { key ->
                            val bg = when (key) {
                                "C", "⌫" -> Color(0xFFB91C1C)
                                "=" -> Color(0xFF16A34A)
                                "+", "−", "×", "÷" -> Color(0xFFD97706)
                                else -> Color(0xFF282E3B)
                            }
                            Button(
                                onClick = {
                                    when (key) {
                                        "C" -> expression = ""
                                        "⌫" -> if (expression.isNotEmpty()) expression = expression.dropLast(1)
                                        "=" -> {
                                            val res = CalcEngine.evaluateLive(expression)
                                            if (res != null) {
                                                historyStore.add(expression, res)
                                                history = historyStore.getAll()
                                                expression = res
                                            }
                                        }
                                        else -> expression += key
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = bg)
                            ) {
                                val label = if (key in listOf("0","1","2","3","4","5","6","7","8","9")) {
                                    fmt(key)
                                } else key
                                Text(
                                    text = label,
                                    color = Color.White,
                                    fontFamily = activeFont,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    fontFamily: FontFamily,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(Color(0xFF282E3B), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = fontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
