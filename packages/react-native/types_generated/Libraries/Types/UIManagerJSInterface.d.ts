/**
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 *
 * @generated SignedSource<<3ec3fcc41d96c141cc52d9821dbc77e6>>
 *
 * This file was translated from Flow by scripts/js-api/build-types/index.js.
 * Original file: packages/react-native/Libraries/Types/UIManagerJSInterface.js
 */

import type { Spec, ViewManagerConfig } from "../ReactNative/NativeUIManager";
export interface UIManagerJSInterface extends Spec {
  readonly getViewManagerConfig: (viewManagerName: string) => ViewManagerConfig;
  readonly hasViewManagerConfig: (viewManagerName: string) => boolean;
}
