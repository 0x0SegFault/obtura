package app.obtura.camera

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

class CameraFileException(message: String) : Exception(message)

/**
 * A camera shared as a small JSON file (".obtura-camera"): one body and its lenses.
 * Imported files are checked like any untrusted input and get new ids.
 */
@Serializable
data class CameraFile(val obturaCamera: Int = 1, val body: Body, val lenses: List<Lens> = emptyList())

object CameraFiles {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; prettyPrint = true }
    const val EXTENSION = "obtura-camera"
    private const val MAX_BYTES = 64 * 1024

    fun encode(body: Body, lenses: List<Lens>): String =
        json.encodeToString(CameraFile.serializer(), CameraFile(body = body.copy(custom = false), lenses = lenses.map { it.copy(custom = false) }))

    /** @throws CameraFileException with a short reason when the file is not a valid camera. */
    fun decode(text: String): CameraFile {
        if (text.length > MAX_BYTES) throw CameraFileException("too large")
        val file = try {
            json.decodeFromString(CameraFile.serializer(), text)
        } catch (e: Exception) {
            throw CameraFileException("not a camera file")
        }
        if (file.obturaCamera != 1) throw CameraFileException("unknown version")
        check(file.body)
        if (file.lenses.size > 20) throw CameraFileException("too many lenses")
        file.lenses.forEach(::check)
        val lenses = file.lenses.map { it.copy(id = newId("lens"), custom = true) }
        val body = file.body.copy(
            id = newId("cam"), custom = true, guide = Guide.GENERAL, checked = false,
            speeds = file.body.speeds.sortedBy { it.seconds },
            lensIds = lenses.map { it.id },
        )
        return CameraFile(body = body, lenses = lenses)
    }

    fun check(body: Body) {
        if (body.name.isBlank() || body.name.length > 80) throw CameraFileException("bad name")
        if (body.speeds.isEmpty() || body.speeds.size > 40) throw CameraFileException("bad speeds")
        body.speeds.forEach {
            if (!(it.seconds >= 1.0 / 16000 && it.seconds <= 120.0)) throw CameraFileException("bad speed")
            if (it.mark.length > 8) throw CameraFileException("bad speed mark")
        }
        if (body.speeds.map { it.seconds }.toSet().size != body.speeds.size) throw CameraFileException("speed twice")
        if (body.slowIndex.length > 8 || body.slowRest.length > 8 || body.flashDial.length > 8) throw CameraFileException("bad mark")
        body.flashSync?.let { if (!(it >= 1.0 / 16000 && it <= 1.0)) throw CameraFileException("bad flash speed") }
    }

    fun check(lens: Lens) {
        if (lens.name.isBlank() || lens.name.length > 80) throw CameraFileException("bad lens name")
        if (!(lens.focalMm >= 4.0 && lens.focalMm <= 2000.0)) throw CameraFileException("bad focal length")
        if (lens.apertures.isEmpty() || lens.apertures.size > 30) throw CameraFileException("bad apertures")
        if (lens.apertures.any { !(it >= 0.7 && it <= 128.0) }) throw CameraFileException("bad aperture")
        if (lens.apertures.zipWithNext().any { (a, b) -> b <= a }) throw CameraFileException("apertures out of order")
        if (!(lens.minFocusM >= 0.01 && lens.minFocusM <= 100.0)) throw CameraFileException("bad close focus")
    }

    fun newId(prefix: String): String =
        prefix + "_" + (1..16).joinToString("") { "0123456789abcdef"[Random.nextInt(16)].toString() }
}

/** Search in the catalogue and the user's cameras. Case and accents do not matter; every word must match. */
object CameraSearch {
    fun fold(s: String): String = buildString {
        for (c in s.lowercase()) append(FOLD[c] ?: c)
    }

    private val FOLD = mapOf(
        'á' to 'a', 'à' to 'a', 'â' to 'a', 'ä' to 'a', 'é' to 'e', 'è' to 'e', 'ê' to 'e', 'ë' to 'e',
        'í' to 'i', 'î' to 'i', 'ï' to 'i', 'ó' to 'o', 'ô' to 'o', 'ö' to 'o', 'ú' to 'u', 'ù' to 'u',
        'û' to 'u', 'ü' to 'u', 'ç' to 'c', 'ñ' to 'n', '-' to ' ', '/' to ' ',
    )

    fun search(query: String, bodies: List<Body>): List<Body> {
        val words = fold(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return bodies
        return bodies.filter { b ->
            val name = fold(b.name).replace(" ", "")
            val spaced = fold(b.name)
            words.all { w -> w in spaced || w.replace(" ", "") in name }
        }
    }
}
