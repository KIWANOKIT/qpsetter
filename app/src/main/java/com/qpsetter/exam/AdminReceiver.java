package com.qpsetter.exam;

import android.app.admin.DeviceAdminReceiver;

/**
 * Lets a college make a dedicated lab tablet a full kiosk (no home button, no notifications):
 *   adb shell dpm set-device-owner com.qpsetter.exam/.AdminReceiver
 * (only on a freshly reset tablet without Google accounts). Not needed on students' own phones.
 */
public class AdminReceiver extends DeviceAdminReceiver { }
