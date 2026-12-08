
Presentation video link (10 minutes)
https://youtu.be/FafJZcS5ZI8

App demo video link (show the app running)
https://youtu.be/KioFgjrOvnM


In the initial proposal, an on-device LLM architecture (e.g., Llama or Gemini Nano) was planned to support offline functionality and improved privacy.

However, during implementation, a hybrid approach using the Google Gemini API was selected instead. This decision was made due to the limitations of running on-device models within the available development time and environment.

The current system sends signed-in searches to AWS for Gemini processing and provides local responses when the AI service is unavailable.
# DentalEasy: Project Objectives and Technical Approach
Integration mode: Hybrid

The Android app requests AI-generated dental explanations through AWS API Gateway and uses local fallback responses when the AI service is unavailable.
## Primary Purpose

The main goal of DentalEasy is to simplify dental communication. Clinical terms and post-operative instructions can often be difficult for patients to understand. This app translates professional dental terminology into plain English to help improve patient understanding and reduce anxiety.

## Technical Scope

This project was developed using Java to provide a stable and reliable Android environment. I used Java’s object-oriented structure to organise the code clearly and make it easier to manage user input and application logic, especially when handling health-related information.

## Architecture (MVVM)

The app follows a basic MVVM (Model-View-ViewModel) structure.

- The UI (Activities) is separated from the logic (ViewModel)
- This prevents the code from becoming difficult to maintain
- ViewModel helps preserve data during configuration changes such as screen rotation

This structure also makes the app easier to extend in the future.

## LLM Integration (Gemini)

DentalEasy uses Gemini through its AWS Lambda backend.

For signed-in AI searches, Lambda sends the search text to Gemini, which generates a simplified explanation in plain language. The response is then displayed in the app.

The app uses a hybrid approach:
- Online: Gemini API generates dynamic responses
- Offline / fallback: The app provides local explanations if the API is unavailable

This approach improves flexibility compared to fixed logic-based responses and helps provide more natural explanations to the user.
<img width="426" height="696" alt="image" src="https://github.com/user-attachments/assets/8c133ecc-6030-4483-b47f-60925ce3c244" />

## AWS Serverless Architecture

```mermaid
flowchart LR
    Android["DentalEasy Android"] <-->|"Authorization code + PKCE"| Cognito["Amazon Cognito managed login"]
    Android -->|"HTTPS POST with bearer access token"| Gateway["API Gateway HTTP API · DentalEasyJWT"]
    Cognito -.->|"Issuer + signing keys"| Gateway
    Gateway --> Lambda["dentaleasy-ai-function"]
    Lambda -->|"GetSecretValue"| Secrets["Secrets Manager · dentaleasy/gemini"]
    Lambda --> Gemini["Google Gemini API"]
    Android --> Local["Local explanations and cache"]
```

The existing stack runs in Melbourne (`ap-southeast-4`). Lambda uses its IAM role to retrieve the Gemini key from Secrets Manager. The Android app stores OAuth state with Android Keystore-backed AES-GCM in app-private storage excluded from backups. AppAuth uses the system browser, state validation, and S256 PKCE. Local features are available while signed out. A 401 triggers one refresh and retry if possible. A 403, 429, server error, or invalid answer uses the existing fallback.

Android posts a JSON object with a `question` field and reads the `answer` field from the response. A fresh successful request is labelled **Source: Gemini**. Signed-out searches use local dental information directly, including for terms previously cached from Gemini. A signed-in search can use an in-memory result, so restart the app process before verifying a fresh request.

### Build and configure

