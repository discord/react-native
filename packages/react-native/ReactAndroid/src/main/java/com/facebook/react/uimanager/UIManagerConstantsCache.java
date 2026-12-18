package com.facebook.react.uimanager;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.WritableNativeMap;
import com.tencent.mmkv.MMKV;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;

/**
 * Caches two separate JSON blobs in MMKV:
 *   • Full UIManager constants (under MMKV_KEY_CONSTANTS)
 *   • bubblingEventTypes map only (under MMKV_KEY_BUBBLING)
 *
 * When enabled, init(...) initializes MMKV and starts a background thread that reads both keys,
 * parses them into Maps, and countDown()s loadLatch.
 *
 * When enabled, getters block until that single background load finishes:
 *   • getCachedConstants() → Map<String,Object> or null
 *   • getCachedBubblingEventsTypes() → Map<String,Object> or null
 *   • getUIManagerConstantsAsWritableMap() → a new WritableNativeMap on every call, or null
 *
 * saveConstantsAndBubblingEventsTypes(...) synchronously serializes and writes the supplied maps.
 * It does not update the in-memory maps loaded during init(...).
 *
 * The cached blobs are dropped whenever the installed APK changes (see cacheVersionKey), because
 * view managers and their props can change with any update, even one that keeps the versionName.
 *
 * When disabled, getters return null and saves are ignored without touching MMKV or waiting on the
 * load latch.
 */
public class UIManagerConstantsCache {
    private static final String TAG = "UIManagerConstantsCache";

    // MMKV keys for two separate blobs
    private static final String MMKV_KEY_VERSION = "UIManagerConstantsCacheVersion";
    private static final String MMKV_KEY_CONSTANTS = "UIManagerModuleConstants_v1";
    private static final String MMKV_KEY_BUBBLING  = "UIManagerModuleBubbling_v1";

    private static final UIManagerConstantsCache INSTANCE = new UIManagerConstantsCache();

    /** In-memory store of the parsed Map<String,Object> (full constants). */
    private Map<String,Object> cachedConstants = null;

    /** In-memory store of the parsed Map<String,Object> (bubblingEventTypes only). */
    private Map<String,Object> cachedBubblingEventsTypes = null;

    /** Latch that background-loads both JSON blobs exactly once. */
    private final CountDownLatch loadLatch = new CountDownLatch(1);

    /** Ensures init(...) is only done once. */
    private volatile boolean initCalled = false;

    /** Allows the host application to disable all cache work for the lifetime of the process. */
    private volatile boolean cacheEnabled = false;

    private String cacheVersionKey = null;

    private UIManagerConstantsCache() {
        // private constructor
    }

    public static UIManagerConstantsCache getInstance() {
        return INSTANCE;
    }

    /**
     * Must be called once from Application before any UIManager constants are accessed. This kicks
     * off:
     *   1) MMKV.initialize(...)
     *   2) A background thread that reads two MMKV keys, parses them → Maps,
     *      and countDown()s loadLatch.
     */
    public void init(Context appContext) {
        init(appContext, true);
    }

