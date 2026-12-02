# LearnLite Mobile and Web Application

LearnLite uses Expo, React Native, Expo Router and
TypeScript to deliver student and educator experiences.

The released MVP includes a downloadable Android
application and a public browser application.

## Official Application

- Website: https://learnlite-edu.web.app
- Android download: available on the website
- API documentation:
  https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs

## Prerequisites

- A supported Node.js LTS installation
- npm or the project's declared package manager
- Firebase web application configuration
- A running LearnLite backend
- Android Studio and Android SDK for native local builds
- Xcode on macOS for iOS development

Check the Expo SDK and React Native compatibility
requirements before choosing a Node.js version.

The project declares pnpm 9.15 and also includes
a Bun dependency lockfile. Use a consistent package
manager in your development environment.

## Local Installation

Run from this directory:

```bash
npm install
cp .env.example .env
```

The npm workflow was used for the delivered
web build. Alternative package managers may require
their own installation and native dependency setup.

## Environment Configuration

Fill in the values in `.env` using the Firebase
web application configuration for your own development
project.

```dotenv
EXPO_PUBLIC_API_URL=http://localhost:8000
EXPO_PUBLIC_FIREBASE_API_KEY=YOUR_FIREBASE_WEB_API_KEY
EXPO_PUBLIC_FIREBASE_AUTH_DOMAIN=YOUR_PROJECT.firebaseapp.com
EXPO_PUBLIC_FIREBASE_PROJECT_ID=YOUR_PROJECT
EXPO_PUBLIC_FIREBASE_STORAGE_BUCKET=YOUR_STORAGE_BUCKET
EXPO_PUBLIC_FIREBASE_MESSAGING_SENDER_ID=YOUR_SENDER_ID
EXPO_PUBLIC_FIREBASE_APP_ID=YOUR_APP_ID
```

The Firebase project must match the backend's
`GOOGLE_CLOUD_PROJECT` configuration.

For browser development, localhost addresses work
when the API and frontend are on the same computer.

For physical devices, use a reachable development
API address instead of localhost.

For an Android emulator, the host computer is
normally accessible through `10.0.2.2`.

Only public client configuration belongs in
`EXPO_PUBLIC_*` variables. These values are bundled
into the application and are not secret storage.

Never place service-account private keys, NVIDIA
credentials or server-side AI keys in these variables.

## Start the Web Application

```bash
npm run web
```

Open the local address printed by Expo.

The backend must allow that origin in its CORS
configuration.

## Start Android Development

Start an emulator or connect a configured Android
device before running:

```bash
npm run android
```

Native modules may require an Expo development build.

Where necessary, build a development client using
the existing EAS configuration:

```bash
npx eas-cli login
npx eas-cli build --profile development --platform android
npx expo start --dev-client
```

EAS builds require an appropriately authorized
Expo account.

## Source Validation

```bash
npm run typecheck
```

## Web Export

The repository includes a reusable export script
that incorporates the approved website branding,
screenshots and social sharing metadata.

With the required Firebase client configuration
available in the environment:

```bash
bash scripts/export-premium-web.sh "$PWD/dist"
```

The generated output can be served using a static
web host with single-page application route rewrites.

Firebase Hosting is the deployed hosting service.

Use your own authorized Firebase Hosting site
for development deployments.

## Authentication

The current application uses Firebase Authentication.

Email/password authentication requires valid
registered Firebase accounts.

The client passes Firebase ID tokens to the backend.
The backend validates those tokens and enforces roles.

Teacher access is granted through authorized
Firebase custom claims. Student and teacher permissions
are not interchangeable.

Social sign-in controls should not be described as
fully operational unless independently verified.

## Student Experience

- Classroom enrollment
- Assigned learning modules
- Interactive lessons and activities
- Progress tracking and gamification
- Downloaded lessons and offline study on supported devices
- Synchronization when connectivity returns

## Educator Experience

- Classroom management
- Module authoring and publishing
- Classroom assignment
- Student participation and progress

The advanced Gemini/NVIDIA AI authoring workflow
is currently demonstrated through backend APIs,
rather than an integrated mobile AI builder interface.

## Offline Learning

Initial authentication, content downloads and
server synchronization require network connectivity.

Download supported modules before going offline.

After reconnecting, allow pending progress to
synchronize and verify its server-side state.

Offline behavior may differ between native Android
and browser environments.

## Troubleshooting

Clear the Expo bundler cache:

```bash
npx expo start --clear
```

If the development port is occupied:

```bash
npx expo start --port 8082
```

For authentication or API errors, verify:

- Firebase project configuration
- Valid account credentials
- Firebase ID token validity
- Server-side role assignment
- Backend API URL
- Backend CORS configuration
- Network connectivity

## Release Limitations

The Android APK and web application are available.

The iOS release is outside the current MVP.

Full authenticated browser acceptance and final
real-device Android acceptance require separate
verification. Successful compilation alone does
not prove that every user journey passes.
