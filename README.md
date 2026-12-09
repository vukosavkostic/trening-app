# Trening

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-34A853?style=for-the-badge&logo=android&logoColor=white)
![iOS](https://img.shields.io/badge/iOS-000000?style=for-the-badge&logo=apple&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Room](https://img.shields.io/badge/Room-3DDC84?style=for-the-badge&logo=sqlite&logoColor=white)
![Notion](https://img.shields.io/badge/Notion-000000?style=for-the-badge&logo=notion&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white)

Trening is an app for logging strength training, for Android and iOS. You can plan workouts, log every set as you train, and follow your progress over time. All data is stored on the phone, and it can optionally be synced to your own Notion workspace.

## Features

- **Workout plans**: build plans from a library of 800+ exercises with images, and set target sets, reps and weight
- **Live workout logging**: weight, reps and set types (warm-up, drop, failure), with your previous results and suggested weights
- **Flexible workouts**: reorder sets, replace or add exercises mid-workout, and update the plan from what you actually did
- **Rest timer**: rest countdown between sets with a vibration when the rest is over
- **Progress tracking**: charts for weight, estimated 1RM and volume per exercise
- **Training journal**: calendar of workouts, nutrition log and weekly insights
- **Body tracking**: body weight trend and encrypted progress photos that stay on the device
- **Reminders**: check-in and supplement reminders
- **Notion sync**: optional backup of plans, workouts and measurements to Notion
- **Two languages**: Serbian and English

## Platforms

The whole app (data, Notion sync and every screen) is shared Kotlin code built with Kotlin Multiplatform and Compose Multiplatform. Only small platform parts are separate: notifications, photo picking, secure storage and the barcode scanner.

- **Android**: full feature set
- **iOS**: same app; the barcode scanner and encrypted backup are not available yet

## Goal

A free training app, available for everyone.

## Future ideas

- Integration with fitness bands
