package com.example.util

import android.graphics.ColorMatrix as AndroidColorMatrix
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import com.example.R

enum class PhotoFilterPreset(
    @StringRes val labelRes: Int,
) {
    ORIGINAL(R.string.filter_original),
    VIVID(R.string.filter_vivid),
    WARM(R.string.filter_warm),
    COOL(R.string.filter_cool),
    BW(R.string.filter_bw),
    SEPIA(R.string.filter_sepia),
    VINTAGE(R.string.filter_vintage),
    DRAMA(R.string.filter_drama),
}

enum class CropAspectRatio(
    val label: String,
    val ratio: Float?,
) {
    FREE("मूल", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    THREE_FOUR("3:4", 3f / 4f),
    SIXTEEN_NINE("16:9", 16f / 9f),
}

object PhotoColorMatrixBuilder {
    fun buildAndroidColorMatrix(
        preset: PhotoFilterPreset,
        brightness: Float, // -0.5f..0.5f
        contrast: Float,   // 0.5f..1.5f
        saturation: Float, // 0f..2f
    ): AndroidColorMatrix {
        val result = AndroidColorMatrix()

        // Apply preset base
        val presetMatrix = when (preset) {
            PhotoFilterPreset.ORIGINAL -> AndroidColorMatrix()
            PhotoFilterPreset.VIVID -> AndroidColorMatrix().apply {
                setSaturation(1.38f)
                postConcat(scaleMatrix(1.06f, 1.04f, 1.04f, 2f))
            }
            PhotoFilterPreset.WARM -> AndroidColorMatrix(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, 12f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 0.88f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            PhotoFilterPreset.COOL -> AndroidColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, -6f,
                    0f, 1.00f, 0f, 0f, 4f,
                    0f, 0f, 1.16f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            PhotoFilterPreset.BW -> AndroidColorMatrix().apply {
                setSaturation(0f)
            }
            PhotoFilterPreset.SEPIA -> AndroidColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            PhotoFilterPreset.VINTAGE -> AndroidColorMatrix(
                floatArrayOf(
                    0.94f, 0.08f, 0.04f, 0f, 10f,
                    0.04f, 0.90f, 0.04f, 0f, 8f,
                    0.02f, 0.06f, 0.78f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            PhotoFilterPreset.DRAMA -> AndroidColorMatrix().apply {
                setSaturation(0.75f)
                postConcat(contrastMatrix(1.22f, -12f))
            }
        }
        result.postConcat(presetMatrix)

        // Saturation slider
        val satMatrix = AndroidColorMatrix().apply {
            setSaturation(saturation)
        }
        result.postConcat(satMatrix)

        // Contrast & brightness slider
        val translate = (brightness * 128f) + (128f * (1f - contrast))
        val adjustMatrix = AndroidColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        result.postConcat(adjustMatrix)
        return result
    }

    fun buildComposeColorMatrix(
        preset: PhotoFilterPreset,
        brightness: Float,
        contrast: Float,
        saturation: Float,
    ): ComposeColorMatrix {
        return ComposeColorMatrix(
            buildAndroidColorMatrix(preset, brightness, contrast, saturation).array,
        )
    }

    private fun scaleMatrix(r: Float, g: Float, b: Float, offset: Float): AndroidColorMatrix {
        return AndroidColorMatrix(
            floatArrayOf(
                r, 0f, 0f, 0f, offset,
                0f, g, 0f, 0f, offset,
                0f, 0f, b, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    private fun contrastMatrix(scale: Float, extraOffset: Float): AndroidColorMatrix {
        val offset = 128f * (1f - scale) + extraOffset
        return AndroidColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, offset,
                0f, scale, 0f, 0f, offset,
                0f, 0f, scale, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
}
