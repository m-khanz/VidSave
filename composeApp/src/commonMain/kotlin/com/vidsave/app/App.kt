package com.vidsave.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val Light = lightColorScheme(primary = Color(0xFF1F5EFF), onPrimary = Color.White, background = Color.White, surface = Color.White)
private val Dark = darkColorScheme(primary = Color(0xFF8FB0FF), onPrimary = Color(0xFF00236B), background = Color(0xFF111318), surface = Color(0xFF111318))

@Composable
fun App(platform: Platform) {
    MaterialTheme(if (isSystemInDarkTheme()) Dark else Light) {
        Surface(Modifier.fillMaxSize()) { DownloadScreen(platform) }
    }
}

@Composable
private fun DownloadScreen(platform: Platform) {
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    fun download() {
        val url = findLink(link)
        failed = url == null
        if (url == null) {
            message = "Paste a video link first."
            return
        }
        busy = true
        message = "Getting the video…"
        scope.launch {
            try {
                message = platform.download(url) { message = it }
                link = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
                message = (e as? VideoException)?.message ?: "Something went wrong. Please try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(96.dp))
        Text("VidSave", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(40.dp))
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            label = { Text("Video link") },
            singleLine = true,
            enabled = !busy,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = ::download,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().height(54.dp),
            enabled = !busy,
            shape = RoundedCornerShape(14.dp),
        ) { Text(if (busy) "Please wait…" else "Download") }
        Spacer(Modifier.height(20.dp))
        Text(
            message,
            Modifier.heightIn(min = 48.dp),
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
