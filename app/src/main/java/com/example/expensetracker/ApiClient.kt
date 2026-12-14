package com.example.expensetracker

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

// NEW (Lab 6): builds Retrofit ONCE for the whole app.
// `object` = only one instance exists, so we never make two HTTP clients.
object ApiClient {

    // TODO (Lab 6): copy the base URL from the Postman collection. It must end with "/".
    private const val BASE_URL = "https://PASTE-THE-BASE-URL-HERE/"

    // TODO (Lab 6): your GUID (the collection's db_name). Written ONCE, here only.
    // Keep the same GUID for Labs 6 to 8.
    private const val DB_NAME = "PASTE-YOUR-GUID-HERE"

    // ignoreUnknownKeys = true -> a new field from the server (like createdBy)
    // is skipped instead of crashing the app.
    private val json = Json { ignoreUnknownKeys = true }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(DbNameInterceptor(DB_NAME))
        // Optional, for learning: prints every request and answer in Logcat
        // (search "okhttp"). You can see the X-DB-NAME header and the JSON there.
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
        .build()

    // `by lazy` -> built the first time it is used, then reused.
    val expenseApi: ExpenseApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ExpenseApi::class.java)
    }
}
