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

let mockDefaultEventTypes: {[string]: unknown} = {};

jest.mock('../UIManager', () => ({
  __esModule: true,
  default: {
    getConstants: () => ({ViewManagerNames: []}),
    getDefaultEventTypes: () => mockDefaultEventTypes,
    getViewManagerConfig: name =>
      name === 'TestView'
        ? {
            NativeProps: {fontVariationSettings: 'String'},
            bubblingEventTypes: {},
            directEventTypes: {},
          }
        : null,
  },
}));

const {
  fontVariationSettingsAttribute,
} = require('../../Components/View/ReactNativeStyleAttributes');
const getNativeComponentAttributes =
  require('../getNativeComponentAttributes').default;

describe('getNativeComponentAttributes', () => {
  beforeEach(() => {
    mockDefaultEventTypes = {};
  });

  it('processes object font variation settings from native view configs', () => {
    const viewConfig = getNativeComponentAttributes('TestView');

    expect(viewConfig.validAttributes.fontVariationSettings).toEqual(
      fontVariationSettingsAttribute,
    );
    expect(
      viewConfig.validAttributes.fontVariationSettings.process({
        wght: 552.5,
        opsz: 17.25,
      }),
    ).toBe("'opsz' 17.25, 'wght' 552.5");
  });

  it('merges event types that shadow Object prototype properties', () => {
    const hasOwnPropertyEvent = {registrationName: 'onHasOwnProperty'};
    mockDefaultEventTypes = {hasOwnProperty: hasOwnPropertyEvent};

    const viewConfig = getNativeComponentAttributes('TestView');

    expect(viewConfig.hasOwnProperty).toBe(hasOwnPropertyEvent);
  });
});

describe('getNativeComponentAttributes with view configs loaded on demand', () => {
  const originalBridgeless = global.RN$Bridgeless;
  const originalOptimization = global.RN$discordUiManagerOptimization;

  afterEach(() => {
    global.RN$Bridgeless = originalBridgeless;
    global.RN$discordUiManagerOptimization = originalOptimization;
    mockDefaultEventTypes = {};
  });

  function loadInOnDemandMode() {
    global.RN$Bridgeless = true;
    global.RN$discordUiManagerOptimization = 2;
    let getAttributes;
    let uiManager;
    jest.isolateModules(() => {
      getAttributes = require('../getNativeComponentAttributes').default;
      uiManager = require('../UIManager').default;
    });
    return {getAttributes, uiManager};
  }

  it('returns the view config with the default event types attached', () => {
    const topPressEvent = {
      phasedRegistrationNames: {bubbled: 'onPress', captured: 'onPressCapture'},
    };
    mockDefaultEventTypes = {bubblingEventTypes: {topPress: topPressEvent}};
    const {getAttributes, uiManager} = loadInOnDemandMode();
    const getConstants = jest.spyOn(uiManager, 'getConstants');

    const viewConfig = getAttributes('TestView');

    expect(viewConfig).not.toBeNull();
    expect(viewConfig).toBeDefined();
    expect(viewConfig.validAttributes.fontVariationSettings).toEqual(
      fontVariationSettingsAttribute,
    );
    expect(viewConfig.bubblingEventTypes.topPress).toBe(topPressEvent);
    // On demand, the full constants are never built.
    expect(getConstants).not.toHaveBeenCalled();
  });

  it('returns null when the view manager has no config', () => {
    const {getAttributes} = loadInOnDemandMode();

    expect(getAttributes('MissingView')).toBeNull();
  });
});
