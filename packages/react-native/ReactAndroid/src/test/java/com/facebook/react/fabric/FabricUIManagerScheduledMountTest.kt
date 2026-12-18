/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.facebook.react.fabric

import com.facebook.react.bridge.ReactTestHelper
import com.facebook.react.internal.featureflags.ReactNativeFeatureFlags
import com.facebook.react.internal.featureflags.ReactNativeFeatureFlagsDefaults
import com.facebook.react.internal.featureflags.ReactNativeFeatureFlagsForTests
import com.facebook.react.modules.core.ReactChoreographer
import com.facebook.react.uimanager.GuardedFrameCallback
import com.facebook.react.uimanager.ViewManagerRegistry
import com.facebook.testutils.fakes.FakeBatchEventDispatchedListener
import com.facebook.testutils.shadows.ShadowFabricUIManagerBinding
import com.facebook.testutils.shadows.ShadowNativeLoader
import com.facebook.testutils.shadows.ShadowPerformanceTracer
import com.facebook.testutils.shadows.ShadowSoLoader
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/**
 * Tests for the `usePullModelOnAndroid` mount path: C++ schedules a runnable per committed surface
 * through [FabricUIManager]'s `scheduleMountRunnable`, and the next frame runs it. The runnables
 * here stand in for the C++ pull and mount.
 */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows =
        [
            ShadowSoLoader::class,
            ShadowNativeLoader::class,
            ShadowPerformanceTracer::class,
            ShadowFabricUIManagerBinding::class,
        ],
)
class FabricUIManagerScheduledMountTest {

  private lateinit var underTest: FabricUIManager
  private lateinit var frameCallback: GuardedFrameCallback
  private var originalChoreographer: ReactChoreographer? = null

  @Before
  fun setup() {
    ReactNativeFeatureFlagsForTests.setUp()
    ReactNativeFeatureFlags.dangerouslyReset()
    ReactNativeFeatureFlags.override(
        object : ReactNativeFeatureFlagsDefaults() {
          override fun usePullModelOnAndroid(): Boolean = true

          // The frame callback only re-arms itself while work is pending, so a scheduled frame
          // shows that a mount is still waiting.
          override fun disableIdleMountItemFrameCallbackRearmAndroid(): Boolean = true

          override fun cxxNativeAnimatedEnabled(): Boolean = false
        },
    )
    underTest =
        FabricUIManager(
            ReactTestHelper.createTestReactApplicationContext(),
            ViewManagerRegistry(emptyList()),
            FakeBatchEventDispatchedListener(),
        )
    underTest.setBinding(FabricUIManagerBinding())
    // The test drives the frames; the mocked Choreographer only records that one is scheduled.
    originalChoreographer = ReactChoreographer.overrideInstanceForTest(mock())
    frameCallback = ReflectionHelpers.getField(underTest, "mDispatchUIFrameCallback")
    ReflectionHelpers.setField(frameCallback, "mShouldSchedule", true)
  }

  @After
  fun tearDown() {
    ReactChoreographer.overrideInstanceForTest(originalChoreographer)
    ReactNativeFeatureFlags.dangerouslyReset()
  }

  private fun scheduleMountRunnable(surfaceId: Int, runnable: Runnable) {
    val method =
        FabricUIManager::class
            .java
            .getDeclaredMethod("scheduleMountRunnable", Integer.TYPE, Runnable::class.java)
    method.isAccessible = true
    method.invoke(underTest, surfaceId, runnable)
  }

  private fun runOnBackgroundThread(block: () -> Unit) {
    var error: Throwable? = null
    val thread = Thread {
      try {
        block()
      } catch (t: Throwable) {
        error = t
      }
    }
    thread.start()
    thread.join()
    error?.let { throw it }
  }

  private fun doFrame() {
    frameCallback.doFrame(System.nanoTime())
  }

  private fun isFrameScheduled(): Boolean =
      ReflectionHelpers.getField(frameCallback, "mIsScheduled")

  @Test
  fun mountsOfTwoSurfacesCommittedBeforeTheFrame_bothRun() {
    val mounted = mutableListOf<Int>()
    runOnBackgroundThread {
      scheduleMountRunnable(11) { mounted.add(11) }
      scheduleMountRunnable(12) { mounted.add(12) }
    }

    doFrame()

    assertThat(mounted).containsExactlyInAnyOrder(11, 12)
  }

  @Test
  fun laterMountOfTheSameSurface_replacesThePendingOne() {
    // Each mount pulls the surface's latest revision, so one pull per frame is enough.
    val mounted = mutableListOf<String>()
    runOnBackgroundThread {
      scheduleMountRunnable(11) { mounted.add("first") }
      scheduleMountRunnable(11) { mounted.add("second") }
    }

    doFrame()
    doFrame()

    assertThat(mounted).containsExactly("second")
  }

  @Test
  fun mountScheduledWhileMounting_runsOnTheNextFrame() {
    val mounted = mutableListOf<String>()
    scheduleMountRunnable(11) {
      mounted.add("11")
      // A commit from the UI thread while surface 11 mounts.
      scheduleMountRunnable(11) { mounted.add("11 again") }
      scheduleMountRunnable(12) { mounted.add("12") }
    }

    doFrame()

    assertThat(mounted).containsExactly("11")
    assertThat(isFrameScheduled()).isTrue()

    doFrame()

    assertThat(mounted).containsExactlyInAnyOrder("11", "11 again", "12")
    assertThat(isFrameScheduled()).isFalse()
  }
}
