package org.torproject.vpn.ui.approuting.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.vpn.database.AppDatabase
import org.torproject.vpn.database.app.AppDao
import org.torproject.vpn.utils.PreferenceHelper

@RunWith(AndroidJUnit4::class)
class AppManagerTest {

    private lateinit var context: Context
    private lateinit var appDao: AppDao
    private lateinit var preferenceHelper: PreferenceHelper
    private lateinit var appManager: AppManager

    private var originalShouldMigrate = true
    private var originalProtectAllApps = true
    private var originalProtectedApps = mutableSetOf<String>()
    private var originalUnprotectedPackages = emptyList<String>()

    @Before
    fun setUp() = runBlocking {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        appDao = AppDatabase.getDatabase(context).appDao()
        preferenceHelper = PreferenceHelper(context)
        appManager = AppManager(context)

        originalShouldMigrate = preferenceHelper.shouldMigrateProtectedApps
        originalProtectAllApps = preferenceHelper.protectAllApps
        originalProtectedApps = preferenceHelper.protectedApps
        originalUnprotectedPackages = appDao.packages() - protectedPackages()

        // Start every test from a synced database with all apps protected
        preferenceHelper.shouldMigrateProtectedApps = false
        appManager.updateAppDatabase()
        appDao.updateGlobalRouting(true)
    }

    @After
    fun tearDown() = runBlocking {
        preferenceHelper.shouldMigrateProtectedApps = originalShouldMigrate
        preferenceHelper.protectAllApps = originalProtectAllApps
        preferenceHelper.protectedApps = originalProtectedApps
        appDao.updateGlobalRouting(true)
        appDao.updateRouting(originalUnprotectedPackages, false)
    }

    @Test
    fun migrationKeepsAllAppsProtectedWhenProtectAllAppsIsSet() = runTest {
        val testPackage = getTestPackage()
        preferenceHelper.shouldMigrateProtectedApps = true
        preferenceHelper.protectAllApps = true
        preferenceHelper.protectedApps = mutableSetOf(testPackage)

        appManager.updateAppDatabase()

        assertEquals(appDao.packages().toSet(), protectedPackages())
        assertFalse(preferenceHelper.shouldMigrateProtectedApps)
    }

    @Test
    fun migrationDisablesRoutingForAllAppsWhenNoneAreProtected() = runTest {
        preferenceHelper.shouldMigrateProtectedApps = true
        preferenceHelper.protectAllApps = false
        preferenceHelper.protectedApps = mutableSetOf()

        appManager.updateAppDatabase()

        assertEquals(emptySet<String>(), protectedPackages())
        assertFalse(preferenceHelper.shouldMigrateProtectedApps)
    }

    @Test
    fun migrationKeepsOnlySpecificAppsProtected() = runTest {
        val testPackage = getTestPackage()
        preferenceHelper.shouldMigrateProtectedApps = true
        preferenceHelper.protectAllApps = false
        // pkg.not.installed is not in the database and must be ignored
        preferenceHelper.protectedApps = mutableSetOf(testPackage, "pkg.not.installed")

        appManager.updateAppDatabase()

        assertTrue(
            "An installed app must be in the database",
            appDao.packages().contains(testPackage)
        )
        assertEquals(setOf(testPackage), protectedPackages())
        assertFalse(preferenceHelper.shouldMigrateProtectedApps)
    }

    @Test
    fun migrationRunsOnlyOnce() = runTest {
        val testPackage = getTestPackage()
        preferenceHelper.shouldMigrateProtectedApps = true
        preferenceHelper.protectAllApps = false
        preferenceHelper.protectedApps = mutableSetOf()
        appManager.updateAppDatabase()

        // User protects an app after the migration
        appManager.protectApp(true, testPackage)
        appManager.updateAppDatabase()

        assertEquals(setOf(testPackage), protectedPackages())
    }

    @Test
    fun migrationIsSkippedWhenNotNeeded() = runTest {
        preferenceHelper.shouldMigrateProtectedApps = false
        preferenceHelper.protectAllApps = false
        preferenceHelper.protectedApps = mutableSetOf()

        appManager.updateAppDatabase()

        assertEquals(appDao.packages().toSet(), protectedPackages())
    }

    @Test
    fun appItselfIsNotInAppDatabase() = runTest {
        appManager.updateAppDatabase()

        assertFalse(
            "Tor VPN app itself must not be in the database",
            appDao.packages().contains(context.packageName)
        )
    }

    private fun getTestPackage(): String =
        appDao.packages().firstOrNull { it != context.packageName } ?: "com.example.other"

    private fun protectedPackages(): Set<String> =
        appDao.protectedApps().map { it.packageName }.toSet()
}
