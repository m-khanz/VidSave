package com.vidsave.app

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        val platform = AndroidPlatform(applicationContext)
        setContent { App(platform) }
    }
}

private class AndroidPlatform(private val context: Context) : Platform {
    override suspend fun download(link: String, onStatus: (String) -> Unit): String {
        val name = DownloadService.download(context, link, onStatus)
        return "Saved to Downloads:\n$name"
    }
}
