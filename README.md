# NJEXZ AGENT

Aplikasi Android (WebView) dengan halaman `app/src/main/assets/index.html`.
APK dibuild otomatis oleh GitHub Actions setiap kali ada push ke branch `main`.

Hasil build: tab **Actions** → pilih run terakhir → bagian **Artifacts** → `NJEXZ-AGENT-apk`.

Secret yang dibutuhkan di Settings → Secrets and variables → Actions:
- KEYSTORE_B64 : isi keystore dalam format base64
- KEYSTORE_PASSWORD : password keystore
- KEY_ALIAS : lexzagent
- KEY_PASSWORD : sama dengan password keystore
