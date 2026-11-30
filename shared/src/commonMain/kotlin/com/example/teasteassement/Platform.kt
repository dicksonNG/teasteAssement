package com.example.teasteassement

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform