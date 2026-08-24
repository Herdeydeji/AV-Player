package com.example.data.model

data class StatusItem(
    val id: String,
    val text: String,
    val songTitle: String? = null,
    val songId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
