package com.example.rtc

import android.content.Context
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.VideoCapturer

object CameraSwitchHelper {
    data class CameraChoice(
        val deviceName: String,
        val isFrontFacing: Boolean
    )

    fun enumerateCameras(context: Context): List<CameraChoice> {
        val enumerator = Camera2Enumerator(context)
        return enumerator.deviceNames.map { name ->
            CameraChoice(
                deviceName = name,
                isFrontFacing = enumerator.isFrontFacing(name)
            )
        }
    }

    fun createCapturer(context: Context, preferFront: Boolean = true): Pair<VideoCapturer?, Boolean> {
        val enumerator = Camera2Enumerator(context)
        val names = enumerator.deviceNames
        val chosen = names.firstOrNull { enumerator.isFrontFacing(it) == preferFront }
            ?: names.firstOrNull()
            ?: return null to preferFront
        val capturer = enumerator.createCapturer(chosen, null)
        return capturer to enumerator.isFrontFacing(chosen)
    }

    fun switchCamera(
        capturer: CameraVideoCapturer?,
        onDone: (isFrontCamera: Boolean) -> Unit
    ) {
        if (capturer == null) return
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                onDone(isFrontCamera)
            }

            override fun onCameraSwitchError(errorDescription: String?) {
                // Keep previous camera state smoothly
            }
        })
    }
}