    /**
     * Initializes the cache when enabled. The first call fixes the state for the process so a later
     * fallback init(...) call from ReactActivity cannot change the host application's decision.
     */
    public synchronized void init(Context appContext, boolean enabled) {
        if (initCalled) {
            return;
        }
        cacheEnabled = enabled;
        initCalled = true;

        if (!cacheEnabled) {
            loadLatch.countDown();
            return;
        }

        // The constants can change with any update of the app, so we keep track of the installed APK
        // and reset the cache when it changes.
        // TODO: This can be improved by us compiling the UIManager constants at compile time
        try {
            cacheVersionKey = cacheVersionKey(appContext.getPackageManager()
                    .getPackageInfo(appContext.getPackageName(), 0));
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Failed to get app package info; continuing without caching!", e);
            cacheEnabled = false;
            loadLatch.countDown();
            return;
        }

        // 1) Initialize MMKV
        MMKV.initialize(appContext.getApplicationContext());

        // 2) Background thread to load both blobs
        String finalCacheVersionKey = cacheVersionKey;
        new Thread(() -> {
            try {
                MMKV mmkv = MMKV.defaultMMKV();

                // 2a) Get the version the cache was generated with and see if its matching
                String cacheVersion = mmkv.decodeString(MMKV_KEY_VERSION, null);
                if (cacheVersion == null || !cacheVersion.equals(finalCacheVersionKey)) {
                    Log.w(TAG, "UIManagerConstantsCache version mismatch! Expected: "
                            + finalCacheVersionKey + ", found: " + cacheVersion
                            + ". Will regenerate constants and bubblingEventTypes.");

                    mmkv.removeValueForKey(MMKV_KEY_CONSTANTS);
                    mmkv.removeValueForKey(MMKV_KEY_BUBBLING);
                } else {
                    Log.v(TAG, "UIManagerConstantsCache version matches: " + finalCacheVersionKey);
                }


                // 2a) Read full-constants JSON
                String jsonConstants = mmkv.decodeString(MMKV_KEY_CONSTANTS, null);
                if (jsonConstants != null) {
                    try {
                        JSONObject rootConsts = new JSONObject(jsonConstants);
                        Map<String,Object> mapConsts = jsonToMap(rootConsts);
                        synchronized (this) {
                            cachedConstants = mapConsts;
                        }
                        Log.v(TAG, "Background-loaded full UIManager constants (size="
                                + (mapConsts == null ? 0 : mapConsts.size()) + ")");
                    } catch (JSONException je) {
                        Log.w(TAG, "Invalid JSON in MMKV (constants). Will regenerate.\n"
                                + jsonConstants, je);
                        synchronized (this) {
                            cachedConstants = null;
                        }
                    }
                } else {
                    synchronized (this) {
                        cachedConstants = null;
                    }
                    Log.v(TAG, "No UIManager constants found in MMKV.");
                }

                // 2b) Read bubblingEventTypes JSON
                String jsonBubbling = mmkv.decodeString(MMKV_KEY_BUBBLING, null);
                if (jsonBubbling != null) {
                    try {
                        JSONObject rootBub = new JSONObject(jsonBubbling);
                        Map<String,Object> mapBub = jsonToMap(rootBub);
                        synchronized (this) {
                            cachedBubblingEventsTypes = mapBub;
                        }
                        Log.v(TAG, "Background-loaded bubblingEventTypes (size="
                                + (mapBub == null ? 0 : mapBub.size()) + ")");
                    } catch (JSONException je) {
                        Log.w(TAG, "Invalid JSON in MMKV (bubblingEventTypes). Will regenerate.\n"
                                + jsonBubbling, je);
                        synchronized (this) {
                            cachedBubblingEventsTypes = null;
                        }
                    }
                } else {
                    synchronized (this) {
                        cachedBubblingEventsTypes = null;
                    }
                    Log.v(TAG, "No bubblingEventTypes found in MMKV.");
                }
            } finally {
                // Signal load completion
                loadLatch.countDown();
            }
        }, "UIManagerConstantsCache-Loader").start();
    }

    /**
     * Blocks until background-load finishes, then returns the full constants map.
     * @return parsed Map<String,Object> or null if none stored / parse failed.
     */
    public Map<String,Object> getCachedConstants() {
        if (!isCacheEnabled()) {
            return null;
        }
        try {
            loadLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.w(TAG, "getCachedConstants() interrupted while waiting.");
            return null;
        }
        synchronized (this) {
            return cachedConstants;
        }
    }

    /**
     * Blocks until background-load finishes, then returns the bubblingEventTypes map.
     * @return parsed Map<String,Object> or null if none stored / parse failed.
     */
    public Map<String,Object> getCachedBubblingEventsTypes() {
        if (!isCacheEnabled()) {
            return null;
        }
        try {
            loadLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.w(TAG, "getCachedBubblingEventsTypes() interrupted while waiting.");
            return null;
        }
        synchronized (this) {
            return cachedBubblingEventsTypes;
        }
    }

    /**
     * Blocks until the background load finishes, then returns the full constants as a new
     * WritableNativeMap.
     *
     * The map is built here rather than on the loading thread because constructing a
     * WritableNativeMap loads React Native's native library, which callers of this method
     * already require.
     *
     * A new map is built on every call because the native side consumes the map it receives, and
     * a consumed map cannot be read again. Every React instance created in the process (for
     * example after a reload) asks for the constants again.
     *
     * @return WritableNativeMap or null if no full-constants available.
     */
    public WritableNativeMap getUIManagerConstantsAsWritableMap() {
        if (!isCacheEnabled()) {
            return null;
        }
        try {
            loadLatch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Log.w(TAG, "getUIManagerConstantsAsWritableMap() interrupted while waiting.");
            return null;
        }
        synchronized (this) {
            return cachedConstants == null ? null : Arguments.makeNativeMap(cachedConstants);
        }
    }