1. Open the project with JDK 17 and Android SDK 36.1. Run `gradlew.bat :app:assembleDebug :app:testDebugUnitTest` on Windows.
2. In **Amazon Cognito → User pools → ap-southeast-4_FcUjRAZy4 → App clients → 2b9nfgd84v2456vu4nai12ppcc → Login pages**, confirm a public client, authorization code grant, `openid`, and `dentaleasy://callback` under both **Allowed callback URLs** and **Allowed sign-out URLs**. Confirm the domain under **Branding → Domain**. Public discovery reports `https://ap-southeast-4fcujrazy4.auth.ap-southeast-4.amazoncognito.com`.
3. In **API Gateway → HTTP API 2k6gzgatqg → Authorization**, check that `DentalEasyJWT` uses `$request.header.Authorization`, issuer `https://cognito-idp.ap-southeast-4.amazonaws.com/ap-southeast-4_FcUjRAZy4`, and audience `2b9nfgd84v2456vu4nai12ppcc`. Under **Routes**, check the authorization attached to `POST /dentaleasy-ai-function` and any required scope, then confirm the deployment under **Stages**. Check whether `default` is a named stage or part of the route under the special `$default` stage. The tested public URL includes `/default/`.
4. The app requests `openid` and sends the Cognito access token. API Gateway checks `client_id` against the audience when `aud` is absent. If the route already requires a custom scope, allow it on the existing Cognito app client and add its full name to `SCOPES` in `CognitoSession.java`. A route scope such as `openid` can distinguish Cognito access tokens from ID tokens using the built-in authorizer. Review and deploy any scope change through the existing stage. [AWS HTTP API JWT authorizers](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-jwt-authorizer.html)
5. In the app, tap **Sign in for AI explanations**, use the confirmed Cognito test user, and search for `Gingivitis`. Check that the result source is **Gemini**. Sign out and verify that a new search uses local dental information.

Signing out clears the app session immediately, requests refresh-token revocation, and opens Cognito sign-out in the browser. Browser sign-out requires the registered sign-out URL. API Gateway can still accept a previously issued JWT until it expires.

### Verification

| Check | Result |
| --- | --- |
| Android build | Debug and instrumentation APKs built successfully. One unit test passed. |
| Pixel_9 | The debug APK installed and DentalEasy launched. The existing Android instrumentation smoke test passed. |
| Signed-out search | Searching for `Gingivitis` on Pixel_9 displayed **Source: Local**. |
| Cognito browser handoff | Tapping **Sign in for AI explanations** opened Chrome. Cancelling returned to DentalEasy in the signed-out state. |
| API Gateway authorization | A fresh POST with no bearer token returned HTTP 401. The earlier API-level test with a valid token returned HTTP 200. |
| Cognito sign-out endpoint | After registering `dentaleasy://callback` in the existing app client, a public logout request returned HTTP 302 directly to the Android callback. |
| Cognito sign-in | Pixel_9 displayed **Sign out** after login. The encrypted session survived a full app restart. |
| Authenticated search | A fresh `Gingivitis` search after restarting the app displayed **Source: Gemini**. Only a successful response from the configured API Gateway endpoint can produce this label on a fresh search. |
| Live token refresh | A temporary Android instrumentation check marked the current token as rejected to exercise the refresh path. Cognito returned a replacement token, the app persisted it, and a subsequent signed-in AI request succeeded. |
| End-to-end sign-out | Cognito returned through the AppAuth callback without the previous HTTP 400. DentalEasy returned to **Sign in**. Repeating `Gingivitis` displayed **Source: Local**. |

The authenticated Android checks exercised the deployed API Gateway endpoint used by the Lambda integration. The local AWS CLI identity was denied access to API Gateway integration metadata and CloudWatch Lambda logs, so these checks were verified from the Android client rather than by correlating a Lambda invocation log.

On Pixel_9, Chrome loaded the Cognito recovery page with HTTP 200 while the host-rendered emulator drew a blank viewport. Restarting the same AVD with `emulator -avd Pixel_9 -no-snapshot -gpu swiftshader` and dismissing the Android System UI **Wait** dialog restored the visible reset form.

Earlier checks resolved only the AppAuth activity for `dentaleasy://callback`, found the API Gateway host in the debug APK, and found neither the old Gemini key identifier nor the direct Gemini hostname in that APK. Public Cognito checks confirmed the issuer, managed login endpoints, S256 support, and an OAuth login redirect for the Android client. The token endpoint returned `invalid_grant` for an invalid authorization code.

