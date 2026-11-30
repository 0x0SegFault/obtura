package app.obtura.data

import app.obtura.exposure.FilmKind
import app.obtura.exposure.Priority
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Units { METRES, FEET }

@Serializable
data class Settings(
    val bodyId: String = "iiif_red",
    val lensId: String = "elmar_16",
    val iso: Int = 400,
    val filmKind: FilmKind = FilmKind.COLOR_NEGATIVE,
    val priority: Priority = Priority.BALANCED,
    /** Added to the phone meter reading, in EV. Positive gives more light to the film. */
    val calibrationEv: Double = 0.0,
    val units: Units = Units.METRES,
    val appLock: Boolean = false,
    val secureScreen: Boolean = true,
    val introSeen: Boolean = false,
)

/** One photo on a roll. Speed in seconds; times are ISO-8601 local date-times written by the app. */
@Serializable
data class Frame(
    val number: Int,
    val seconds: Double? = null,
    val aperture: Double? = null,
    val note: String = "",
    val takenAt: String = "",
    /** Id of the encrypted sample photo taken with the phone, if any. */
    val photo: String? = null,
)

@Serializable
data class Roll(
    val id: String,
    val film: String,
    val iso: Int,
    val kind: FilmKind,
    val exposures: Int = 36,
    val loadedOn: String,
    val finished: Boolean = false,
    val frames: List<Frame> = emptyList(),
) {
    val nextFrame: Int get() = (frames.maxOfOrNull { it.number } ?: 0) + 1
}

@Serializable
data class AppData(
    val version: Int = 1,
    val settings: Settings = Settings(),
    val rolls: List<Roll> = emptyList(),
)

object AppDataJson {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(data: AppData): ByteArray = json.encodeToString(AppData.serializer(), data).encodeToByteArray()
    fun decode(bytes: ByteArray): AppData = json.decodeFromString(AppData.serializer(), bytes.decodeToString())
}
