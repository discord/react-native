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

const mockSendAccessibilityEvent = jest.fn();
const mockGetConstants = jest.fn();

jest.mock('../../../ReactNative/UIManager', () => ({
  __esModule: true,
  default: {
    getConstants: mockGetConstants,
    sendAccessibilityEvent: mockSendAccessibilityEvent,
  },
}));

const legacySendAccessibilityEvent =
  // $FlowFixMe[missing-platform-support]
  require('../legacySendAccessibilityEvent.android').default;

describe('legacySendAccessibilityEvent on Android', () => {
  beforeEach(() => {
    mockSendAccessibilityEvent.mockClear();
    mockGetConstants.mockClear();
  });

  it('sends TYPE_VIEW_FOCUSED for focus without reading the constants', () => {
    legacySendAccessibilityEvent(42, 'focus');

    expect(mockSendAccessibilityEvent).toHaveBeenCalledTimes(1);
    expect(mockSendAccessibilityEvent).toHaveBeenCalledWith(42, 0x00000008);
    expect(mockGetConstants).not.toHaveBeenCalled();
  });

  it('sends TYPE_VIEW_CLICKED for click without reading the constants', () => {
    legacySendAccessibilityEvent(42, 'click');

    expect(mockSendAccessibilityEvent).toHaveBeenCalledTimes(1);
    expect(mockSendAccessibilityEvent).toHaveBeenCalledWith(42, 0x00000001);
    expect(mockGetConstants).not.toHaveBeenCalled();
  });

  it('ignores other event types', () => {
    legacySendAccessibilityEvent(42, 'viewHoverEnter');

    expect(mockSendAccessibilityEvent).not.toHaveBeenCalled();
  });
});
