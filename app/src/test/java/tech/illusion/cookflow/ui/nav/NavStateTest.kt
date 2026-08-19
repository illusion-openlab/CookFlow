package tech.illusion.cookflow.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavStateTest {

    @Test
    fun `starts on browse`() {
        assertEquals(Route.Browse, NavState().current)
    }

    @Test
    fun `openDetail then startCooking then finish`() {
        val nav = NavState()
        nav.openDetail("m1")
        assertEquals(Route.Detail("m1"), nav.current)
        nav.startCooking("m1")
        assertEquals(Route.Cooking("m1"), nav.current)
        nav.finish("m1", 1830)
        assertEquals(Route.Done("m1", 1830), nav.current)
    }

    @Test
    fun `back from detail returns to browse`() {
        val nav = NavState()
        nav.openDetail("m1")
        assertTrue(nav.back())
        assertEquals(Route.Browse, nav.current)
    }

    @Test
    fun `back from cooking returns to detail of the same recipe`() {
        val nav = NavState()
        nav.openDetail("m1")
        nav.startCooking("m1")
        assertTrue(nav.back())
        assertEquals(Route.Detail("m1"), nav.current)
    }

    @Test
    fun `back from done returns to browse not cooking`() {
        // 做完了不该退回步骤流程
        val nav = NavState()
        nav.openDetail("m1")
        nav.startCooking("m1")
        nav.finish("m1", 60)
        assertTrue(nav.back())
        assertEquals(Route.Browse, nav.current)
    }

    @Test
    fun `back at browse reports it cannot go further`() {
        val nav = NavState()
        assertFalse(nav.back())
        assertEquals(Route.Browse, nav.current)
    }

    @Test
    fun `backToBrowse resets from anywhere`() {
        val nav = NavState()
        nav.openDetail("m1")
        nav.startCooking("m1")
        nav.finish("m1", 60)
        nav.backToBrowse()
        assertEquals(Route.Browse, nav.current)
    }
}
