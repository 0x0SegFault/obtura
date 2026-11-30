package app.obtura

import app.obtura.model3d.LeicaModel
import app.obtura.model3d.Part
import app.obtura.model3d.Renderer3d
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Model3dTest {
    private val w = 600f
    private val h = 420f

    private fun partAtLabel(part: Part): Part? {
        val faces = Renderer3d.project(LeicaModel.faces, part.yaw, part.pitch, w, h)
        val label = Renderer3d.labels(LeicaModel.anchors, part.yaw, part.pitch, w, h).first { it.part == part }
        return Renderer3d.hit(faces, label.x, label.y)
    }

    @Test
    fun everyPartHasAnAnchor() {
        assertEquals(Part.entries.toSet(), LeicaModel.anchors.map { it.part }.toSet())
        Part.entries.forEach { p -> assertTrue(LeicaModel.faces.any { it.part == p }, "no faces for $p") }
    }

    @Test
    fun eachPartIsVisibleAndTappableFromItsOwnView() {
        // From each part's preferred view, its number is on screen and a tap on it hits that part.
        Part.entries.forEach { p -> assertEquals(p, partAtLabel(p), "view of $p") }
    }

    @Test
    fun backFacesAreDropped() {
        val front = Renderer3d.project(LeicaModel.faces, 0.0, 0.0, w, h)
        assertTrue(front.none { it.part == Part.EYEPIECE }, "eyepiece is on the back")
        assertTrue(front.size < LeicaModel.faces.size)
        val sorted = front.zipWithNext().all { (a, b) -> a.depth <= b.depth }
        assertTrue(sorted, "drawn back to front")
    }

    @Test
    fun nearestAngleTurnsTheShortWay() {
        assertEquals(370.0, Renderer3d.nearestAngle(350.0, 10.0), 1e-9)
        assertEquals(-20.0, Renderer3d.nearestAngle(10.0, 340.0), 1e-9)
    }
}

class Model3dSidesTest {
    @Test
    fun seenFromTheBackTheWindingKnobIsOnTheRight() {
        val labels = Renderer3d.labels(LeicaModel.anchors, 180.0, 30.0, 600f, 420f).associateBy { it.part }
        assertTrue(labels.getValue(Part.WIND).x > 300f, "winding knob right")
        assertTrue(labels.getValue(Part.REWIND).x < 300f, "rewind knob left")
        assertTrue(Part.LENS !in labels, "the lens is hidden from the back")
    }

    @Test
    fun seenFromTheFrontTheSlowDialIsOnTheLeftOfTheLens() {
        val labels = Renderer3d.labels(LeicaModel.anchors, 0.0, 10.0, 600f, 420f).associateBy { it.part }
        assertTrue(labels.getValue(Part.SLOW_DIAL).x < labels.getValue(Part.LENS).x)
    }
}
