
Presentation video link (10 minutes)
https://youtu.be/FafJZcS5ZI8

App demo video link (show the app running)
https://youtu.be/KioFgjrOvnM


In the initial proposal, an on-device LLM architecture (e.g., Llama or Gemini Nano) was planned to support offline functionality and improved privacy.

However, during implementation, a hybrid approach using the Google Gemini API was selected instead. This decision was made due to the limitations of running on-device models within the available development time and environment.

The current system sends user input to the Gemini API for processing and provides fallback local responses when the API is unavailable. Therefore, the application is not fully offline, and some data may leave the device during AI processing.
# DentalEasy: Project Objectives and Technical Approach
Integration mode: Hybrid

The Android app sends user input to the Google Gemini API for AI-generated dental explanations. If the API is unavailable, the app uses local fallback responses. The AI feature is not fully offline because Gemini API requires a network connection.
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

This app integrates a Generative AI feature using the Google Gemini API.

When a user searches for a dental term, the input may be sent to the Gemini API, which generates a simplified explanation in plain language. The response is then displayed in the app.

The app uses a hybrid approach:
- Online: Gemini API generates dynamic responses
- Offline / fallback: The app provides local explanations if the API is unavailable

This approach improves flexibility compared to fixed logic-based responses and helps provide more natural explanations to the user.
<img width="426" height="696" alt="image" src="https://github.com/user-attachments/assets/8c133ecc-6030-4483-b47f-60925ce3c244" />

## Privacy and Data Handling

This app uses the Google Gemini API for AI-generated explanations.

- User search input may be sent to Google's servers for processing
- No personal data is stored permanently within the app
- The API key is stored locally in `local.properties` and is not included in the repository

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

Before sending user input to the Gemini API, the app checks for urgent dental keywords such as severe pain, bleeding, swelling, trauma, fever, infection, or abscess.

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
- **LruCache optimization**: Repeated searches for the same dental term are served instantly from memory via `LruCache`, reducing network costs and dramatically improving response speed.
- **Network pre-check**: By checking the device's network state before calling the Gemini API, offline users receive immediate local fallback results instead of waiting for long connection timeouts.
- **Result status handling**: The app clearly distinguishes the source of the explanation (`AI_SUCCESS`, `CACHE_HIT`, `OFFLINE_FALLBACK`, `API_ERROR_FALLBACK`, `SAFETY_REFUSAL`). This allows the UI to show informative feedback (e.g., Toast messages) so users understand exactly why they might be seeing local information instead of an AI response.

- ## AWS Serverless Integration (December 2026)

After finishing my university project, I decided to continue working on DentalEasy to gain more hands-on experience with AWS.

The original app called the Gemini API directly from Android. Although the API key was not committed to GitHub, it could still be extracted from the APK. I wanted to improve this by moving the AI processing to an AWS backend.

### AWS Services Used

- **AWS Lambda** – Handles backend logic and calls the Gemini API.
- **API Gateway** – Connects the Android app to Lambda and validates access tokens.
- **AWS Secrets Manager** – Stores the Gemini API key securely.
- **Amazon Cognito** – Handles user sign-in and authentication.
- **IAM** – Manages access permissions between AWS services.

### Architecture

```mermaid
flowchart TD
    A[Android App] -->|Sign in| B[Amazon Cognito]
    B -->|Access Token| A
    A -->|HTTPS Request + Token| C[API Gateway]
    C --> D[AWS Lambda]
    D -->|Retrieve API Key| E[Secrets Manager]
    D <-->|Request / Response| F[Gemini API]
    D --> C
    C --> A
    A -->|Offline or API Error| G[Local Fallback]
```

### Changes Made

- Removed the Gemini API key from the Android app.
- Added Cognito sign-in using Authorization Code Flow with PKCE.
- Added encrypted session storage using Android Keystore.
- Implemented token refresh and error handling.
- Kept the existing local search, caching, history and dental safety checks.

### Testing

- Successfully built the Android APK.
- Passed unit and Android instrumentation tests.
- Confirmed that API Gateway rejects requests without an access token (HTTP 401).
- Confirmed Cognito authorization endpoint and PKCE support.
- End-to-end sign-in and authenticated API testing are still in progress.

### Privacy

User search input may be sent to AWS and Google Gemini for processing. The app is not fully offline, but local explanations are available when the API is unavailable.

### What I Learned

The most challenging part was understanding how authentication works between the Android app, Cognito and API Gateway, particularly access tokens and token refresh.

Working on this project helped me better understand how AWS services work together and how to improve the security of an existing application.
