package app.obtura.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Size
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import app.obtura.exposure.Exposure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max

/** What the phone camera chose in automatic mode, turned into a light level (EV at ISO 100). */
data class PhoneReading(val ev100: Double, val aperture: Double, val seconds: Double, val iso: Double)

/**
 * The back camera used as a reflected-light meter, plus small sample photos.
 * Nothing is recorded or saved except a photo the user asks for.
 */
class MeterCamera(private val context: Context) {
    private val _reading = MutableStateFlow<PhoneReading?>(null)
    val reading: StateFlow<PhoneReading?> = _reading

    private var camera: Camera? = null
    private var capture: ImageCapture? = null
    private var provider: ProcessCameraProvider? = null
    private var smoothed: Double? = null

    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    fun bind(owner: LifecycleOwner, view: PreviewView, onError: () -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val builder = Preview.Builder()
                Camera2Interop.Extender(builder).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                        read(result)
                    }
                })
                val preview = builder.build().also { it.surfaceProvider = view.surfaceProvider }
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(ResolutionStrategy(Size(1600, 1200), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                            .build(),
                    )
                    .build()
                capture = imageCapture
                p.unbindAll()
                camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            } catch (_: Exception) {
                onError()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbind() {
        provider?.unbindAll()
        camera = null
        capture = null
        smoothed = null
        _reading.value = null
    }

    /** Spot reading: meter (and focus) on the point the user tapped. */
    fun meterAt(view: PreviewView, x: Float, y: Float) {
        val point = view.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AF)
            .setAutoCancelDuration(8, TimeUnit.SECONDS)
            .build()
        camera?.cameraControl?.startFocusAndMetering(action)
        smoothed = null
    }

    private fun read(result: TotalCaptureResult) {
        val ns = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: return
        val sensitivity = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: return
        val aperture = result.get(CaptureResult.LENS_APERTURE) ?: return
        if (ns <= 0 || sensitivity <= 0 || aperture <= 0f) return
        // Some phones add digital gain after the sensor; it counts like a higher ISO.
        val boost = result.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST) ?: 100
        val iso = sensitivity * boost / 100.0
        val seconds = ns / 1e9
        val ev = Exposure.ev100(aperture.toDouble(), seconds, iso)
        // Smooth small changes (about 0.5 s), follow big ones at once.
        val s = smoothed
        val next = if (s == null || abs(ev - s) > 1.5) ev else s + (ev - s) * 0.15
        smoothed = next
        val old = _reading.value
        if (old == null || abs(old.ev100 - next) > 0.05) {
            _reading.value = PhoneReading(next, aperture.toDouble(), seconds, iso)
        }
    }

    /** A small JPEG of what the camera sees, upright, with no metadata (no location). */
    suspend fun takeSample(): ByteArray {
        val c = capture ?: throw IllegalStateException("Camera not ready")
        return suspendCancellableCoroutine { cont ->
            c.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bytes = runCatching { toJpeg(image) }
                    image.close()
                    bytes.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
                }

                override fun onError(exception: ImageCaptureException) {
                    cont.resumeWithException(exception)
                }
            })
        }
    }

    @SuppressLint("UnsafeOptInUsageError")
    private fun toJpeg(image: ImageProxy): ByteArray {
        val bitmap = image.toBitmap()
        val scale = MAX_SIDE.toFloat() / max(bitmap.width, bitmap.height)
        val m = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            postRotate(image.imageInfo.rotationDegrees.toFloat())
        }
        val upright = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        val out = ByteArrayOutputStream()
        upright.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }

    companion object {
        const val MAX_SIDE = 1600

        fun decode(jpeg: ByteArray, maxSide: Int): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
}
