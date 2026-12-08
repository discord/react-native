/**
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 *
 * @generated SignedSource<<a213c0d575bb681a21ba961d48ad4709>>
 *
 * This file was translated from Flow by scripts/js-api/build-types/index.js.
 * Original file: packages/react-native/Libraries/Components/StatusBar/useVerticalBarEdgeIOS.js
 */

import type { StatusBarVerticalBarEdgeIOS } from "./StatusBar";
/**
 * React hook that returns the edge where the system places the vertical bar
 * that holds the status bar, such as the side rail on iPhone Duo, and updates
 * when it changes. Returns `null` when the system places no vertical bar.
 *
 * @platform ios
 */
declare function useVerticalBarEdgeIOS(): null | undefined | StatusBarVerticalBarEdgeIOS;
export default useVerticalBarEdgeIOS;
