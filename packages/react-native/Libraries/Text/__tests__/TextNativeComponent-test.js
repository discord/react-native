/**
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 *
 * @flow strict-local
 * @format
 */

'use strict';

describe('TextNativeComponent textStrokeColor', () => {
  const originalBridgeless = global.RN$Bridgeless;

  afterEach(() => {
    // $FlowExpectedError[cannot-write]
    global.RN$Bridgeless = originalBridgeless;
  });

  function getTextStrokeColorProcessors(): Array<(color: unknown) => unknown> {
    let processors: Array<(color: unknown) => unknown> = [];
    jest.isolateModules(() => {
      // Bridgeless registers RCTVirtualText with its own view config.
      // $FlowExpectedError[cannot-write]
      global.RN$Bridgeless = true;
      require('../TextNativeComponent');
      const {
        ReactNativeViewConfigRegistry,
      } = require('react-native/react-private-interface');
      processors = ['RCTText', 'RCTVirtualText'].map(name => {
        const attribute: $FlowFixMe =
          ReactNativeViewConfigRegistry.get(name).validAttributes
            .textStrokeColor;
        expect(typeof attribute?.process).toBe('function');
        return attribute.process;
      });
    });
    return processors;
  }

  it('processes a color string passed as a top-level prop', () => {
    const processColor = require('../../StyleSheet/processColor').default;
    for (const process of getTextStrokeColorProcessors()) {
      expect(process('#ff0000')).toBe(processColor('#ff0000'));
      expect(process('rgba(0, 0, 255, 0.5)')).toBe(
        processColor('rgba(0, 0, 255, 0.5)'),
      );
    }
  });

  it('passes an already processed color through unchanged', () => {
    const processColor = require('../../StyleSheet/processColor').default;
    const processed = processColor('#ff0000');
    for (const process of getTextStrokeColorProcessors()) {
      expect(process(processed)).toBe(processed);
      expect(process(null)).toBe(null);
      expect(process(undefined)).toBe(undefined);
    }
  });
});
