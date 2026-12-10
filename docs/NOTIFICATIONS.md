# Prayer alerts — implementation notes

- Prayer time notifications are **opt-in** and do not need a server or Internet.
- Uses Adhan Java locally with Egyptian calculation method and saved city/GPS coordinates.
- Five daily prayer notifications are scheduled for today and tomorrow. A refresh alarm near midnight extends the window; reboot, device-time and timezone broadcasts also reschedule.
- Android 13+ requires POST_NOTIFICATIONS runtime permission.
- Android Doze, power saving, and vendor restrictions can delay **inexact** alarms. Exact-to-the-minute delivery is **not guaranteed**.
- This stage implements built-in notification sounds only; no MP3 adhan files are included. Audio assets require separate license verification and QA before redistribution.
- Run physical device QA for reboot, permission refusal, airplane mode, summer time and OEM background restrictions.
