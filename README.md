# DentalEasy – AI-Powered Dental Education App

DentalEasy is an Android application designed to help patients understand dental terminology and post-operative instructions in plain English.

Originally developed as a university project, the application was later extended with an AWS serverless backend to improve security and gain hands-on cloud experience.

## Demo Videos

- [Presentation Video (10 minutes)](https://youtu.be/FafJZcS5ZI8)
- [App Demo Video](https://youtu.be/KioFgjrOvnM)

## AWS Serverless Version (December 2026)

The updated version uses AWS Lambda, API Gateway, Amazon Cognito, Secrets Manager and IAM to securely manage AI requests and user authentication.

[View AWS Serverless Implementation](https://github.com/jinyorjin/SIT305-HD-Task4.0-DentalEasy/tree/aws-serverless)

## Primary Purpose

The main goal of DentalEasy is to simplify dental communication. Clinical terms and post-operative instructions can often be difficult for patients to understand.

The app provides explanations of professional dental terminology in plain English to help improve patient understanding and reduce anxiety.

## Technical Scope

The application was developed using Java and Android Studio. Java's object-oriented structure was used to organise the code and separate user interface, application logic and data handling.

### Technologies Used

- Java (JDK 17)
- Android Studio
- XML and Material Design
- MVVM Architecture
- Google Gemini API
- Gradle
- Git and GitHub
- AWS Lambda
- Amazon API Gateway
- Amazon Cognito
- AWS Secrets Manager
- AWS IAM

## Architecture (MVVM)

The application follows a basic MVVM (Model-View-ViewModel) architecture.

- Activities manage the user interface.
- ViewModel manages application logic and UI state.
- Data providers handle network requests and local data.
- ViewModel helps preserve data during configuration changes such as screen rotation.

This separation makes the application easier to maintain and extend.

## LLM Integration (Gemini)

The initial proposal considered an on-device LLM, such as Llama or Gemini Nano, to support offline functionality and privacy.

However, due to development time and environment limitations, a hybrid approach using the Google Gemini API was selected.

The application supports:

- **Online mode:** Gemini generates dental explanations in plain English.
- **Local mode:** The app provides predefined explanations when the user is signed out, offline or unable to access the AI service in the AWS version.

The application is not fully offline because AI-generated responses require an internet connection.

<img width="426" height="696" alt="DentalEasy AI explanation" src="https://github.com/user-attachments/assets/8c133ecc-6030-4483-b47f-60925ce3c244" />

## UI/UX Design

The user interface was built using XML layouts and Material Design components such as CardView.

- Clean and simple layout for readability.
- Easy navigation between search, categories and history.
- Information grouped into sections to reduce cognitive load.

The aim was to create a simple and trustworthy interface suitable for a healthcare-related application.

<img width="354" height="795" alt="DentalEasy app screen" src="https://github.com/user-attachments/assets/7f2bf5ea-b6a6-4759-8c7a-40def0fc6deb" />
<img width="392" height="800" alt="DentalEasy app screen" src="https://github.com/user-attachments/assets/70c980d2-88c2-45ec-925f-1bbedf8054c4" />
<img width="420" height="484" alt="DentalEasy app screen" src="https://github.com/user-attachments/assets/f898bc61-c145-4c54-9dad-335d54dbb8c4" />
<img width="509" height="913" alt="DentalEasy app screen" src="https://github.com/user-attachments/assets/e182453a-0e05-4f46-b498-a4c39b870a8a" />
<img width="417" height="695" alt="DentalEasy app screen" src="https://github.com/user-attachments/assets/9c9232fb-3980-4c6c-baf6-ca53eea9bf86" />

## History Sharing Feature

The History screen includes a Share button for each saved item.

Users can share dental explanations or tooth information through Android's native sharing system (`Intent.ACTION_SEND`).

Each shared message includes the item title, explanation and "Shared from DentalEasy App".

## Safety Handling

Before sending user input for AI processing, the app checks for urgent dental keywords such as severe pain, bleeding, swelling, trauma, fever, infection or abscess.

If these keywords are detected, the app displays a safety message advising the user to contact a dentist or emergency health service instead of sending the request to Gemini.

DentalEasy is designed for educational purposes only and does not provide medical diagnosis or treatment advice.

## Android 16 Back Navigation Compatibility

DentalEasy supports modern Android back navigation behaviour.

The application uses:

- `android:enableOnBackInvokedCallback="true"`
- `OnBackPressedDispatcher`
- `OnBackPressedCallback`

This supports compatibility with newer Android navigation systems, including predictive back gestures.

## Technical Improvements

- **Repository-style separation:** `DentalViewModel` manages UI state and application logic, while `GeminiAIProvider` handles network communication and `LocalDentalDataSource` manages local knowledge.

- **LruCache optimisation:** Frequently searched dental terms are cached in memory to reduce repeated API requests and improve response times.

- **Network pre-check:** The app checks network connectivity before making AI requests and uses local explanations when offline.

- **Result status handling:** The application distinguishes between AI responses, cached results, local fallback and safety-related responses.

---

## AWS Serverless Integration (December 2026)

After completing my university project, I decided to continue working on DentalEasy to gain more hands-on experience with AWS.

The original application called the Gemini API directly from Android. Although the API key was excluded from GitHub, it could still be extracted from the APK.

To improve security, I moved the AI processing to an AWS serverless backend and added user authentication.

### AWS Services Used

| AWS Service | Purpose |
|---|---|
| AWS Lambda | Processes requests and calls the Gemini API |
| Amazon API Gateway | Provides an HTTPS endpoint and validates access tokens |
| Amazon Cognito | Manages user authentication and access tokens |
| AWS Secrets Manager | Stores the Gemini API key outside the Android application |
| AWS IAM | Controls access permissions between AWS services |

AWS Region: Asia Pacific (Melbourne) – `ap-southeast-4`

### AWS Architecture

```mermaid
flowchart TD
    A[DentalEasy Android App]
    B[Amazon Cognito]
    C[Amazon API Gateway]
    D[AWS Lambda]
    E[AWS Secrets Manager]
    F[Google Gemini API]
    G[Local Dental Data]

    A -->|User Sign-in| B
    B -->|Access Token| A
    A -->|HTTPS Request + Access Token| C
    C -->|JWT Validation and Authorised Request| D
    D -->|Retrieve API Key| E
    D <-->|AI Request and Response| F
    D -->|Response| C
    C -->|Dental Explanation| A
    A -->|Signed Out, Offline or API Error| G
```

### Security Improvements

- Removed the Gemini API key from the Android application.
- Stored the API key in AWS Secrets Manager.
- Configured IAM permissions so Lambda can retrieve the required secret.
- Added Cognito authentication using Authorization Code Flow with PKCE.
- Configured an API Gateway JWT authorizer to validate access tokens.
- Added encrypted session storage using Android Keystore.
- Implemented automatic access token refresh and error handling.
- Preserved local search functionality for unauthenticated users.

### Why I Chose a Serverless Architecture

I chose AWS Lambda because the application only needs backend processing when a user requests an AI explanation.

This avoids maintaining an always-running server and allows the backend to scale with demand.

API Gateway provides a managed HTTPS endpoint, while Cognito and Secrets Manager help separate authentication and API credentials from the Android application.

### End-to-End Testing

The updated application was tested using the Pixel_9 Android emulator.

| Test | Result |
|---|---|
| Android APK build | Passed |
| Unit test | Passed |
| Android instrumentation test | Passed |
| Unauthenticated API request | HTTP 401 – Passed |
| Cognito sign-in | Passed |
| Session persistence after app restart | Passed |
| Authenticated Gemini AI response | Passed |
| Automatic access token refresh | Passed |
| Cognito sign-out and Android callback | Passed |
| Local search after sign-out | Passed |

A fresh search for "Gingivitis" returned **Source: Gemini** while signed in and **Source: Local** after signing out.

The token refresh test also confirmed that Cognito issued a replacement access token and that the subsequent AI request succeeded.

The Cognito logout redirect was corrected and successfully tested.

API responses were verified directly from the Android application. Direct correlation with Lambda execution logs and inspection of API Gateway integration metadata were limited by the permissions of the local AWS role.

### Privacy and Data Handling

In the original university version, the Gemini API key was configured through `local.properties`.

In the AWS serverless version, the API key is stored in AWS Secrets Manager and is no longer included in the Android application.

- User search input may be sent to AWS and Google Gemini for AI processing.
- Authentication sessions are stored using Android Keystore-based encryption.
- Search history is stored locally on the device.
- Local explanations remain available without authentication or internet access.
- The application does not provide medical diagnosis or treatment advice.

### What I Learned

The most challenging part of this project was understanding how authentication works between the Android application, Cognito and API Gateway, particularly access tokens, token refresh and redirect URLs.

I also learned how IAM permissions and Secrets Manager can be used to protect API credentials and how serverless services can work together to support an existing application.

This project helped me gain practical experience in cloud architecture, application security, authentication and troubleshooting.

### AWS Implementation

- [AWS Serverless Branch](https://github.com/jinyorjin/SIT305-HD-Task4.0-DentalEasy/tree/aws-serverless)
- [AWS Migration Commit](https://github.com/jinyorjin/SIT305-HD-Task4.0-DentalEasy/commit/b25f9d8945b37728be4d326918e3fafb066f048b)

---

## Development Environment

- Android Studio
- Java (JDK 17)
- Gradle
- Target SDK: 36 (Android 16)
- Android Emulator (Pixel_9)
- Git and GitHub

## Future Improvements

- Improve AI response quality through better prompt design.
- Expand the local dental knowledge base.
- Improve accessibility, including font scaling and contrast.
- Add CloudWatch monitoring and alarms.
- Manage AWS resources using Infrastructure as Code.
- Automate build and deployment using CI/CD.

## Disclaimer

DentalEasy is an educational application designed to improve dental literacy. It is not a substitute for professional dental advice, diagnosis or treatment.
