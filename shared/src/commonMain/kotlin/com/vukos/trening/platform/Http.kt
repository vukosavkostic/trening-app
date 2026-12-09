package com.vukos.trening.platform

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout

/** Jedan HTTP klijent za celu aplikaciju (OkHttp na Androidu, URLSession na iOS-u). */
object Http {
    val client: HttpClient by lazy {
        HttpClient {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 30_000
                socketTimeoutMillis = 30_000
            }
        }
    }
}
