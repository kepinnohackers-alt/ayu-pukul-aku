package com.example.firebase

import androidx.annotation.Keep
import com.example.camera.ColorScience
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CameraPreset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorScience: String = ColorScience.HASSELBLAD.name,
    val exposureBias: Double = 0.0,
    val contrast: Double = 1.0,
    val saturation: Double = 1.0,
    val warmth: Double = 0.0,
    val sharpness: Double = 1.0,
    val vignette: Double = 0.0,
    val preferredZoom: Double = 1.0,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedColorScience(): ColorScience =
        ColorScience.entries.firstOrNull { it.name == colorScience } ?: ColorScience.OFF

    fun toCreateMap(uid: String): Map<String, Any> {
        val cleanName = name.trim().take(60)
        val cleanNotes = notes?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
        val base = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to cleanName,
            "colorScience" to resolvedColorScience().name,
            "exposureBias" to exposureBias.coerceIn(-2.0, 2.0),
            "contrast" to contrast.coerceIn(0.5, 1.8),
            "saturation" to saturation.coerceIn(0.0, 2.0),
            "warmth" to warmth.coerceIn(-1.0, 1.0),
            "sharpness" to sharpness.coerceIn(0.0, 2.0),
            "vignette" to vignette.coerceIn(0.0, 1.0),
            "preferredZoom" to preferredZoom.coerceIn(0.5, 500.0),
            "notes" to cleanNotes,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanName = name.trim().take(60)
        val cleanNotes = notes?.trim()?.take(200) ?: ""
        return mapOf(
            "name" to cleanName,
            "colorScience" to resolvedColorScience().name,
            "exposureBias" to exposureBias.coerceIn(-2.0, 2.0),
            "contrast" to contrast.coerceIn(0.5, 1.8),
            "saturation" to saturation.coerceIn(0.0, 2.0),
            "warmth" to warmth.coerceIn(-1.0, 1.0),
            "sharpness" to sharpness.coerceIn(0.0, 2.0),
            "vignette" to vignette.coerceIn(0.0, 1.0),
            "preferredZoom" to preferredZoom.coerceIn(0.5, 500.0),
            "notes" to cleanNotes,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
