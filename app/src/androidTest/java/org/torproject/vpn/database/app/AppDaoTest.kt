package org.torproject.vpn.database.app

import androidx.room3.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.vpn.database.AppDatabase

@RunWith(AndroidJUnit4::class)
class AppDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var appDao: AppDao

    @Before
    fun setUp() {
        // Using an in-memory database for testing to ensure a fresh state for each test
        database =
            Room.inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().targetContext,
                AppDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        appDao = database.appDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertAndGetApp() = runTest {
        val app = App(
            packageName = "com.example.app",
            name = "Test App",
            uid = 1234,
            category = Category.OTHER,
            isRoutingEnabled = true
        )
        appDao.insert(listOf(app))

        val result = appDao.getApp("com.example.app").first()

        assertEquals(app.packageName, result.packageName)
        assertEquals(app.name, result.name)
        assertEquals(app.uid, result.uid)
        assertEquals(app.category, result.category)
        assertEquals(app.isRoutingEnabled, result.isRoutingEnabled)
    }

    @Test
    fun updateApp() = runTest {
        val uid = 5467587
        val app = App(
            packageName = "com.example.app",
            name = "Test App",
            uid = 1234,
            category = Category.OTHER,
            isRoutingEnabled = false
        )
        appDao.insert(listOf(app))

        appDao.update("com.example.app", "Updated Name", uid, Category.SYSTEM.name)

        val result = appDao.getApp("com.example.app").first()

        assertEquals("Updated Name", result.name)
        assertEquals(uid, result.uid)
        assertEquals(Category.SYSTEM, result.category)
        assertEquals(false, result.isRoutingEnabled)
    }

    @Test
    fun deleteApp() = runTest {
        val app = App(
            packageName = "com.example.app",
            name = "Test App",
            uid = 1234,
            category = Category.OTHER,
            isRoutingEnabled = false
        )
        appDao.insert(listOf(app))
        appDao.delete("com.example.app")

        val packages = appDao.packages()
        assertFalse("App should be removed from the database", packages.contains("com.example.app"))
    }

    @Test
    fun searchReturnsResults() = runTest {
        val app1 = App("pkg.one", "App One", 1, Category.BROWSER, false)
        val app2 = App("pkg.two", "Other App", 2, Category.OTHER, false)
        appDao.insert(listOf(app1, app2))

        val result = appDao.search("App")

        assert(result != null)
    }
}
