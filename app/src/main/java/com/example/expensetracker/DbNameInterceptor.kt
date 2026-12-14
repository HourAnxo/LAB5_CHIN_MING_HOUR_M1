package com.example.expensetracker

import okhttp3.Interceptor
import okhttp3.Response

// NEW (Lab 6): runs on EVERY request just before it leaves the phone,
// and adds the header that says which database is yours.
// So no function in ExpenseApi has to remember to add it.
class DbNameInterceptor(private val dbName: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
            .newBuilder()
            .header("X-DB-NAME", dbName)
            .build()
        return chain.proceed(request)
    }
}
