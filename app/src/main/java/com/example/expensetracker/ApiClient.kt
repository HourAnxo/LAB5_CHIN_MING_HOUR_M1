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
    private const val BASE_URL = "https://expense-tracker-db.vercel.app/"   // note the / at the end
    private const val DB_NAME = "62e6f5a3-3a48-4c5d-b364-ae5ab5f7bf04"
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
