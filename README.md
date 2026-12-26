# Garmin Android Widgets

Free, open-source Android home screen widgets for Garmin watches powered by the official **Garmin Connect Personal API** (no watch app required, no third-party servers, and your API key stays encrypted on your phone).

## Widgets Included
- **Garmin Daily Dashboard (4×2):** Sleep duration, Sleep Score, proportional Deep / Light / REM / Awake stage bar, Body Battery, Stress, and Heart Rate / RHR — all in one card with tap-to-refresh.
- **Garmin Sleep (4×2):** Dedicated sleep breakdown with duration, score, quality label, stage bar, and Deep / Light / REM / Awake tiles.
- **Garmin Vitals (4×1):** Compact Body Battery, Stress, and RHR / current HR strip.

## Quick Setup
1. **Download the APK:** Go to the **Actions** tab (or **Releases**) in this repo and download `GarminWidgets-APK`, then install `GarminWidgets-debug.apk` on your phone.
2. **Create a free Garmin Personal API Key:**
   - Sign in to [Garmin Connect Web](https://connect.garmin.com/modern/settings) in your browser.
   - Open **Settings → Personal API Key → Create Key** (choose **1 year** so you only renew annually) and copy the key.
3. **Connect the app:**
   - Open **Garmin Widgets** on your phone, paste your Personal API Key, and tap **Save & Sync** (or tap **Demo Data** first to preview the widgets).
4. **Pin your widgets:** Tap **Dashboard**, **Sleep**, or **Vitals** inside the app (or long-press your home screen → **Widgets** → **Garmin Widgets**).

## Galaxy Z Flip 8 Tips
- **Keep background updates reliable:** In **Settings → Apps → Garmin Widgets → Battery**, select **Unrestricted** so One UI doesn't pause periodic syncs.
- **Cover Screen:** Samsung restricts the Cover Screen to first-party widgets by default. To place these widgets on your Z Flip 8 Cover Screen, use **CoverWidgets** from Google Play, or use **Good Lock → MultiStar → Launcher Widget** to open Garmin Widgets directly on the cover screen.

## How It Works
- Exchanges your Garmin Personal API Key at `https://personal.connectapi.garmin.com/personalapitoken-service/personal-api/personal-api-key/token` for a 24-hour JWT bearer token (cached encrypted in Android Keystore and refreshed automatically).
- Pulls official Personal API endpoints:
  - `/usersummary-service/v2/dailysummaries`
  - `/sleep-service/sleep/dailySleep`
  - `/wellness-service/wellness/bodyBattery/reports/daily`
  - `/usersummary-service/stats/stress/daily/{from}/{to}`
  - `/wellness-service/wellness/dailyHeartRate`
