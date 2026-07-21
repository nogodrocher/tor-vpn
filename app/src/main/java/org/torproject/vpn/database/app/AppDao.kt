package org.torproject.vpn.database.app

import androidx.paging.PagingSource
import androidx.room3.Dao
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import kotlinx.coroutines.flow.Flow

@Dao
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
interface AppDao {

    @Query("""
        SELECT * FROM apps 
        WHERE category != 'TOR' AND hasInternetPermission = 1
        ORDER BY
            CASE category
                WHEN 'BROWSER' THEN 1
                WHEN 'OTHER' THEN 2
                WHEN 'SYSTEM' THEN 3
                ELSE 4
            END ASC,
            name ASC
    """)
    fun nonTorApps(): Flow<List<App>>

    @Query("""
        SELECT * FROM apps 
        WHERE category != 'TOR' AND hasInternetPermission = 1
        ORDER BY
            CASE category
                WHEN 'BROWSER' THEN 1
                WHEN 'OTHER' THEN 2
                WHEN 'SYSTEM' THEN 3
                ELSE 4
            END ASC,
            name ASC
    """)
    fun pagedNonTorApps(): PagingSource<Int, App>

    @Query("""
        SELECT * FROM apps
        WHERE category = 'TOR' AND hasInternetPermission = 1
        ORDER BY name ASC
    """)
    fun torApps(): PagingSource<Int, App>

    @Query("""
        SELECT * FROM apps
        WHERE category = 'TOR' AND hasInternetPermission = 1
        ORDER BY name ASC
    """)
    fun pagedTorApps(): PagingSource<Int, App>

    @Query("SELECT * FROM apps WHERE isRoutingEnabled = 1")
    fun protectedApps(): Flow<List<App>>

    @Query("SELECT * FROM apps WHERE packageName = :packageName")
    fun getApp(packageName: String): Flow<App>

    @Query("""
        INSERT INTO apps (packageName, name, uid, category, isRoutingEnabled, hasInternetPermission)
        VALUES (:packageName, :name, :uid, :category, :isRoutingEnabled, :hasInternetPermission)
        ON CONFLICT (packageName) DO UPDATE SET
            name = excluded.name,
            uid = excluded.uid,
            category = excluded.category,
            hasInternetPermission = excluded.hasInternetPermission
    """)
    suspend fun insert(
        packageName: String,
        name: String,
        uid: Int,
        category: String,
        isRoutingEnabled: Boolean,
        hasInternetPermission: Boolean
    )

    @Transaction
    suspend fun insert(apps: List<App>) {
        apps.forEach { app ->
            insert(
                packageName = app.packageName,
                name = app.name,
                uid = app.uid,
                category = app.category.name,
                isRoutingEnabled = app.isRoutingEnabled,
                hasInternetPermission = app.hasInternetPermission
            )
        }
    }

    @Query("DELETE FROM apps WHERE packageName = :packageName")
    fun delete(packageName: String)

    @Query("UPDATE apps SET isRoutingEnabled = :enabled WHERE packageName = :packageName")
    suspend fun updateRouting(packageName: String, enabled: Boolean)

    @Query("UPDATE apps SET isRoutingEnabled = :enabled")
    suspend fun updateGlobalRouting(enabled: Boolean)

    @Query("""
        SELECT 
            CASE 
                WHEN COUNT(*) = 0 OR SUM(isRoutingEnabled) = 0 THEN 'NONE'
                WHEN SUM(isRoutingEnabled) = COUNT(*) THEN 'ALL'
                ELSE 'SOME'
            END
        FROM apps
    """)
    fun globalRouting(): Flow<Routing>
}