To verify the live flow, sign in with an existing confirmed Cognito test user, restart DentalEasy to clear its in-memory cache, then search for `Gingivitis` and confirm **Source: Gemini**. Search a different term after the access token enters its one-minute refresh window to exercise refresh. Finally, sign out and search `Gingivitis` again to confirm **Source: Local**. If the browser shows a sign-out error, check the allowed sign-out URLs on the Cognito app client.

## Privacy and Data Handling

Signed-in AI searches send the search text to AWS and Google Gemini.

- Avoid putting personal or health details in search text.
- Saved search history and tooth information stay on the device.
- The Gemini key is stored in AWS Secrets Manager and is available to Lambda.

The app is designed for educational purposes only and does not provide medical diagnosis or treatment advice.

## UI/UX Design

The user interface is built using XML layouts and Material Design components such as CardView.

- Clean and simple layout for readability
- Easy navigation between features (search, category, history)
- Information grouped into sections to reduce cognitive load

The aim was to create a simple and trustworthy interface suitable for a healthcare-related app.
<img width="354" height="795" alt="image" src="https://github.com/user-attachments/assets/7f2bf5ea-b6a6-4759-8c7a-40def0fc6deb" />
<img width="392" height="800" alt="image" src="https://github.com/user-attachments/assets/70c980d2-88c2-45ec-925f-1bbedf8054c4" />
<img width="420" height="484" alt="image" src="https://github.com/user-attachments/assets/f898bc61-c145-4c54-9dad-335d54dbb8c4" />
<img width="509" height="913" alt="image" src="https://github.com/user-attachments/assets/e182453a-0e05-4f46-b498-a4c39b870a8a" />

<img width="417" height="695" alt="image" src="https://github.com/user-attachments/assets/9c9232fb-3980-4c6c-baf6-ca53eea9bf86" />


## History Sharing Feature

The History screen includes a Share button for each saved item. This allows users to share dental explanations or tooth information using Android’s native sharing system (`Intent.ACTION_SEND`). Each shared message includes the history item title, explanation, and “Shared from DentalEasy App”.

## Development Environment

- Android Studio (latest stable version)
- Java (JDK 17)
- Gradle build system
- Target SDK: 36 (Android 16)

Git was used to track development progress and manage version control.
![Uploading image.png…]()


## Safety Handling

Before requesting an AI explanation, the app checks for urgent dental keywords such as severe pain, bleeding, swelling, trauma, fever, infection, or abscess.

If any of these keywords are detected, the app does not send the request to Gemini. Instead, it displays a safety message advising the user to contact a dentist or emergency health service.

This ensures the app remains appropriate for dental literacy use and avoids providing unsafe or misleading advice.

## Android 16 Back Navigation Compatibility

DentalEasy supports modern Android back navigation behaviour.

The app enables `android:enableOnBackInvokedCallback="true"` in the AndroidManifest and uses `OnBackPressedDispatcher` with `OnBackPressedCallback` for secondary screens.

This ensures compatibility with newer Android navigation systems, including predictive back gestures, while maintaining consistent behaviour across all screens.

## Future Improvements

- Improve AI response quality through better prompt design
- Expand the local knowledge base for improved offline support
- Improve accessibility features such as font scaling and contrast

## Technical Improvements 

- **Repository-style separation**: The `DentalViewModel` is now cleanly separated from data concerns. It coordinates UI state and business logic, while `GeminiAIProvider` handles AI/network communication and JSON parsing, and `LocalDentalDataSource` manages fallback knowledge.
- **Search cache**. Successful AI results are cached in memory and reused for repeat searches while signed in.
- **Network pre-check**: By checking the device's network state before calling the DentalEasy API, offline users receive immediate local fallback results instead of waiting for long connection timeouts.
- **Result status handling**: The app clearly distinguishes the source of the explanation (`AI_SUCCESS`, `CACHE_HIT`, `LOCAL_FALLBACK`, `OFFLINE_FALLBACK`, `API_ERROR_FALLBACK`, `SAFETY_REFUSAL`). This allows the UI to show informative feedback (e.g., Toast messages) so users understand exactly why they might be seeing local information instead of an AI response.
