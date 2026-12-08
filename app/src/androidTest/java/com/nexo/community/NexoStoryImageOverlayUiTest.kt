package com.nexo.community

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoStoryImageOverlayUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun imageOverlayEditorUpdatesTextAndEmojiStickerSelection() {
        var text = ""
        var sticker: String? = null
        var rotation = 0
        var cropMode = "original"
        var photoFilter = "original"
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryOverlayEditor(
                    mediaUri = Uri.parse("content://nexo.test/story-image"),
                    overlayText = text,
                    onOverlayTextChange = { text = it },
                    selectedSticker = sticker,
                    onStickerChange = { sticker = it },
                    rotationDegrees = rotation,
                    onRotate = { rotation = (rotation + 90) % 360 },
                    cropMode = cropMode,
                    onCropModeChange = { cropMode = it },
                    photoFilter = photoFilter,
                    onPhotoFilterChange = { photoFilter = it }
                )
            }
        }
        composeRule.onNodeWithText("Overlay text").assertIsDisplayed().performTextInput("A good day")
        composeRule.onNodeWithText("🎉").performClick()
        composeRule.onNodeWithText("Rotate 90° · 0°").performClick()
        composeRule.onNodeWithText("Square").performClick()
        composeRule.onNodeWithText("Monochrome").performClick()
        composeRule.runOnIdle {
            assertEquals("A good day", text)
            assertEquals("🎉", sticker)
            assertEquals(90, rotation)
            assertEquals("square", cropMode)
            assertEquals("monochrome", photoFilter)
        }
        composeRule.onNodeWithText("🎉").assertIsSelected()
        composeRule.onNodeWithText("🎉 A good day").assertIsDisplayed()
        composeRule.onNodeWithText("Rotate 90° · 90°").assertIsDisplayed()
        composeRule.onNodeWithText("Square").assertIsSelected()
        composeRule.onNodeWithText("Monochrome").assertIsSelected()
        composeRule.onNodeWithContentDescription(
            "Story photo preview, square crop, rotated 90 degrees"
        ).assertIsDisplayed()
    }

    @Test
    fun sourceExifOrientationIsAppliedBeforePhotoCropOrOverlay() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.cacheDir, "nexo-story-exif-source.jpg")
        val output = File(context.cacheDir, "nexo-story-exif-output.jpg")
        val original = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
        original.eraseColor(Color.rgb(56, 96, 136))
        FileOutputStream(source).use { stream ->
            assertTrue(original.compress(Bitmap.CompressFormat.JPEG, 92, stream))
        }
        original.recycle()
        ExifInterface(source.absolutePath).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }

        renderNexoStoryImageOverlay(source, output, overlayContent = null)
        val decoded = BitmapFactory.decodeFile(output.absolutePath)
        assertEquals(480, decoded.width)
        assertEquals(320, decoded.height)
        decoded.recycle()
        source.delete()
        output.delete()
    }

    @Test
    fun photoRotationAndSquareCropChangeOutputDimensions() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.cacheDir, "nexo-story-crop-source.png")
        val output = File(context.cacheDir, "nexo-story-crop-output.jpg")
        val original = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
        original.eraseColor(Color.rgb(30, 80, 120))
        FileOutputStream(source).use { stream ->
            assertTrue(original.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        original.recycle()

        renderNexoStoryImageOverlay(source, output, null, rotationDegrees = 90, cropMode = "square")
        val decoded = BitmapFactory.decodeFile(output.absolutePath)
        assertEquals(320, decoded.width)
        assertEquals(320, decoded.height)
        decoded.recycle()
        source.delete()
        output.delete()
    }

    @Test
    fun photoOverlayRendererCreatesJpegDerivativeWithoutChangingSource() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.cacheDir, "nexo-story-overlay-source.png")
        val output = File(context.cacheDir, "nexo-story-overlay-output.jpg")
        val original = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
        original.eraseColor(Color.rgb(42, 92, 140))
        FileOutputStream(source).use { stream ->
            assertTrue(original.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        original.recycle()
        val originalSize = source.length()

        renderNexoStoryImageOverlay(source, output, "✨ A story overlay on two lines")

        assertTrue(output.isFile && output.length() > 0L)
        assertTrue(source.isFile && source.length() == originalSize)
        val header = ByteArray(3)
        output.inputStream().use { input -> assertEquals(3, input.read(header)) }
        assertTrue(NexoMediaFileRules.hasValidSignature("image/jpeg", header))
        val decoded = BitmapFactory.decodeFile(output.absolutePath)
        assertEquals(320, decoded.width)
        assertEquals(480, decoded.height)
        decoded.recycle()
        source.delete()
        output.delete()
    }
}
