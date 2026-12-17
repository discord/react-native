/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

package com.facebook.react.views.imagehelper

import com.facebook.react.modules.fresco.ImageCacheControl
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ImageSourceTest {

  @Test
  fun sourcesWithTheSameFieldsAreEqual() {
    assertThat(imageSource(isForceCached = true)).isEqualTo(imageSource(isForceCached = true))
    assertThat(imageSource(isForceCached = true).hashCode())
        .isEqualTo(imageSource(isForceCached = true).hashCode())
  }

  // Discord: ReactImageView.setSource keeps its sources when the new ones are equal, and
  // MultiSourceHelper picks a force-cached source differently.
  @Test
  fun sourcesThatOnlyDifferInIsForceCachedAreNotEqual() {
    assertThat(imageSource(isForceCached = true)).isNotEqualTo(imageSource(isForceCached = false))
  }

  private fun imageSource(isForceCached: Boolean): ImageSource =
      ImageSource(
          RuntimeEnvironment.getApplication(),
          "https://example.com/image.png",
          10.0,
          20.0,
          ImageCacheControl.DEFAULT,
          isForceCached,
      )
}
