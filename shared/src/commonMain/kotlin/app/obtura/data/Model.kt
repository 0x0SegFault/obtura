package app.obtura.data

import app.obtura.camera.Body
import app.obtura.camera.Gear
import app.obtura.camera.Lens
import app.obtura.exposure.FilmKind
import app.obtura.exposure.Priority
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Units { METRES, FEET }

@Serializable
data class Settings(
    val bodyId: String = "any_1000",
    val lensId: String = "std_50_2",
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
    /** Light level used for the setting (EV at ISO 100), and where it came from. */
    val ev100: Double? = null,
    val source: LightSource = LightSource.MANUAL,
    /** What the user saw on the developed film. */
    val result: Result? = null,
    /** Id of the encrypted scan of the developed photo, if imported. */
    val scan: String? = null,
    /** Automatic remarks on the scan (suggestions only). */
    val scanFlags: List<ScanFlag> = emptyList(),
    /** The effect was wanted (blur, dark mood…): shown, but left out of the advice. */
    val intended: Boolean = false,
)

enum class LightSource { METER, SUNNY, MANUAL }

/** How a developed photo looks, rated by the user. */
enum class Result { GOOD, TOO_DARK, TOO_LIGHT, BLURRY, OUT_OF_FOCUS }

/** Automatic remarks on a scan. Suggestions only: labs correct brightness, and blur can be wanted. */
@Serializable
enum class ScanFlag { VERY_DARK, VERY_LIGHT, SOFT }

@Serializable
data class Roll(
    val id: String,
    val film: String,
    val iso: Int,
    val kind: FilmKind,
    val exposures: Int = 36,
    val loadedOn: String,
    /** Name of the camera the roll was loaded in. */
    val camera: String = "",
    val finished: Boolean = false,
    /** The user reviewed the developed photos. */
    val reviewed: Boolean = false,
    val frames: List<Frame> = emptyList(),
) {
    val nextFrame: Int get() = (frames.maxOfOrNull { it.number } ?: 0) + 1
}

@Serializable
data class AppData(
    val version: Int = 1,
    val settings: Settings = Settings(),
    val rolls: List<Roll> = emptyList(),
    /** Cameras and lenses the user added or imported. */
    val cameras: List<Body> = emptyList(),
    val lenses: List<Lens> = emptyList(),
) {
    fun body(): Body = Gear.findBody(settings.bodyId, cameras)
    fun lens(): Lens = Gear.findLens(settings.lensId, lenses)
}

object AppDataJson {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(data: AppData): ByteArray = json.encodeToString(AppData.serializer(), data).encodeToByteArray()
    fun decode(bytes: ByteArray): AppData = json.decodeFromString(AppData.serializer(), bytes.decodeToString())
}
