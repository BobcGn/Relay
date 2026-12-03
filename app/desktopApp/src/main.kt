package org.example.relay.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import org.example.relay.App

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Relay") {
        App()
    }
}
