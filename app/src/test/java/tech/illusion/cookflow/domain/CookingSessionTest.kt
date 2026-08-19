package tech.illusion.cookflow.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CookingSessionTest {

    private fun step(index: Int, seconds: Int? = null, longWait: Boolean = false) =
        Step(index, "第 $index 步", seconds, longWait, null)

    private fun recipe(vararg steps: Step) = Recipe(
        id = "test__0000000000",
        name = "测试菜",
        category = "meat_dish",
        brief = "",
        difficulty = 2,
        calories = null,
        tools = emptyList(),
        amounts = emptyList(),
        steps = steps.toList(),
        tips = emptyList(),
        heroAsset = null,
        thumbAsset = null,
        totalSeconds = 600,
        hasLongWait = steps.any { it.longWait },
    )

    private fun TestScope.session(recipe: Recipe, clock: () -> Long = { 0L }) =
        CookingSession(recipe, this, clock)

    @Test
    fun `starts at first step`() = runTest {
        val s = session(recipe(step(1), step(2)))
        assertEquals(0, s.currentIndex.value)
        assertEquals("第 1 步", s.currentStep.text)
        s.dispose()
    }

    @Test
    fun `next advances and previous goes back`() = runTest {
        val s = session(recipe(step(1), step(2), step(3)))
        s.next()
        assertEquals(1, s.currentIndex.value)
        s.previous()
        assertEquals(0, s.currentIndex.value)
        s.dispose()
    }

    @Test
    fun `previous on first step is a no-op`() = runTest {
        val s = session(recipe(step(1), step(2)))
        s.previous()
        assertEquals(0, s.currentIndex.value)
        assertFalse(s.isFinished.value)
        s.dispose()
    }

    @Test
    fun `next on last step finishes instead of overflowing`() = runTest {
        val s = session(recipe(step(1), step(2)))
        s.next()
        s.next()
        assertTrue(s.isFinished.value)
        assertEquals(1, s.currentIndex.value)   // 索引不越界
        s.dispose()
    }

    @Test
    fun `goTo clamps out of range values`() = runTest {
        val s = session(recipe(step(1), step(2), step(3)))
        s.goTo(99)
        assertEquals(2, s.currentIndex.value)
        s.goTo(-3)
        assertEquals(0, s.currentIndex.value)
        s.dispose()
    }

    @Test
    fun `elapsedSeconds measures wall clock from construction`() = runTest {
        var now = 1_000_000L
        val s = session(recipe(step(1)), clock = { now })
        now += 95_000
        assertEquals(95, s.elapsedSeconds())
        s.dispose()
    }
}
