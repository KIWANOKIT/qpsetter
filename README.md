# QPSetter Exam — Android locked exam browser

Companion app of the QPSetter Exam Portal for in-college exams on phones and tablets.
See the main README ("QPSetter Exam app") and the Company Admin manual for the full guide.

| Build | How |
|---|---|
| GitHub (no install) | push this folder as a repo → Actions → **Build APK** → download artifact |
| Android Studio | open this folder → Build → Generate Signed APK |
| Linux without Studio | `ANDROID_JAR=/path/android.jar tools/build-local.sh release` |

`qpsetter-exam-1.0.1-test.apk` — built from this source, signed with a **test key**, for trials only.
Release APKs must always be signed with the same company key (keep it safe; updates need it).

Package: `com.qpsetter.exam` · minimum Android 8.0 (API 26) · permissions: Internet, Camera.
