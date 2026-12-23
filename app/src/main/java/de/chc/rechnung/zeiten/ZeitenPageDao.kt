package de.chc.rechnung.zeiten

import androidx.room.Dao
import androidx.room.Query

/** The Zeiten app's long lists in pages (VerbundPaging): rows with an id after [after], by id. No tables of its own. */
@Dao
interface ZeitenPageDao {
    @Query("SELECT * FROM projects WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun projects(after: Long, limit: Int): List<Project>

    @Query("SELECT * FROM time_entries WHERE id > :after ORDER BY id LIMIT :limit")
    suspend fun entries(after: Long, limit: Int): List<TimeEntry>

    @Query("SELECT * FROM time_entries WHERE projectId = :projectId AND id > :after ORDER BY id LIMIT :limit")
    suspend fun entriesOfProject(projectId: Long, after: Long, limit: Int): List<TimeEntry>
}
