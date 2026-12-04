package app.obtura

import app.obtura.camera.CameraFileException
import app.obtura.camera.CameraFiles
import app.obtura.camera.CameraSearch
import app.obtura.camera.DialSteps
import app.obtura.camera.Gear
import app.obtura.camera.Guide
import app.obtura.camera.StepKind
import app.obtura.data.AppData
import app.obtura.data.AppDataJson
import app.obtura.data.Settings
import app.obtura.exposure.Exposure
import app.obtura.exposure.FilmKind
import app.obtura.exposure.Priority
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CatalogTest {
    @Test
    fun catalogueIsValid() {
        assertEquals(Gear.bodies.size, Gear.bodies.map { it.id }.toSet().size)
        assertEquals(Gear.lenses.size, Gear.lenses.map { it.id }.toSet().size)
        Gear.bodies.forEach { b ->
            CameraFiles.check(b)
            assertEquals(b.speeds.sortedBy { it.seconds }, b.speeds, b.id)
            b.lensIds.forEach { id -> assertTrue(Gear.lenses.any { it.id == id }, "${b.id} lens $id") }
        }
        Gear.lenses.forEach(CameraFiles::check)
        assertEquals(Guide.LEICA_IIIF, Gear.IIIF_RED.guide)
    }

    @Test
    fun aperturesFromWidestToSmallest() {
        assertEquals(listOf(1.8, 2.8, 4.0, 5.6, 8.0, 11.0, 16.0, 22.0), Gear.apertures(1.8, 22.0))
        assertEquals(listOf(1.7, 2.0, 2.8, 4.0, 5.6, 8.0, 11.0, 16.0), Gear.apertures(1.7, 16.0))
        assertEquals(listOf(2.0, 2.8, 4.0, 5.6, 8.0, 11.0, 16.0), Gear.apertures(2.0, 16.0))
    }

    @Test
    fun searchIgnoresCaseAccentsAndDashes() {
        assertEquals("pentax_k1000", CameraSearch.search("k1000", Gear.bodies).single().id)
        assertEquals("canon_ae1", CameraSearch.search("canon ae1", Gear.bodies).single().id)
        assertEquals("zenit_e", CameraSearch.search("ZÉNIT", Gear.bodies).single().id)
        assertEquals(2, CameraSearch.search("iiif", Gear.bodies).size)
        assertEquals(Gear.bodies, CameraSearch.search("  ", Gear.bodies))
        assertTrue(CameraSearch.search("nothing like this", Gear.bodies).isEmpty())
    }

    @Test
    fun oneDialCameraSteps() {
        val k1000 = Gear.findBody("pentax_k1000")
        val steps = DialSteps.forSpeed(k1000, k1000.speeds.first { it.mark == "125" }, 1.0 / 50)
        assertEquals(listOf(StepKind.WIND, StepKind.SET_SPEED), steps.map { it.kind })
        assertEquals("125", steps[1].mark)
    }

    @Test
    fun meterWorksForEveryCamera() {
        Gear.bodies.forEach { b ->
            val lens = Gear.findLens(b.lensIds.first())
            val s = Exposure.suggest(13.0, 400, b, lens, FilmKind.COLOR_NEGATIVE, Priority.BALANCED)
            assertTrue(kotlin.math.abs(s.best.over) <= 0.6, "${b.id}: ${s.best.over}")
        }
    }

    @Test
    fun cameraFileRoundTripGetsNewIds() {
        val body = Gear.findBody("zenit_e")
        val text = CameraFiles.encode(body, listOf(Gear.findLens("helios_44_2")))
        val back = CameraFiles.decode(text)
        assertEquals(body.speeds, back.body.speeds)
        assertEquals(body.name, back.body.name)
        assertTrue(back.body.custom && back.body.id != body.id && back.body.id.startsWith("cam_"))
        assertEquals(listOf(back.lenses.single().id), back.body.lensIds)
        assertEquals(Guide.GENERAL, back.body.guide)
    }

    @Test
    fun badCameraFilesAreRefused() {
        assertFailsWith<CameraFileException> { CameraFiles.decode("hello") }
        assertFailsWith<CameraFileException> { CameraFiles.decode("""{"body":{"id":"x","name":"","speeds":[]}}""") }
        val bad = CameraFiles.encode(Gear.findBody("zenit_e"), emptyList()).replace("0.002", "500.0")
        assertFailsWith<CameraFileException> { CameraFiles.decode(bad) }
    }

    @Test
    fun ownCamerasAreSavedAndFound() {
        val file = CameraFiles.decode(CameraFiles.encode(Gear.findBody("kiev_4"), listOf(Gear.findLens("jupiter_8"))))
        val data = AppData(settings = Settings(bodyId = file.body.id, lensId = file.lenses[0].id), cameras = listOf(file.body), lenses = file.lenses)
        val back = AppDataJson.decode(AppDataJson.encode(data))
        assertEquals(file.body, back.body())
        assertEquals(file.lenses[0], back.lens())
        // Saved data always holds the chosen camera; with none, Obtura uses no camera model.
        assertEquals("any_1000", AppDataJson.decode("""{"settings":{}}""".encodeToByteArray()).body().id)
        assertEquals("iiif_red", AppDataJson.decode("""{"settings":{"bodyId":"iiif_red"}}""".encodeToByteArray()).body().id)
    }
}
