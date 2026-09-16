package org.torproject.vpn.utils
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.lang.Thread.sleep
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TaskDebouncerTest {
    private val testDispatcher = StandardTestDispatcher()
    private val scope = TestScope(testDispatcher)

    class TestTaskDebouncer(
        private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
        private val pollTimeoutMs: Long = 500
    ) : TaskDebouncer(dispatcher, pollTimeoutMs) {
        public val enqueued = AtomicInteger(0)
        public val processed = ConcurrentLinkedQueue<QueuedTask>()

        override fun enqueueTask(taskId: Int, type: String, priority: Priority, block: () -> Unit) {
            Log.d(TAG, "enqueue task $taskId")
            enqueued.incrementAndGet()
            super.enqueueTask(taskId, type, priority, block)
        }

        override fun process(item: QueuedTask) {
            Log.d(TAG, "process task $item")
            super.process(item)
            processed.add(item)
        }
    }

    private var debouncer: TestTaskDebouncer = TestTaskDebouncer(testDispatcher)

    @After
    fun tearDown() {
        debouncer.cancel()
        debouncer = TestTaskDebouncer(testDispatcher)
    }

    @Test
    fun basic_enqueue_processes_single_item() = runTest(testDispatcher) {
        val cdl = CountDownLatch(1)

        debouncer.enqueueTask(1, "A") {
            Log.d("TEST", "cdl.countdown")
            cdl.countDown()
            Log.d("TEST", "cdl.countdown done")
        }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            Log.d("TEST", "cdl.await launched")
            cdl.await(1, TimeUnit.SECONDS)
            Log.d("TEST", "cdl.await done")
        }

        advanceUntilIdle()

        assertEquals(1, debouncer.enqueued.get())
        assertEquals(1, debouncer.processed.size)
    }

    @Test
    fun newest_per_type_dedupe() = runTest(testDispatcher) {
        val cdl = CountDownLatch(1)
        debouncer.enqueueTask(1, "A") { }
        debouncer.enqueueTask(2, "A") { cdl.countDown() }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            cdl.await(5, TimeUnit.SECONDS)
        }

        advanceUntilIdle()

        assertEquals("expected 2 enqueued tasks", 2, debouncer.enqueued.get())
        assertEquals("expected 1 processed tasks", 1, debouncer.processed.size)
        assertEquals("expected processed task has id 2", 2, debouncer.processed.first().id)
        assertEquals(
            "expected processed task has sequence number 2L",
            2L,
            debouncer.processed.first().seq
        )
    }

    @Test
    fun priority_ordering_across_types() = runTest(testDispatcher) {
        val cdl = CountDownLatch(1)

        debouncer.enqueueTask(1, "low1", Priority.LOW) { }
        debouncer.enqueueTask(2, "med1", Priority.MEDIUM) { }
        debouncer.enqueueTask(3, "high1", Priority.HIGH) { }
        debouncer.enqueueTask(4, "quit", Priority.LOW) { cdl.countDown() }
        debouncer.enqueueTask(5, "notExecuted", Priority.LOW) { }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            Log.d("TEST", "cdl.await launched")
            val success = cdl.await(5, TimeUnit.SECONDS)
            Log.d("TEST", "cdl.await done (success: $success)")
        }

        advanceUntilIdle()

        assertEquals("expecting 5 tasks enqueued", 5, debouncer.enqueued.get())
        assertEquals("expecting 5 tasks processed", 5, debouncer.processed.size)
        assertEquals(
            "task with priority HIGH expected to be processed first",
            "high1",
            debouncer.processed.poll()?.type
        )
        assertEquals(
            "task with priority MEDIUM expected to be processed second",
            "med1",
            debouncer.processed.poll()?.type
        )
        assertEquals(
            "task with priority LOW expected to be processed third",
            "low1",
            debouncer.processed.poll()?.type
        )
        assertEquals(
            "task with priority LOW expected to be processed fourth",
            "quit",
            debouncer.processed.poll()?.type
        )
        assertEquals(
            "task with priority LOW expected to be processed fifth",
            "notExecuted",
            debouncer.processed.poll()?.type
        )
    }

    @Test
    fun restart_on_enqueue_after_idle() = runTest(testDispatcher) {
        val cdl = CountDownLatch(1)

        debouncer.enqueueTask(1, "A") { }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            delay(1000)
        }

        debouncer.enqueueTask(2, "B") { cdl.countDown() }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            Log.d("TEST", "cdl.await launched")
            val success = cdl.await(5, TimeUnit.SECONDS)
            Log.d("TEST", "cdl.await done (success: $success)")
        }

        advanceUntilIdle()
        assertEquals("expected 2 tasks to be enqueued", 2, debouncer.enqueued.get())
        assertEquals("expected 2 tasks to be processed", 2, debouncer.processed.size)
    }

    @Test
    fun cancel_cancels_quickly_during_long_processing() = runTest(testDispatcher) {
        val started = CountDownLatch(1)
        val cdl = CountDownLatch(1)

        debouncer.enqueueTask(1, "A") {
            Log.d("TEST", "running task A")
            started.countDown()
            sleep(1000)
            cdl.countDown()
        }

        debouncer.enqueueTask(2, "B") {
            Log.d("TEST", "running task B")
        }

        advanceUntilIdle()
        assertTrue("expecting task A to be started", started.await(5, TimeUnit.SECONDS))
        debouncer.cancel()

        scope.launch {
            cdl.await(5, TimeUnit.SECONDS)
        }
        advanceUntilIdle()

        assertEquals("expected 2 tasks to be queued", 2, debouncer.enqueued.get())
        assertEquals(
            "expected task A to be processed",
            1,
            debouncer.processed.takeWhile { task -> task.type == "A" }.size
        )
        assertEquals(
            "expected task B to be dropped",
            0,
            debouncer.processed.takeWhile { task -> task.type == "B" }.size
        )
    }

    @Test
    fun concurrent_enqueues_processing_each_type_dropping_dupes() = runTest(testDispatcher) {
        val types = listOf("A", "B", "C", "D")
        val total = 199
        val id = AtomicInteger(0)

        val cdl = CountDownLatch(1)

        // Launch multiple coroutines to simulate concurrency
        repeat(total) {
            launch {
                val t = types[it % types.size]
                val taskId = id.incrementAndGet()
                debouncer.enqueueTask(taskId, t) { Log.d("TEST", "running $taskId") }
            }
        }

        launch {
            debouncer.enqueueTask(400, "quit") {
                Log.d("TEST", "quit called!")
                cdl.countDown()
            }
        }

        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            cdl.await(20, TimeUnit.SECONDS)
            delay(100)
        }

        advanceUntilIdle()
        assertEquals("expected that 200 tasks have been enqueued", 200, debouncer.enqueued.get())
        Log.d("TEST", "processed: ${debouncer.processed}")
        assertEquals("expected that 5 tasks were processed", 5, debouncer.processed.size)
        assertTrue(
            "expected that A was processed",
            debouncer.processed.find { task -> task.type == "A" } != null
        )
        assertTrue(
            "expected that B was processed",
            debouncer.processed.find { task -> task.type == "B" } != null
        )
        assertTrue(
            "expected that C was processed",
            debouncer.processed.find { task -> task.type == "C" } != null
        )
        assertTrue(
            "expected that D was processed",
            debouncer.processed.find { task -> task.type == "D" } != null
        )
        assertTrue(
            "expected that quit was processed",
            debouncer.processed.find { task -> task.type == "quit" } != null
        )
    }
}
