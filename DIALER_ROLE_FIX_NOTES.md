# iCall 27 Dialer Role Manifest Adjustment

This source revision makes the InCallService declaration match the Android Telecom
reference registration more closely:
- Keeps the service exported and protected by BIND_INCALL_SERVICE.
- Declares IN_CALL_SERVICE_UI=true.
- Declares IN_CALL_SERVICE_RINGING=true.
- Sets IN_CALL_SERVICE_CAR_MODE_UI=false because this app does not provide a separate
  car-mode in-call UI.

The existing ACTION_DIAL filters and RoleManager ROLE_DIALER request code were retained.
This patch has not been compiled or tested on a Vivo device. After building and installing,
check Settings > Apps > Default apps > Phone app. If iCall 27 is still absent, the next
diagnostic must inspect the installed APK's merged manifest and Android PackageManager
resolution; do not assume the role is granted.
