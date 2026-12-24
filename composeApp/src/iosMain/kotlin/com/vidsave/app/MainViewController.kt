package com.vidsave.app

import androidx.compose.ui.window.ComposeUIViewController

fun MainViewController(engine: VideoEngine) = IosPlatform(engine).let { platform ->
    ComposeUIViewController { App(platform) }
}
