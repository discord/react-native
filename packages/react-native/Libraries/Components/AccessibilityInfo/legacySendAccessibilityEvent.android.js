/**
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 *
 * @flow strict-local
 * @format
 */

import UIManager from '../../ReactNative/UIManager';
import nullthrows from 'nullthrows';

// Discord: the android.view.accessibility.AccessibilityEvent values that
// `UIManager.getConstants().AccessibilityEventTypes` holds, hardcoded like in
// BridgelessUIManager's sendAccessibilityEvent. When view configs load on
// demand (`RN$discordUiManagerOptimization` 2), getConstants() builds the
// constants of every view manager the first time it's called.
const AccessibilityEventTypes = {
  typeViewFocused: 0x00000008,
  typeViewClicked: 0x00000001,
};

/**
 * This is a function exposed to the React Renderer that can be used by the
 * pre-Fabric renderer to emit accessibility events to pre-Fabric nodes.
 */
function legacySendAccessibilityEvent(
  reactTag: number,
  eventType: string,
): void {
  if (eventType === 'focus') {
    nullthrows(UIManager.sendAccessibilityEvent)(
      reactTag,
      AccessibilityEventTypes.typeViewFocused,
    );
  }
  if (eventType === 'click') {
    nullthrows(UIManager.sendAccessibilityEvent)(
      reactTag,
      AccessibilityEventTypes.typeViewClicked,
    );
  }
}

export default legacySendAccessibilityEvent;
