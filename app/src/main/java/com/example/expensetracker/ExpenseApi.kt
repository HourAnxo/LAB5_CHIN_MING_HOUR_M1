package com.example.expensetracker

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// NEW (Lab 6): the list of requests the app can send. Retrofit writes the code for us.
// Each function = one request in the Postman collection.
// `suspend` -> it runs without freezing the screen, and returns when the server answers.
// If the server answers 4xx/5xx, Retrofit throws HttpException.
//
// TODO (Lab 6): check each path against the Postman collection
// (it is the part of the URL AFTER the base URL, with no "/" at the start).
interface ExpenseApi {

    // GET all expenses
    @GET("expenses")
    suspend fun getExpenses(): List<ExpenseDto>

    // POST an expense (new one, or Undo after delete). The app makes the id.
    @POST("expenses")
    suspend fun addExpense(@Body expense: ExpenseDto)

    // PUT: replace the expense that has this id (Save on edit)
    @PUT("expenses/{id}")
    suspend fun updateExpense(@Path("id") id: String, @Body expense: ExpenseDto)

    // DELETE the expense that has this id
    @DELETE("expenses/{id}")
    suspend fun deleteExpense(@Path("id") id: String)
}
// The POST/PUT/DELETE functions return Unit: we don't need the answer's body,
// Retrofit only checks that the server said "OK" (2xx).
