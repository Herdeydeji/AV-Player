package com.example

import android.app.Activity
import android.content.Context
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.example.ui.video.BrightnessMode
import com.example.ui.video.VideoBrightnessController
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Audity", appName)
  }

  @Test
  fun `test 1 - system brightness restored to system default override none`() {
    val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume().get()
    activity.window.attributes = activity.window.attributes.apply {
      screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }

    val controller = VideoBrightnessController()
    controller.attach(activity)

    assertEquals(BrightnessMode.SYSTEM, controller.state.previousBrightnessMode)
    assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, controller.state.previousBrightnessValue)

    // User adjusts video brightness to 30%
    controller.setVideoBrightness(activity, 0.30f)
    assertEquals(0.30f, controller.state.currentVideoBrightness, 0.001f)
    assertEquals(0.30f, activity.window.attributes.screenBrightness, 0.001f)
    assertTrue(controller.state.isVideoBrightnessActive)

    // Close video -> restore
    controller.detach(activity)
    assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, activity.window.attributes.screenBrightness, 0.001f)
    assertFalse(controller.state.isVideoBrightnessActive)
  }

  @Test
  fun `test 2 - custom window brightness restored to exact previous value`() {
    val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume().get()
    activity.window.attributes = activity.window.attributes.apply {
      screenBrightness = 0.30f
    }

    val controller = VideoBrightnessController()
    controller.attach(activity)

    assertEquals(BrightnessMode.WINDOW_OVERRIDE, controller.state.previousBrightnessMode)
    assertEquals(0.30f, controller.state.previousBrightnessValue, 0.001f)

    // User adjusts video brightness to 80%
    controller.setVideoBrightness(activity, 0.80f)
    assertEquals(0.80f, activity.window.attributes.screenBrightness, 0.001f)

    // Close video -> restore
    controller.detach(activity)
    assertEquals(0.30f, activity.window.attributes.screenBrightness, 0.001f)
  }

  @Test
  fun `test 3 - orientation change does not overwrite captured previous brightness`() {
    val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume().get()
    activity.window.attributes = activity.window.attributes.apply {
      screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }

    val controller = VideoBrightnessController()
    controller.attach(activity)

    // User sets brightness to 40%
    controller.setVideoBrightness(activity, 0.40f)

    // Orientation change triggers attach again
    controller.attach(activity)

    // Previous mode and value should NOT have become 40%
    assertEquals(BrightnessMode.SYSTEM, controller.state.previousBrightnessMode)
    assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, controller.state.previousBrightnessValue)
    assertEquals(0.40f, activity.window.attributes.screenBrightness, 0.001f)

    // Exiting video restores to system mode
    controller.detach(activity)
    assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, activity.window.attributes.screenBrightness, 0.001f)
  }

  @Test
  fun `test 4 - brightness clamping prevents negative or excessive values`() {
    val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume().get()
    val controller = VideoBrightnessController()
    controller.attach(activity)

    controller.setVideoBrightness(activity, -0.5f)
    assertEquals(VideoBrightnessController.MIN_BRIGHTNESS, controller.state.currentVideoBrightness, 0.001f)
    assertEquals(VideoBrightnessController.MIN_BRIGHTNESS, activity.window.attributes.screenBrightness, 0.001f)

    controller.setVideoBrightness(activity, 1.5f)
    assertEquals(VideoBrightnessController.MAX_BRIGHTNESS, controller.state.currentVideoBrightness, 0.001f)
    assertEquals(VideoBrightnessController.MAX_BRIGHTNESS, activity.window.attributes.screenBrightness, 0.001f)

    controller.detach(activity)
  }

  @Test
  fun `test 5 - idempotent restoration does not crash or corrupt state on repeated calls`() {
    val activity = Robolectric.buildActivity(Activity::class.java).create().start().resume().get()
    val controller = VideoBrightnessController()
    controller.attach(activity)
    controller.setVideoBrightness(activity, 0.65f)

    controller.restore(activity)
    controller.restore(activity)
    controller.detach(activity)

    assertEquals(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE, activity.window.attributes.screenBrightness, 0.001f)
    assertFalse(controller.state.isVideoBrightnessActive)
  }
}
