/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 */

@file:Suppress("DEPRECATION") // We want to use ReactFeatureFlags here specifically

package com.facebook.react.internal.featureflags

/**
 * This class initializes default values for ReactNativeFeatureFlags when the New architecture is
 * enabled. This class is meant to be overrode only by internal apps migrating to the new
 * architecture.
 *
 * NOTE: Be aware that as a side effect this class also modifies static fields in {@link
 * com.facebook.react.config.ReactFeatureFlags} when newArchitectureEnabled is true.
 *
 * When the new architecture is enabled, we want to set the default values of the flags for Fabric,
 * TurboModules and Bridgeless as enabled by default.
 */
public open class ReactNativeNewArchitectureFeatureFlagsDefaults() :
    ReactNativeFeatureFlagsDefaults() {

  override fun useNativeViewConfigsInBridgelessMode(): Boolean = true

  override fun useTurboModuleInterop(): Boolean = true

  /**
   * Discord: Reanimated's layout-animation proxy reads `enableMountingCoordinatorPullModelAndroid`
   * to learn whether every mount transaction is pulled on the UI thread. Derive it from the fork's
   * `usePullModelOnAndroid`, which the app sets per mountingModeExperiment arm, so RN and Reanimated
   * agree in every arm. When both are on, the fork's pull path still takes precedence in
   * `FabricUIManagerBinding::schedulerShouldRenderTransactions`; the upstream flag then only enables
   * the pull-model preallocation cleanup in `FabricMountingManager` (#58890). An app override of
   * this method wins over the derivation.
   */
  override fun enableMountingCoordinatorPullModelAndroid(): Boolean = usePullModelOnAndroid()
}
