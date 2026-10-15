package com.example.imageborder.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.imageborder.model.AspectRatioPreset
import com.example.imageborder.model.BorderColorOption
import com.example.imageborder.model.FrameCalculator
import com.example.imageborder.model.FrameResult
import com.example.imageborder.model.PhotoItem
import com.example.imageborder.util.ImageUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val photos: List<PhotoItem> = emptyList(),
    val selectedIndex: Int = 0,
    val selectedPreset: AspectRatioPreset = AspectRatioPreset.PORTRAIT_3_4,
    val selectedColor: BorderColorOption = BorderColorOption.WHITE,
    val extraMarginPercent: Float = 0f,
    val isProcessing: Boolean = false,
    val processingProgress: Float = 0f,
    val processingStatus: String = "",
    val userMessage: String? = null
) {
    val currentPhoto: PhotoItem?
        get() = photos.getOrNull(selectedIndex)

    val currentFrameResult: FrameResult?
        get() {
            val photo = currentPhoto ?: return null
            return FrameCalculator.calculate(
                inputWidth = photo.originalWidth,
                inputHeight = photo.originalHeight,
                preset = selectedPreset,
                extraMarginPercent = extraMarginPercent
            )
        }
}

class ImageBorderViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun loadImages(uris: List<Uri>) {
        if (uris.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingStatus = "Loading ${uris.size} photo(s)...",
                    processingProgress = 0f
                )
            }

            val loadedList = mutableListOf<PhotoItem>()
            val total = uris.size

            uris.forEachIndexed { index, uri ->
                _uiState.update {
                    it.copy(
                        processingProgress = (index + 1).toFloat() / total,
                        processingStatus = "Reading image ${index + 1} of $total..."
                    )
                }
                val photo = ImageUtils.loadPhotoItem(getApplication(), uri)
                if (photo != null) {
                    loadedList.add(photo)
                }
            }

            if (loadedList.isNotEmpty()) {
                val first = loadedList.first()
                // Auto-suggest optimal default preset based on orientation
                val initialPreset = if (first.isPortrait) {
                    AspectRatioPreset.PORTRAIT_3_4
                } else {
                    AspectRatioPreset.PORTRAIT_3_4
                }

                _uiState.update { current ->
                    current.copy(
                        photos = current.photos + loadedList,
                        selectedIndex = if (current.photos.isEmpty()) 0 else current.selectedIndex,
                        selectedPreset = if (current.photos.isEmpty()) initialPreset else current.selectedPreset,
                        isProcessing = false,
                        userMessage = "Loaded ${loadedList.size} photo(s)"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        userMessage = "Could not load selected images"
                    )
                }
            }
        }
    }

    fun selectPhoto(index: Int) {
        if (index in _uiState.value.photos.indices) {
            _uiState.update { it.copy(selectedIndex = index) }
        }
    }

    fun removePhoto(index: Int) {
        _uiState.update { current ->
            val updated = current.photos.toMutableList().apply {
                if (index in indices) removeAt(index)
            }
            val newIndex = if (updated.isEmpty()) 0 else current.selectedIndex.coerceAtMost(updated.size - 1)
            current.copy(
                photos = updated,
                selectedIndex = newIndex
            )
        }
    }

    fun clearAllPhotos() {
        _uiState.update {
            it.copy(
                photos = emptyList(),
                selectedIndex = 0,
                userMessage = "Cleared all photos"
            )
        }
    }

    fun setPreset(preset: AspectRatioPreset) {
        _uiState.update { it.copy(selectedPreset = preset) }
    }

    fun setColor(color: BorderColorOption) {
        _uiState.update { it.copy(selectedColor = color) }
    }

    fun setExtraMargin(marginPercent: Float) {
        _uiState.update { it.copy(extraMarginPercent = marginPercent) }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    fun exportCurrentPhoto() {
        val state = _uiState.value
        val photo = state.currentPhoto ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingStatus = "Exporting high-resolution photo...",
                    processingProgress = 0.5f
                )
            }

            val result = ImageUtils.exportFramedImage(
                context = getApplication(),
                photo = photo,
                preset = state.selectedPreset,
                borderColorArgb = state.selectedColor.argbInt,
                extraMarginPercent = state.extraMarginPercent
            )

            result.fold(
                onSuccess = { uri ->
                    val frame = state.currentFrameResult
                    val sizeStr = if (frame != null) "${frame.outputWidth} × ${frame.outputHeight} px" else ""
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            userMessage = "Saved to Gallery! ($sizeStr)"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            userMessage = "Export failed: ${err.localizedMessage}"
                        )
                    }
                }
            )
        }
    }

    fun exportAllPhotos() {
        val state = _uiState.value
        val photos = state.photos
        if (photos.isEmpty()) return

        viewModelScope.launch {
            val total = photos.size
            var savedCount = 0

            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingStatus = "Exporting 0 of $total...",
                    processingProgress = 0f
                )
            }

            photos.forEachIndexed { index, photo ->
                _uiState.update {
                    it.copy(
                        processingStatus = "Exporting ${index + 1} of $total: ${photo.fileName}...",
                        processingProgress = (index).toFloat() / total
                    )
                }

                val result = ImageUtils.exportFramedImage(
                    context = getApplication(),
                    photo = photo,
                    preset = state.selectedPreset,
                    borderColorArgb = state.selectedColor.argbInt,
                    extraMarginPercent = state.extraMarginPercent
                )

                if (result.isSuccess) {
                    savedCount++
                }
            }

            _uiState.update {
                it.copy(
                    isProcessing = false,
                    userMessage = "Successfully exported $savedCount of $total photos to Gallery!"
                )
            }
        }
    }

    fun shareCurrentPhoto() {
        val state = _uiState.value
        val photo = state.currentPhoto ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isProcessing = true,
                    processingStatus = "Preparing image for sharing...",
                    processingProgress = 0.5f
                )
            }

            val result = ImageUtils.createShareableImage(
                context = getApplication(),
                photo = photo,
                preset = state.selectedPreset,
                borderColorArgb = state.selectedColor.argbInt,
                extraMarginPercent = state.extraMarginPercent
            )

            result.fold(
                onSuccess = { shareUri ->
                    _uiState.update { it.copy(isProcessing = false) }
                    ImageUtils.shareImage(getApplication(), shareUri)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            userMessage = "Sharing failed: ${err.localizedMessage}"
                        )
                    }
                }
            )
        }
    }
}
