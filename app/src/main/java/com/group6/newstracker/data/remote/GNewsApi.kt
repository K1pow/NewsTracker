package com.group6.newstracker.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface GNewsApi {
    @GET("top-headlines")
    suspend fun topHeadlines(
        @Query("category") category: String,
        @Query("lang") language: String,
        @Query("max") max: Int,
    ): NewsResponseDto
}