    /** Synchronously serializes and writes freshly-built constants and bubblingEventTypes. */
    public void saveConstantsAndBubblingEventsTypes(
            final Map<String,Object> constants,
            final Map<String,Object> bubblingEventsTypes) {
        if (!isCacheEnabled()) {
            return;
        }
        if (constants == null) {
            return;
        }
        if (cacheVersionKey == null) {
            throw new IllegalStateException(
                    "UIManagerConstantsCache not initialized! Call init(...) first."
            );
        }

        try {
            // Serialize full constants
            JSONObject jsonConsts = mapToJson(constants);
            long t0 = System.currentTimeMillis();
            MMKV.defaultMMKV().encode(MMKV_KEY_CONSTANTS, jsonConsts.toString());
            long t1 = System.currentTimeMillis();
            Log.v(TAG, "Saved UIManager constants to MMKV in " + (t1 - t0) + "ms");
        } catch (JSONException e) {
            Log.e(TAG, "Failed to JSON-serialize UIManager constants; not caching.", e);
        }

        if (bubblingEventsTypes != null) {
            try {
                // Serialize bubblingEventTypes
                JSONObject jsonBub = mapToJson(bubblingEventsTypes);
                long t2 = System.currentTimeMillis();
                MMKV.defaultMMKV().encode(MMKV_KEY_BUBBLING, jsonBub.toString());
                long t3 = System.currentTimeMillis();
                Log.v(TAG, "Saved bubblingEventTypes to MMKV in " + (t3 - t2) + "ms");
            } catch (JSONException e) {
                Log.e(TAG, "Failed to JSON-serialize bubblingEventTypes; not caching.", e);
            }
        }

        MMKV.defaultMMKV().encode(MMKV_KEY_VERSION, cacheVersionKey);
    }

    /**
     * Identifies the installed APK. versionName alone is not enough: builds can share one
     * versionName (for example internal builds that use a fixed name), and an update between two
     * of them would otherwise keep constants that were generated by the previous APK.
     * lastUpdateTime changes on every install and update of the package.
     */
    static String cacheVersionKey(PackageInfo packageInfo) {
        return packageInfo.versionName + "@" + packageInfo.lastUpdateTime;
    }

    private boolean isCacheEnabled() {
        return cacheEnabled;
    }

    // ────────────────────────────────────────────────────────────────────────────────
    //   JSON ↔ Map<String,Object> Helpers (identical to before)
    // ────────────────────────────────────────────────────────────────────────────────

    private static JSONObject mapToJson(Map<String,Object> map) throws JSONException {
        JSONObject json = new JSONObject();
        for (Map.Entry<String,Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object val = entry.getValue();
            if (val == null) {
                json.put(key, JSONObject.NULL);
            } else if (val instanceof String) {
                json.put(key, (String) val);
            } else if (val instanceof Boolean) {
                json.put(key, (Boolean) val);
            } else if (val instanceof Number) {
                json.put(key, (Number) val);
            } else if (val instanceof Map) {
                //noinspection unchecked
                json.put(key, mapToJson((Map<String,Object>) val));
            } else if (val instanceof List) {
                //noinspection unchecked
                json.put(key, listToJsonArray((List<Object>) val));
            } else {
                throw new JSONException(
                        "Unsupported value type for key \"" + key + "\": " + val.getClass()
                );
            }
        }
        return json;
    }

    private static JSONArray listToJsonArray(List<Object> list) throws JSONException {
        JSONArray arr = new JSONArray();
        for (Object elem : list) {
            if (elem == null) {
                arr.put(JSONObject.NULL);
            } else if (elem instanceof String) {
                arr.put((String) elem);
            } else if (elem instanceof Boolean) {
                arr.put((Boolean) elem);
            } else if (elem instanceof Number) {
                arr.put((Number) elem);
            } else if (elem instanceof Map) {
                //noinspection unchecked
                arr.put(mapToJson((Map<String,Object>) elem));
            } else if (elem instanceof List) {
                //noinspection unchecked
                arr.put(listToJsonArray((List<Object>) elem));
            } else {
                throw new JSONException("Unsupported list element type: " + elem.getClass());
            }
        }
        return arr;
    }

    private static Map<String,Object> jsonToMap(JSONObject json) throws JSONException {
        Map<String,Object> result = new HashMap<>();
        Iterator<String> keys = json.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object raw = json.get(key);
            if (raw == JSONObject.NULL) {
                result.put(key, null);
            } else if (raw instanceof Boolean || raw instanceof Number || raw instanceof String) {
                result.put(key, raw);
            } else if (raw instanceof JSONObject) {
                result.put(key, jsonToMap((JSONObject) raw));
            } else if (raw instanceof JSONArray) {
                result.put(key, jsonArrayToList((JSONArray) raw));
            } else {
                throw new JSONException(
                        "Unsupported JSON type in UIManager constants for key \"" + key + "\": "
                                + raw.getClass()
                );
            }
        }
        return result;
    }

    private static List<Object> jsonArrayToList(JSONArray arr) throws JSONException {
        List<Object> result = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            Object raw = arr.get(i);
            if (raw == JSONObject.NULL) {
                result.add(null);
            } else if (raw instanceof Boolean || raw instanceof Number || raw instanceof String) {
                result.add(raw);
            } else if (raw instanceof JSONObject) {
                result.add(jsonToMap((JSONObject) raw));
            } else if (raw instanceof JSONArray) {
                result.add(jsonArrayToList((JSONArray) raw));
            } else {
                throw new JSONException(
                        "Unsupported JSON array element at index " + i + ": " + raw.getClass()
                );
            }
        }
        return result;
    }
}
