package com.example.engine

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.NormRect
import com.example.model.TrackedTarget
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Real-time on-device ML Kit Pose Detection analyzer for CameraX.
 * Detects real human opponents in the live camera frame and maps anatomical hit zones:
 * - HEAD (-60 HP)
 * - UPPER CHEST (-20 HP)
 * - CHEST (-15 HP)
 * - UNDER CHEST (-10 HP)
 */
class PoseTargetAnalyzer(
    private val onTargetUpdated: (TrackedTarget?) -> Unit
) : ImageAnalysis.Analyzer {

    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
    )

    private val isProcessing = AtomicBoolean(false)

    @Volatile
    private var lastFrameMs = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val now = SystemClock.elapsedRealtime()
        // Throttle to ~20fps AND drop frame immediately if ML Kit is still busy with the previous frame
        if (now - lastFrameMs < 48L || !isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        lastFrameMs = now

        val rotation = imageProxy.imageInfo.rotationDegrees
        val isRotated = rotation == 90 || rotation == 270
        val imgW = (if (isRotated) imageProxy.height else imageProxy.width).toFloat()
        val imgH = (if (isRotated) imageProxy.width else imageProxy.height).toFloat()

        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
        detector.process(inputImage)
            .addOnSuccessListener { pose ->
                val nose = pose.getPoseLandmark(PoseLandmark.NOSE)
                val leftEar = pose.getPoseLandmark(PoseLandmark.LEFT_EAR)
                val rightEar = pose.getPoseLandmark(PoseLandmark.RIGHT_EAR)
                val leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
                val rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
                val leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
                val rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)

                val shoulderOk = leftShoulder != null && rightShoulder != null &&
                    leftShoulder.inFrameLikelihood > 0.35f && rightShoulder.inFrameLikelihood > 0.35f
                val headOk = nose != null && nose.inFrameLikelihood > 0.4f

                if (!shoulderOk && !headOk) {
                    onTargetUpdated(null)
                    return@addOnSuccessListener
                }

                // Compute normalized coordinates (0f..1f)
                val sLeftX = if (shoulderOk) min(leftShoulder.position.x, rightShoulder.position.x) / imgW else (nose!!.position.x / imgW - 0.14f)
                val sRightX = if (shoulderOk) max(leftShoulder.position.x, rightShoulder.position.x) / imgW else (nose!!.position.x / imgW + 0.14f)
                val shoulderW = (sRightX - sLeftX).coerceAtLeast(0.10f)
                val shoulderCenterX = (sLeftX + sRightX) * 0.5f

                val shoulderY = if (shoulderOk) {
                    ((leftShoulder.position.y + rightShoulder.position.y) * 0.5f) / imgH
                } else {
                    (nose!!.position.y / imgH) + shoulderW * 0.72f
                }

                val hipY = if (leftHip != null && rightHip != null &&
                    leftHip.inFrameLikelihood > 0.25f && rightHip.inFrameLikelihood > 0.25f
                ) {
                    ((leftHip.position.y + rightHip.position.y) * 0.5f) / imgH
                } else {
                    (shoulderY + shoulderW * 1.48f).coerceAtMost(0.98f)
                }

                val torsoH = (hipY - shoulderY).coerceAtLeast(shoulderW * 0.9f)
                val bodyPadX = shoulderW * 0.12f

                // Head box derived from nose & ears (fallback relative to shoulder width)
                val headCenterX = nose?.let { it.position.x / imgW } ?: shoulderCenterX
                val earSpan = if (leftEar != null && rightEar != null) {
                    abs(leftEar.position.x - rightEar.position.x) / imgW
                } else {
                    shoulderW * 0.48f
                }
                val headHalfW = (max(earSpan * 0.65f, shoulderW * 0.28f)).coerceIn(0.055f, 0.22f)
                val headCenterY = nose?.let { it.position.y / imgH } ?: (shoulderY - headHalfW * 1.4f)
                val headHalfH = (headHalfW * 1.25f).coerceIn(0.06f, 0.22f)

                val headRect = NormRect(
                    left = (headCenterX - headHalfW).coerceIn(0f, 1f),
                    top = (headCenterY - headHalfH).coerceIn(0f, 1f),
                    right = (headCenterX + headHalfW).coerceIn(0f, 1f),
                    bottom = (headCenterY + headHalfH * 0.95f).coerceIn(0f, 1f)
                )

                val torsoLeft = (sLeftX - bodyPadX).coerceIn(0f, 1f)
                val torsoRight = (sRightX + bodyPadX).coerceIn(0f, 1f)

                val upperChestBottom = (shoulderY + torsoH * 0.30f).coerceIn(0f, 1f)
                val chestBottom = (shoulderY + torsoH * 0.66f).coerceIn(0f, 1f)
                val underChestBottom = (shoulderY + torsoH * 1.06f).coerceIn(0f, 1f)

                val target = TrackedTarget(
                    head = headRect,
                    upperChest = NormRect(torsoLeft, shoulderY.coerceIn(0f, 1f), torsoRight, upperChestBottom),
                    chest = NormRect(torsoLeft, upperChestBottom, torsoRight, chestBottom),
                    underChest = NormRect(torsoLeft, chestBottom, torsoRight, underChestBottom),
                    timestampMs = SystemClock.elapsedRealtime()
                )
                onTargetUpdated(target)
            }
            .addOnFailureListener {
                onTargetUpdated(null)
            }
            .addOnCompleteListener {
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    fun close() {
        try {
            detector.close()
        } catch (_: Exception) {
        }
    }
}
