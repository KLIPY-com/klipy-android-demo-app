## KLIPY GIF API Android Demo Application

<p align="center">
   <img src="https://github.com/user-attachments/assets/db5e9322-f06f-4508-9ff8-9445fa2a975b" alt="Klipy iOS Demo Screenshot" width="100%">
</p>

This is a demo Android application that showcases the integration of the [Klipy API](https://klipy.com/api) for getting GIFs, Clips, and Stickers from our library. The app is a reference integration that demonstrates how to interact with our API, fetch media content, and display it in an Android application.

### Download the demo APK

[Download KLIPY-Demo-App.apk](KLIPY-Demo-App.apk).
The 2026-12-07 build uses **Klipy Android SDK 0.1.14** for API requests and
**ads-android 1.1.6** for rendering. It retains the GIF chat image update.
Application version: `1.1-ads-1.1.6-keyboard` (version code `3`). This is a
debug-signed demo using the cached feed with an empty `BuildConfig.KLIPY_API_KEY`.

The GIF picker and selectable **Klipy Test Keyboard** share a retained renderer
with the SDK's automatic navigation compatibility mode enabled. The keyboard
setup, controlled fixtures and live-creative comparison tools are debug-only;
they are absent from release builds. See [Keyboard testing](#keyboard-testing).

The integration preserves the existing installation UUID for feeds, Recents and
media actions, disables advertising-ID collection, and removes the AD_ID permission.
Normal builds consume the published JitPack artifacts; no local source substitution
or AAR override is needed.

APK SHA-256:
`ca1a1d06b0a3763c14539ddd4a1d350b7b5fe4fbc13fba8c92de7b689d960089`.

To rebuild the public download, leave the production key empty and use the normal
Maven dependency without a local AAR override:

```sh
KLIPY_API_KEY= ./gradlew :app:assembleDebug
```

Verify the APK signature, checksum, permissions and empty `BuildConfig.KLIPY_API_KEY`
before replacing the root APK. Never copy a production-placement QA APK into the
public repository. See the security verification and smoke tests below; the
remaining creative-owned tracking issue is not resolved by this download.

### Purpose
The goal of this demo is to provide developers with a simple and clear example of how to:
- Retrieve GIFs, Clips, and Stickers from the Klipy API.
- Display media content in a user-friendly UI.
- Implement basic API interactions within an Android project.

This implementation is not mandatory, but we provided it as one possible approach. Developers can use this as a starting point and modify it as needed to fit their applications.

## Table of Contents

- [Project Structure & Architecture](#project-structure--architecture)
  - [Architecture Overview](#architecture-overview)
  - [Technologies Used](#technologies-used)
- [Application Flow](#application-flow)
  - [1. Health Check - Determining Available Media Types](#1-health-check---determining-available-media-types)
  - [2. Fetching Categories & Trending Media](#2-fetching-categories--trending-media)
  - [3. Handling Media Interactions](#3-handling-media-interactions)
  - [4. Algorithm](#algorithm)
  - [5. Ads](#ads)

## Project Structure & Architecture

This demo app follows the **MVVM (Model-View-ViewModel) architecture** with the **Repository Pattern** to ensure a clean and maintainable codebase. It also adopts **ViewState** for state management and separates concerns using a **Presentation/Domain/Data** layer approach.

### **Architecture Overview**
The project is structured into three main layers:

- **Presentation Layer**: Handles UI and user interactions.
  - Built with **Jetpack Compose** for modern UI development.
  - Uses **ViewModel** to manage UI-related data.
  - Implements **ViewState** to handle UI state efficiently.

- **Domain Layer**: Business logic layer.
  - Defines repository interface and domain models
  - Ensures separation between UI and data sources.

- **Data Layer**: Manages API calls and data storage.
  - Uses **Retrofit** for network requests.
  - Implements **Repository Pattern** to manage data fetching.
  - Supports **Coroutines** for asynchronous tasks.


### **Technologies Used**
- **Jetpack Compose** – For modern UI development.
- **Retrofit** – For API communication.
- **Coroutines** – For asynchronous operations.
- **MVVM + ViewState** – For structured UI and state management.
- **Repository Pattern** – For data handling and separation of concerns.
- **Coil** - For image/GIF processing
- **ExoPlayer** - For displaying Clips

## Application Flow

The app follows a structured flow to determine available media types, fetch data, and display it in the UI. Below is the step-by-step breakdown of how the app initializes and makes API calls.

### **1. Health Check - Determining Available Media Types**
Before displaying media types in the tab selector, the app performs a health check to determine which services are operational.

#### **Health Check API Call**
- The app calls the **`healthCheck()`** method inside the **`HealthCheckService`** interface.
- This method sends a request to the `/healthCheck` endpoint.
- The response is mapped to the **`HealthCheckResponseDto`**, which contains the status of each media type.

#### **Health Check Response DTO**
The response contains the health status of **GIFs, Clips, and Stickers**, represented by `isAlive` values.

```kotlin
data class HealthCheckResponseDto(
    @SerializedName("gifs")
    val gifs: HealthCheckDataDto? = null,
    @SerializedName("clips")
    val clips: HealthCheckDataDto? = null,
    @SerializedName("stickers")
    val stickers: HealthCheckDataDto? = null,
)

data class HealthCheckDataDto(
    @SerializedName("is_alive")
    val isAlive: Boolean? = null
)
```
#### **Filtering Healthy Media Types**
- Once the response is received, the app filters out all media types where **`isAlive = false`**.
- Only the media types that are operational are displayed in the UI.
- This ensures that users only see available media services in the media type tab selector.

#### **Flow Summary**
1. **Call `healthCheck()`** → Request `/healthCheck` API.
2. **Parse Response** → Convert API response into **`HealthCheckResponseDto`**.
3. **Filter Available Media Types** → Keep only media types where **`isAlive = true`**.
4. **Update UI** → Display available media types in the tab selector.

<br>
<img src="https://github.com/user-attachments/assets/5f029f19-7488-4b11-9ac3-71353416fd1b" width="500"/>
<br>

---

### **2. Fetching Categories & Trending Media**
Once the available media types are determined through the **Health Check**, the app proceeds to fetch and display **categories** and **trending media**.

#### **Step 1: Selecting the First Available Media Type**
- After filtering out unavailable media types, the **first available media type** (GIFs, Clips, or Stickers) is automatically selected.
- The app then requests **categories** for this media type.

#### **Step 2: Fetching Categories**
- The app calls the **`getCategories()`** method inside the **`MediaService`** interface.
- Production returns `data.locale` and `data.categories` records with `category`,
  `query`, and `preview_url`. The cached demo key still returns `data` as a string
  list. `CategoriesMapper` handles these two verified formats at the response
  boundary, preserving the production query separately from its display label.
- The picker prepends its local Recent and Trending entries. Production preview
  images use `preview_url`; cached demo categories retain their legacy image URLs.
- Initial loading selects Trending and retains that query for pagination. Choosing
  a category uses its `query`, while typed search uses the entered text.

##### **API Call**
```kotlin
@GET("/categories")
suspend fun getCategories(): Response<CategoriesResponseDto>
```
<br>
<img src="https://github.com/user-attachments/assets/f7a19ca4-deef-40a1-bbc0-32aa05dc208c" width="500"/>
<br>

#### **Step 3: Fetching Trending Media**
- Once categories are displayed, the app automatically fetches **trending media** for the selected media type.
- The app calls the **`getTrending()`** method inside the **`MediaService`** interface.

##### **API Call**
```kotlin
@GET("/trending")
suspend fun getTrending(
    @Query("page") page: Int,
    @Query("per_page") perPage: Int
): Response<MediaItemResponseDto>
```

##### **Flow Summary**
1. **Call `getTrending()`** → Fetch trending media for the selected media type.
2. **Update UI** → Display trending media in the grid layout.

#### **Step 4: Handling Category Changes & Searching Media**
Every time the user selects a **different category**, the app makes the corresponding API calls to fetch media based on the selected category.

##### **API Methods in `MediaService`**
- **`getRecent()`** – Fetches recently uploaded media for the selected category.
- **`getTrending()`** – Fetches trending media for the selected category.
- **`search(query: String)`** – Searches media based on the user’s query or selected category (apart from recent and trending).

##### **Flow Summary**
1. **User selects a category** → Fetch media based on selected category.
2. **Call `getRecent()` or `getTrending()`** → Fetch recent/trending media.
3. **User enters a search query** → Call `search(query)`.
4. **Update UI** → Display fetched media items.

#### **Step 5: Handling Pagination**
- The **`MediaDataSourceImpl`** class is responsible for **handling pagination**.
- All API calls (`getTrending()`, `getRecent()`, `search()`) are managed through this class to ensure smooth scrolling and data loading.

##### **Key Responsibilities of `MediaDataSourceImpl`**
- Fetches data in **pages** instead of loading everything at once.
- Calls the appropriate API based on user selection (trending, recent, or search).
- Ensures seamless scrolling by appending new data when the user scrolls.

#### **Visual Flow**
1. **Select first available media type** → Fetch & display **categories**.
2. **Fetch & display trending media** for the selected category.
3. **User changes category** → Fetch recent/trending media for the new category.
4. **User searches media** → Fetch & display **search results**.
5. **Pagination (`MediaDataSourceImpl`)** → Handles pagination logic and state for fetching additional media data.

---

### **3. Handling Media Interactions**

Once a user interacts with a media item, various actions are triggered to notify the backend and update the UI accordingly.

#### **1. Sending Media (`triggerShare()`)**
When a user **selects a media item to send**, the app must notify the backend to ensure it appears in the **"Recent"** category.

##### **API Call**
```kotlin
suspend fun triggerShare(
    @Path("slug") slug: String,
    @Body request: TriggerViewRequestDto
): Response<Any>
```

##### **Flow Summary**
1. **User selects a media item** → Triggers media sharing.
2. **Call `triggerShare()`** → Notify backend that media was sent.
3. **Update "Recent" category** → The shared media item appears in **Recent**.

#### **2. Viewing a Media Item (`triggerView()`)**
When a user **long-clicks** a media item, a preview is shown. At this point, the app sends a request to the backend to inform it that the user **viewed** the media.

<br>
<img src="https://github.com/user-attachments/assets/b7ac4e39-7bf9-44c2-8aed-d637704c0291" width="250"/>
<br>

##### **Flow Summary**
1. **User long-clicks a media item** → Opens preview.
2. **Call `triggerView()`** from `MediaService` → Notify backend that media was viewed.

#### **3. Additional Actions**
While previewing a media item, the user can perform additional actions:

##### **"Send" (Same as Above)**
- This performs the same operation as `triggerShare()` and notifies the backend that the media was sent.

##### **"Hide from Recents" (`hideFromRecent()`)**
- This option is available **only if the media is in the "Recent" category**.
- If selected, the app notifies the backend to remove the media from the "Recent" list.

##### **Flow Summary**
1. **User selects "Hide from Recents"** → Triggers hide action.
2. **Call `hideFromRecent()`** → Remove media from **Recent** category.
3. **Update UI** → The media is removed from the **Recent** list.

##### **"Report" (`report()`)**
- If the user selects **"Report"**, a list of predefined **static reasons** is shown in the app.
- After choosing a reason, a request is sent to the backend.

##### **Flow Summary**
1. **User selects "Report"** → Displays list of report reasons.
2. **User chooses a reason** → Sends report request.
3. **Call `report()`** → Notify backend that media was reported.

#### **Visual Flow**
1. **User selects media** → `triggerShare()` → Media appears in **"Recent"**.
2. **User previews media** → `triggerView()` → Backend logs media view.
3. **User selects "Hide from Recents"** → `hideFromRecent()` → Media is removed from **Recent**.
4. **User reports media** → `report()` → Media is reported to the backend.

## Algorithm

The app uses **Jetpack Compose** to render media items in an adaptive and visually appealing layout **MasonryLayout**. The algorithm that arranges the media content follows a **masonry layout** approach, implemented in the **`MasonryMeasurementsCalculator`** class.

#### **Masonry Layout Algorithm (`MasonryMeasurementsCalculator`)**
- The algorithm organizes media items into rows, ensuring optimal spacing and visual balance.
- It determines the best-fit width for each media item based on its aspect ratio.
- Ads are positioned strategically within the grid, ensuring a smooth user experience.
- The method **`createRows()`** dynamically adjusts row sizes and handles updates when new items are added.
- The method **`precalculateSingleRow()`** ensures that images in a row align properly and scale proportionally.

This approach allows the UI to maintain a fluid and well-structured display, adapting seamlessly to different screen sizes.

## ADs

The `AdsQueryParametersInterceptor` adds rendering dimensions, locale, device and
network metadata to requests annotated with `@AdsQueryParameters`. Minimize this
data according to the backend contract; do not add identifiers for targeting.

The security update removes advertising-ID collection and its dependency, phone
state permission, cleartext traffic, and automatic HTTP request logging. It
strips these retired parameters from annotated requests, even if supplied by a
caller: `ad-ifa`, `ad-didsha1`, `ad-didmd5`, `ad-dpidsha1`, `ad-dpidmd5`,
`ad-macsha1`, `ad-macmd5`, `ad-yob`, `ad-gender`, `ad-app-version`, `ad-position`.

`customer_id` is a random UUID generated on first use and persisted in the
private `klipy_installation` preferences file. Feeds, search, Recents, share/view,
report, and hide all use this same ID. An annotated request replaces any existing
`customer_id` query values instead of appending another one. No Android ID or
advertising ID is read. The initial write must succeed before the ID is returned.

The ID survives restarts and app updates. Clearing app data or a fresh reinstall
creates a new ID; the preferences file is excluded from cloud backup and device
transfer on both legacy and Android 12+ backup configurations. Existing Recents
under the previous Android ID are not migrated or linked to the new UUID. This
client change does not delete historical backend identifiers or verify other
partner clients' data handling.

The dependency catalog targets `com.github.Cortlandd.klipy-android-sdk:klipy-ui:0.1.14`.
Its transitive core module handles all API calls; the demo adapter keeps the existing
three-tab UI and maps optional category previews without inventing destinations.
The demo's `DemoAdView` preserves the creative document during recomposition,
keyed by ad identity, and releases it on permanent removal. Both normal picker
and debug keyboard use published **ads-android 1.1.6** with
`setAutomaticNavigationEnabled(true)`; the default strict SDK policy is not the
policy selected by this demo.

The renderer validates HTTP(S), supported Play/Apple Store destinations and a
validated browser fallback from an Android `intent:` URL. It never launches a raw
app intent with creative-supplied components or extras. Other custom schemes and
unsafe destinations remain rejected. Native input, visible-host, lifecycle,
expiry and one-use controls still apply. The actual active IME may qualify
without window focus; a normal Activity still requires focus.

Automatic mode supports additional JavaScript click and first-touch popup paths.
**It has a documented fast-timer ambiguity:** a sufficiently close unrelated
script request can be indistinguishable from the intended click. This demo does
not establish universal link handling, full MRAID support, partner certification,
or completion of the 17-item checklist. It also does not prevent creatives from
sending their own tracking requests. See the
[1.1.6 compatibility contract](https://gitlab.com/kikliko/ads-android/-/blob/1.1.6/README.md).

### Keyboard testing

1. Install the debug APK and tap the **keyboard icon** on the conversation list.
2. Tap **Enable keyboard** and enable **Klipy Test Keyboard** in Android settings.
   Return, tap **Switch keyboard**, and select it. On an emulator with a hardware
   keyboard enabled, also enable Android's option to show the on-screen keyboard.
3. Choose a controlled case and tap **Test field one**. The ad now runs in an
   actual `InputMethodService` window. It remains unfocused by design; no window
   focus flag is changed to make clicks work. The small keys can enter test text.
4. Tap the yellow fixture. Controlled links open a private local result screen;
   **Open klipy.com** uses the actual browser. Return and tap again to check repeat
   opening. Try a swipe, cancelled touch and switching to the second test field.
5. For a live comparison, open a GIF grid first, return to **Keyboard test**, and
   tap **Use recent ad**. Alternatively enter its HTTPS creative URL and tap
   **Use URL**. Both the Activity preview and keyboard load that source. Tap
   **Reload ad** in the keyboard after changing the source. Reload/replay requests
   can serve a different or expired creative; matching URLs do not guarantee
   identical campaign content. Record the ad, time, WebView version and outcome.
6. Use **Switch keyboard** to select your previous keyboard when done. The app
   never enables or selects itself automatically; the device tests temporarily
   select it under the instrumentation shell identity and restore prior settings.

This is a minimal test keyboard, not Kika or a full GIF keyboard product. Typed
text and surrounding text are not read, stored or logged by the keyboard. Live
creative URLs are kept only in the debug app's private QA preferences; diagnostic
messages contain classifications rather than complete URLs. The service is
protected by Android's `BIND_INPUT_METHOD` permission; QA Activities are private.

### Sample and keyboard verification — 2026-12-07

- Published dependencies: Klipy UI/Core **0.1.14**, ads-android **1.1.6**. Gradle
  resolves the older transitive renderer to the explicit 1.1.6 dependency.
- **14 JVM tests** and **15 device methods** pass on the isolated API 37 emulator
  with WebView 149.0.7827.5. Eight new methods cover the actual unfocused IME:
  Activity control, ordinary and new-window links, JavaScript CTA, srcdoc link,
  return/repeat opening with a retained document, scroll/cancel rejection, editor
  rebinding, and native key entry with the focused field visible. Some methods
  cover several of these checks. These are controlled local fixtures.
- Debug/test/release builds pass. Debug lint reports **0 errors, 54 warnings**.
  The release manifest and DEX omit the debug QA Activities and keyboard service.
  The public debug APK has an empty production API-key override and retains the
  previous Android debug signing certificate. It installs as an in-place update.
- The manual enable/select flow was checked in Android settings. An intentional
  tap on the keyboard's `https://klipy.com/` fixture launched Chrome's first-run
  Activity; landing-page rendering was not confirmed past browser onboarding.
- The Galaxy was not connected. Physical Galaxy and actual Kika validation, live
  creative coverage, accessibility and full MRAID certification remain pending.
  The automatic-mode timer limitation in the SDK contract still applies.

### SDK dependency verification

The normal build uses the published SDK without an AAR override:

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
ANDROID_SERIAL=<test-device> ./gradlew :app:connectedDebugAndroidTest
```

For local SDK development, build the release AAR and supply its absolute path:

```sh
# From the ads-android repository:
./gradlew :ads-android:assembleRelease
# From this repository:
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug \
  :app:assembleDebugAndroidTest -PklipyAdsAar=/absolute/path/to/ads-android-release.aar
ANDROID_SERIAL=<test-emulator> ./gradlew :app:connectedDebugAndroidTest \
  -PklipyAdsAar=/absolute/path/to/ads-android-release.aar
```

For a production-placement QA build, set `KLIPY_API_KEY` in the local build
environment. The value is compiled into the APK; do not commit the key or share
that QA artifact publicly. With the variable absent or empty, the existing cached
demo feed is used. Production targeting must be tested using the production key
and actual Android rendering parameters; cached demo ads can target other devices.

The AAR override is command-local. Without it, the build requires the published
1.1.6 artifact. The direct dependency upgrades the UI SDK's older transitive renderer.
Request tests verify retired parameter removal without making network calls.
`AdMediaItemIntegrationTest` exercises the actual Compose/WebView boundary,
including render, deliberate `_self`/`_blank` taps, removal and reopening, using an offline fixture
and intercepted native launches. The SDK owns the malicious-creative suite.

Historical verification on 2026-10-16: all 3 request tests plus the existing unit test
passed; debug APK/test APK builds and release lint passed (0 errors, 43 warnings,
including the unresolved Android-ID warning). The Compose integration test passed
on API 37 / WebView 153.0.8010.36 against the local candidate AAR. The merged
release manifest has cleartext disabled and neither phone-state nor advertising-ID
permissions; the release dependency tree has no advertising-ID dependency.
The debug APK was verified with the local Android debug certificate and has
SHA-256 `a8a813a31f331fa47248a2dfec65a13b5e6aaf8cda1377dd48572335c464635c`.
This is a local QA build, not a Play upload or a test of the published artifact.

### UUID update verification — 2026-10-18

- JVM tests: 9 passed, including real Retrofit request serialization for GIF,
  Clip, and Sticker feeds/search/Recents/share/view/report/hide with one UUID.
- Samsung SM-S921U1, Android 16 / API 36, WebView 154.0.8037.106: 5 identity
  instrumentation tests and the existing Compose ad integration test passed.
  Identity tests cover recreation, reset of isolated test storage, concurrent
  first use, persistence failure, and both backup-exclusion configurations.
- The installed UUID remained unchanged through an app update and process restart
  on the Samsung. GIFs, Clips, and Stickers now load categories, Trending media,
  and ads through the normal picker opening flow, without the search workaround.
- Debug APK/test APK builds and release lint passed: 0 errors, 44 warnings.
  The Android-ID warning is gone. The first UUID uses synchronous `commit()`
  intentionally so a failed initial write cannot return a temporary identity.
- Production QA debug APK SHA-256:
  `9d201320b0a31af168a00acb9a3d9d2d50f21a436c6f42c305a380ff707ef47f`.
  Its local debug signer SHA-256 is
  `22976ddf08afb895328e44769138bb42790d7836a790a6b490b09861b9bc959c`.
- The new production-placement key returned HTTP 200 for all three media feeds
  (20 items and 2 ads each), category reads, and a Recents read with the new UUID.
  The key is supplied only through the local build environment.
- Production categories returned `data: {locale, categories: [{category, query,
  preview_url}]}` while the cached demo still returned a string list. The mapper
  now supports both observed shapes. Regression coverage verifies initial
  Trending, Recents, category queries that differ from labels, search, caching,
  empty results, and category failures without fabricating missing fields.
- A live production-search swipe/tap check did not reproduce the earlier
  touch-start InMobi pattern and recorded no external activity starts. Different
  creatives were served; the original scroll-tracking issue is not resolved by
  this UUID change. Live WebView capture is partial, not a full network audit.

### Click-through update verification — 2026-10-18

- The SDK now supports native-verified `_blank` links and matching popup click
  handlers. A popup must match the actual anchor selected by native hit testing;
  JavaScript-only popup buttons, substituted URLs and blank-window flows remain
  unsupported. A completed tap and Chromium gesture evidence are both required.
- On Samsung SM-S921U1 / Android 16 / WebView 154.0.8037.106, all 12 SDK device
  tests and all 7 demo device tests passed. The demo's owning Compose test now
  exercises `_blank` click-through across removal and reopening. All 3 SDK and
  9 demo JVM tests passed. SDK/demo builds passed; lint had 0 errors (3 SDK and
  44 demo warnings). The existing installation UUID was unchanged by the update.
- Candidate AAR SHA-256:
  `1e161ccb14f2996a2e1b48d5f02256a44e8f03febce7f4ec3bc735a821ca7376`.
  Production QA debug APK SHA-256:
  `844ada4b0b5e37af6f91b915d89b2186f1175b3eb118268b7fa9a611996c7b5b`.
  Signer remains the local Android debug certificate recorded above.
- A live banner's exact `ad-iframe=1` creative URL was compared in the demo and
  Samsung Chrome. Both intentional taps reached the identical advertiser landing
  URL; the preceding demo swipe caused no external launch. Curl returned 200
  for the creative URL. Only that sample establishes browser/WebView parity.
- **Remaining production issue:** a fresh InMobi “Golden Whiskers Slot” creative
  sent its two declared `CLICK` trackers on a swipe, receiving HTTP 204 and 200,
  and attempted a `market:` popup with `userGesture=false`. The SDK blocked the
  external launch; creative-owned tracking still happened. The production key
  was in use. The app was stopped after capture to end tracking retries. This
  fix does not resolve that creative's scroll tracking or establish billed clicks.
- The updated navigation path still needs minimum-API, accessibility and actual
  partner-keyboard verification before partner rollout. These checks used the
  local candidate before publication.

### Main-frame destination binding verification — 2026-10-18

- The rebuilt demo uses an SDK candidate that applies the native-selected link
  check to both main-frame and popup requests. A completed tap and Chromium's
  gesture flag alone are insufficient: live testing had shown an independent
  timer could reuse a non-link tap through the old main-frame path.
- The regression failed before the fix. All 12 SDK and 7 demo device tests now
  pass on Samsung SM-S921U1 / Android 16 / WebView 154.0.8037.106. The Compose ad
  test covers both `_self` and `_blank` across removal/reopening. SDK/demo builds
  and lint passed, with 0 errors and 3/44 warnings respectively.
- Live testing of the installed demo confirmed that timers armed before a real
  tap on an inert area no longer launch, whether they request main-frame or
  popup navigation. Substituted destinations, rewritten anchors, JavaScript-only
  buttons, raw intents and HTTP links stayed blocked. JavaScript navigation
  without a matching real anchor is intentionally unsupported in both paths.
- A fresh production Chumba banner opened Chrome. Controlled same-window HTTPS
  and Play Store links opened their actual Android handlers once each; swiping
  the store link launched nothing. The crash buffer was empty. Runtime probes
  were temporary; no test content or debugging bridge was added to the app.
- Candidate AAR SHA-256:
  `3f979a83fd31802570c578cf648328ccfa3a289d5295770449831acddf33c456`.
  Installed production-placement QA debug APK SHA-256:
  `b7d03ecddfd84fa0173dc5b985673b9d501705454ee2f4411b18541bbee2a238`.
  Its signer remains the local Android debug certificate recorded above.
- This fix does not address the creative-owned InMobi scroll click tracking
  recorded above. Minimum-version, accessibility and partner-keyboard validation
  remain pending. These results used the local candidate before publication.

### Published SDK verification — 2026-10-18

- JitPack serves `com.gitlab.kikliko:ads-android:1.1.4` from SDK commit
  `74bfeb22cc7de3552913698fe820fed047fc3955`. The downloaded AAR is byte-for-byte
  identical to the tested candidate above. The demo builds with the normal Maven
  dependency, without the local AAR override.
- The root public APK was rebuilt with an empty production-key override. Its
  signer matches the previous root APK; cleartext is disabled and phone-state
  and advertising-ID permissions are absent. Its checksum is recorded above.
- The public APK installed in place on the Samsung Galaxy S24 (Android 16).
  All 7 on-device instrumentation checks passed, including the Compose/WebView
  tap and removal/reopening scenario. A live smoke check confirmed that the
  default demo feed loads GIFs and categories in the conversation's media picker.
  This does not resolve the creative-owned scroll tracking described above.

### Smoke Tests

1. Use a QA device or emulator and test API account. Build against the published
   1.1.6 dependency without `-PklipyAdsAar`; use an AAR override only for local SDK work.
   Verify the APK signer with `apksigner verify --verbose --print-certs`, inspect
   package/version with `aapt dump badging`, and record `shasum -a 256` for both
   AAR and APK before installing. Use the selected device serial explicitly.
   For the root download, build with `KLIPY_API_KEY=` and confirm the production
   QA key is absent from the APK. Install it over the previous download with
   `adb -s <serial> install -r KLIPY-Demo-App.apk`; expect a successful update
   without clearing app data. Open the conversation and media picker and verify
   the default demo feed loads before replacing the public download.
2. Inspect the merged release manifest: `usesCleartextTraffic=false`; no
   `READ_PHONE_STATE` or advertising-ID permission. Confirm the release runtime
   dependency tree contains no advertising-ID collection dependency.
3. Run the request and Compose integration tests above, then the SDK's security
   suite. No production ad impressions/clicks should be used for these tests.
4. Open KLIPY conversation → media picker, first with the cached demo key and
   then with a local production-placement key. Each media tab must show Recent,
   Trending, and fetched category previews; Trending loads automatically. Select
   a category and confirm its query drives results, then test typed search,
   clearing search, switching tabs, and pagination. Test offline/failed category
   requests and empty feeds: no crash or repeated request with a blank filter.
   Verify a controlled ad fits its grid cell.
   Leave it idle: no external launch. Tap an ordinary HTTPS link, a `_blank` link,
   or a supported click-time `window.open` CTA: one launch. Swipe across the ad or
   cancel the touch: no launch. Return, close and reopen the picker, and repeat.
5. Use controlled creatives for popups, timers, nested frames, raw intents and
   invalid URLs. Idle requests, unsafe schemes, stale interactions and unsupported
   destinations must not launch. Test the fast-timer ambiguity separately from
   expiry blocking; automatic compatibility is not proof of unrelated-timer safety.
   Verify Android `intent:` links open only a valid browser fallback, and reject
   those without one. For separately authorized live testing, compare the same
   returned HTTPS creative URL/CTA in the browser, normal picker and test keyboard.
   Record idle, swipe and tap separately. A browser-only success is a remaining
   compatibility gap. Keep full creative URLs and placement keys out of public
   logs. Native launch controls do not prevent creative-owned tracking requests.
6. Run `CustomerIdIntegrationTest` and `MediaCustomerIdIntegrationTest`. On a
   disposable QA installation, open the picker, restart the app, and confirm the
   stored UUID and outgoing `customer_id` remain unchanged. Check feeds, search,
   Recents, share/view, report, and hide requests use that same ID. Clear only the
   disposable installation's data and reopen: expect a new UUID and fresh Recents.
   Verify both backup XML files exclude `klipy_installation.xml`; restore/cloud
   and device-transfer smoke tests must not restore the prior installation ID.
   With disposable QA content, verify share then Recents, hide then Recents, and
   report/view behavior against the backend. Automated tests intercept these
   operations; they do not create live reports, shares, or deletes.
7. Before distribution, verify a published 1.1.6 build without the local override,
   and repeat with a representative partner keyboard host. Do not roll back to
   the earlier unsafe click bridge if a network creative is incompatible.

Passing these tests demonstrates specific safeguards, not Google Play approval
or a completed review of backend data processing and other SDKs.
