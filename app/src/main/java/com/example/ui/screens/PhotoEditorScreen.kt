package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.MediaItemEntity
import com.example.ui.theme.ViewerBlack
import com.example.util.CropAspectRatio
import com.example.util.PhotoColorMatrixBuilder
import com.example.util.PhotoFilterPreset

private enum class EditorTab {
    FILTERS,
    ADJUST,
    TRANSFORM,
}

@Composable
fun PhotoEditorScreen(
    item: MediaItemEntity,
    onCancel: () -> Unit,
    onSave: (
        preset: PhotoFilterPreset,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        cropRatio: CropAspectRatio,
        saveAsCopy: Boolean,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(EditorTab.FILTERS) }
    var selectedPreset by remember { mutableStateOf(PhotoFilterPreset.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var flipHorizontal by remember { mutableStateOf(false) }
    var selectedCrop by remember { mutableStateOf(CropAspectRatio.FREE) }
    var isSaving by remember { mutableStateOf(false) }

    val colorMatrix = remember(selectedPreset, brightness, contrast, saturation) {
        PhotoColorMatrixBuilder.buildComposeColorMatrix(
            preset = selectedPreset,
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
        )
    }

    val hasChanges = selectedPreset != PhotoFilterPreset.ORIGINAL ||
        brightness != 0f || contrast != 1f || saturation != 1f ||
        rotationDegrees != 0 || flipHorizontal || selectedCrop != CropAspectRatio.FREE

    BackHandler(enabled = !isSaving) { onCancel() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ViewerBlack)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Editor top bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(
                onClick = onCancel,
                enabled = !isSaving,
                modifier = Modifier.testTag("editor_cancel_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = Color.White,
                )
            }

            if (hasChanges) {
                TextButton(
                    onClick = {
                        selectedPreset = PhotoFilterPreset.ORIGINAL
                        brightness = 0f
                        contrast = 1f
                        saturation = 1f
                        rotationDegrees = 0
                        flipHorizontal = false
                        selectedCrop = CropAspectRatio.FREE
                    },
                    enabled = !isSaving,
                ) {
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }

            Button(
                onClick = {
                    isSaving = true
                    onSave(
                        selectedPreset,
                        brightness,
                        contrast,
                        saturation,
                        rotationDegrees,
                        flipHorizontal,
                        selectedCrop,
                        true,
                    )
                },
                enabled = hasChanges && !isSaving,
                modifier = Modifier.testTag("editor_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Text(text = stringResource(R.string.action_save_copy))
                }
            }
        }

        // Live preview canvas
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            val targetRatio = selectedCrop.ratio
            val cropModifier = if (targetRatio != null) {
                Modifier.aspectRatio(targetRatio)
            } else {
                Modifier.fillMaxSize()
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = cropModifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF111111)),
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(Uri.parse(item.uri))
                        .build(),
                    contentDescription = item.displayName,
                    contentScale = if (selectedCrop.ratio != null) ContentScale.Crop else ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = rotationDegrees.toFloat()
                            scaleX = if (flipHorizontal) -1f else 1f
                        },
                )
            }
        }

        // Editor tool panel
        Surface(
            color = Color(0xFF161618),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)) {
                when (activeTab) {
                    EditorTab.FILTERS -> {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            items(PhotoFilterPreset.entries) { preset ->
                                val isSelected = selectedPreset == preset
                                val thumbMatrix = remember(preset) {
                                    PhotoColorMatrixBuilder.buildComposeColorMatrix(
                                        preset = preset,
                                        brightness = 0f,
                                        contrast = 1f,
                                        saturation = 1f,
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedPreset = preset }
                                        .padding(2.dp)
                                        .testTag("editor_filter_${preset.name.lowercase()}"),
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(Uri.parse(item.uri))
                                            .size(160)
                                            .build(),
                                        contentDescription = stringResource(preset.labelRes),
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(thumbMatrix),
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 0.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(10.dp),
                                            ),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(preset.labelRes),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }

                    EditorTab.ADJUST -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        ) {
                            AdjustSliderRow(
                                label = stringResource(R.string.editor_brightness),
                                value = brightness,
                                valueRange = -0.45f..0.45f,
                                onValueChange = { brightness = it },
                            )
                            AdjustSliderRow(
                                label = stringResource(R.string.editor_contrast),
                                value = contrast,
                                valueRange = 0.5f..1.5f,
                                onValueChange = { contrast = it },
                            )
                            AdjustSliderRow(
                                label = stringResource(R.string.editor_saturation),
                                value = saturation,
                                valueRange = 0f..2f,
                                onValueChange = { saturation = it },
                            )
                        }
                    }

                    EditorTab.TRANSFORM -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                TransformButton(
                                    icon = Icons.Outlined.RotateLeft,
                                    label = stringResource(R.string.editor_rotate_left),
                                    onClick = { rotationDegrees = (rotationDegrees - 90) % 360 },
                                )
                                TransformButton(
                                    icon = Icons.Outlined.RotateRight,
                                    label = stringResource(R.string.editor_rotate_right),
                                    onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                                )
                                TransformButton(
                                    icon = Icons.Outlined.Flip,
                                    label = stringResource(R.string.editor_flip),
                                    onClick = { flipHorizontal = !flipHorizontal },
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) {
                                items(CropAspectRatio.entries) { ratio ->
                                    FilterChip(
                                        selected = selectedCrop == ratio,
                                        onClick = { selectedCrop = ratio },
                                        label = { Text(ratio.label) },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom tool tabs
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EditorTabButton(
                        icon = Icons.Outlined.AutoAwesome,
                        label = stringResource(R.string.editor_tab_filters),
                        selected = activeTab == EditorTab.FILTERS,
                        onClick = { activeTab = EditorTab.FILTERS },
                    )
                    EditorTabButton(
                        icon = Icons.Outlined.Tune,
                        label = stringResource(R.string.editor_tab_adjust),
                        selected = activeTab == EditorTab.ADJUST,
                        onClick = { activeTab = EditorTab.ADJUST },
                    )
                    EditorTabButton(
                        icon = Icons.Outlined.CropRotate,
                        label = stringResource(R.string.editor_tab_transform),
                        selected = activeTab == EditorTab.TRANSFORM,
                        onClick = { activeTab = EditorTab.TRANSFORM },
                    )
                }
            }
        }
    }
}

@Composable
private fun AdjustSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.width(74.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TransformButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF26262A),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun EditorTabButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.65f)
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = color,
            )
        }
    }
}
