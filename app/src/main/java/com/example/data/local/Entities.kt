package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"], unique = true)],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "custom_filter_rules",
    indices = [Index(value = ["pattern"], unique = true)],
)
data class CustomFilterRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val isAllowRule: Boolean = false,
    val categoryName: String = "CUSTOM",
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "whitelisted_sites",
    indices = [Index(value = ["domain"], unique = true)],
)
data class WhitelistedSiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val addedAt: Long = System.currentTimeMillis(),
)
