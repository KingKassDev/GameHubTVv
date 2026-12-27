package com.kaique.gamehubtv

data class Game(
    val title: String,
    val uri: String,
    val system: String,
    val extension: String,
    var coverUrl: String? = null,
    var emulatorPackage: String? = null
)
