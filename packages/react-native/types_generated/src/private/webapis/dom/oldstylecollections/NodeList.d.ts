/**
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * This source code is licensed under the MIT license found in the
 * LICENSE file in the root directory of this source tree.
 *
 * @generated SignedSource<<fef0b66523aea264f2e624aab66931d1>>
 *
 * This file was translated from Flow by scripts/js-api/build-types/index.js.
 * Original file: packages/react-native/src/private/webapis/dom/oldstylecollections/NodeList.js.flow
 */

import type { ArrayLike } from "../../utils/ArrayLikeUtils";
declare class NodeList<T> implements Iterable<T>, ArrayLike<T> {
  [index: number]: T;
  readonly length: number;
  item(index: number): T | null;
  entries(): IteratorObject<[number, T]>;
  forEach<ThisType>(callbackFn: (value: T, index: number, array: NodeList<T>) => unknown, thisArg?: ThisType): void;
  keys(): IteratorObject<number>;
  values(): IteratorObject<T>;
  [Symbol.iterator](): IteratorObject<T>;
}
export default NodeList;
export declare function createNodeList<T>(elements: ReadonlyArray<T>): NodeList<T>;
export declare var NodeList_public: typeof NodeList;
export declare type NodeList_public = typeof NodeList_public;
