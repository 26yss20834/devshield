package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowserDao {
    // Bookmarks
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteBookmarkByUrl(url: String)

    // History
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 200")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM history")
    suspend fun clearHistory()

    // Custom filter rules
    @Query("SELECT * FROM custom_filter_rules ORDER BY createdAt DESC")
    fun observeCustomRules(): Flow<List<CustomFilterRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomRule(rule: CustomFilterRuleEntity)

    @Query("UPDATE custom_filter_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setCustomRuleEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM custom_filter_rules WHERE id = :id")
    suspend fun deleteCustomRuleById(id: Long)

    // Whitelist
    @Query("SELECT * FROM whitelisted_sites ORDER BY addedAt DESC")
    fun observeWhitelistedSites(): Flow<List<WhitelistedSiteEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWhitelistedSite(site: WhitelistedSiteEntity)

    @Query("DELETE FROM whitelisted_sites WHERE domain = :domain")
    suspend fun deleteWhitelistedSite(domain: String)
}
