/**
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 *
 * @flow strict-local
 * @format
 */

import type {HostComponent} from '../../src/private/types/HostComponent';
import type {ProcessedColorValue} from '../StyleSheet/processColor';
import type {GestureResponderEvent} from '../Types/CoreEventTypes';
import type {TextProps} from './TextProps';

import {enablePreparedTextLayout} from '../../src/private/featureflags/ReactNativeFeatureFlags';
import {createViewConfig} from '../NativeComponent/ViewConfig';
import UIManager from '../ReactNative/UIManager';
import createReactNativeComponentClass from '../Renderer/shims/createReactNativeComponentClass';
import processColor from '../StyleSheet/processColor';

export type NativeTextProps = Readonly<{
  ...TextProps,
  isHighlighted?: ?boolean,
  selectionColor?: ?ProcessedColorValue,
  onClick?: ?(event: GestureResponderEvent) => unknown,
  // This is only needed for platforms that optimize text hit testing, e.g.,
  // react-native-windows. It can be used to only hit test virtual text spans
  // that have pressable events attached to them.
  isPressable?: ?boolean,
}>;

// Discord: unlike `style.textStrokeColor`, a top-level `textStrokeColor` gets
// no processColor from the style attributes, so a color string reached native
// as is, and native couldn't parse it. Callers that pass it already processed
// (an int) keep working: processColor would misread an int that was already
// processed, so only process strings.
const textStrokeColorAttribute = {
  process: (color: unknown): unknown =>
    typeof color === 'string' ? processColor(color) : color,
};

const textViewConfig = {
  validAttributes: {
    isHighlighted: true,
    isPressable: true,
    numberOfLines: true,
    ellipsizeMode: true,
    allowFontScaling: true,
    dynamicTypeRamp: true,
    maxFontSizeMultiplier: true,
    disabled: true,
    selectable: true,
    selectionColor: true,
    adjustsFontSizeToFit: true,
    minimumFontScale: true,
    textBreakStrategy: true,
    onTextLayout: true,
    dataDetectorType: true,
    android_hyphenationFrequency: true,
    lineBreak: true,
    wordBreak: true,
    lineBreakStrategyIOS: true,
    gradientColors: true,
    gradientAngle: true,
    gradientLength: true,
    gradientMode: true,
    textStrokeWidth: true,
    textStrokeColor: textStrokeColorAttribute,
  },
  directEventTypes: {
    topTextLayout: {
      registrationName: 'onTextLayout',
    },
  },
  uiViewClassName: 'RCTText',
} as const;

const virtualTextViewConfig = {
  validAttributes: {
    isHighlighted: true,
    isPressable: true,
    maxFontSizeMultiplier: true,
    gradientColors: true,
    gradientAngle: true,
    gradientLength: true,
    gradientMode: true,
    textStrokeWidth: true,
    textStrokeColor: textStrokeColorAttribute,
  },
  uiViewClassName: 'RCTVirtualText',
} as const;

/**
 * `NativeText` is an internal React Native host component, and is exported to
 * provide lower-level access for libraries.
 *
 * @warning `<unstable_NativeText>` provides no semver guarantees and is not
 *   intended to be used in app code. Please use
 *   [`<Text>`](https://reactnative.dev/docs/text) instead.
 */
// Additional note: Our long term plan is to reduce the overhead of the <Text>
// and <View> wrappers so that we no longer have any reason to export these APIs.
export const NativeText: HostComponent<NativeTextProps> =
  createReactNativeComponentClass(
    'RCTText',
    () => createViewConfig(textViewConfig),
    // $FlowFixMe[unclear-type]
  ) as any;

export const NativeVirtualText: HostComponent<NativeTextProps> =
  global.RN$Bridgeless !== true &&
  !UIManager.hasViewManagerConfig('RCTVirtualText')
    ? NativeText
    : (createReactNativeComponentClass(
        'RCTVirtualText',
        () => createViewConfig(virtualTextViewConfig),
        // $FlowFixMe[unclear-type]
      ) as any);

export const NativeSelectableText: HostComponent<NativeTextProps> =
  enablePreparedTextLayout()
    ? (createReactNativeComponentClass(
        'RCTSelectableText',
        () =>
          createViewConfig({
            ...textViewConfig,
            uiViewClassName: 'RCTSelectableText',
          }),
        // $FlowFixMe[unclear-type]
      ) as any)
    : NativeText;
