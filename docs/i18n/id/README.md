---
layout: default
title: Indonesian
parent: Locale
---

[Inggris](https://github.com/SasanLabs/VulnerableApp/blob/master/docs/index.md) | [Tionghoa (Sederhana)](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/zh-CN/README.md) | [Hindi](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/hi/README.md) | [Korea](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/ko/README.md) | [Punjabi](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/pu/README.md) | [Portugis (Brasil)](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/pt-BR/README.md) | [Rusia](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/ru/README.md) | [Prancis](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/fr/README.md) | [Telugu](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/te/README.md) | [Bahasa Indonesia](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/id/README.md)

# ![OWASP VulnerableApp](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/logos/Coloured/iconColoured.png) OWASP VulnerableApp

![OWASP Incubator](https://img.shields.io/badge/owasp-incubator-blue.svg) ![](https://img.shields.io/github/v/release/SasanLabs/VulnerableApp?style=flat) [![Lisensi](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0) ![Java CI with Gradle](https://github.com/SasanLabs/VulnerableApp/workflows/Java%20CI%20with%20Gradle/badge.svg) [![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](http://makeapullrequest.com) [![Docker Pulls](https://badgen.net/docker/pulls/sasanlabs/owasp-vulnerableapp?icon=docker&label=pulls)](https://hub.docker.com/r/sasanlabs/owasp-vulnerableapp/) [![codecov](https://codecov.io/gh/SasanLabs/VulnerableApp/graph/badge.svg?token=DTS3PA8WXZ)](https://codecov.io/gh/SasanLabs/VulnerableApp)

## Bobol. Scan. Reproduksi. Benchmark. Perbaiki.

OWASP VulnerableApp adalah aplikasi modular yang sengaja dibuat rentan. Tujuan utamanya adalah memvalidasi dan mem-benchmark security scanner lewat skenario uji yang bisa direproduksi. Aplikasi ini juga bisa dipakai untuk belajar dan bereksperimen.

### 🔍 Apa yang membuatnya berbeda
Aplikasi rentan pada umumnya adalah aplikasi latihan yang statis. VulnerableApp dirancang sebagai ekosistem keamanan yang bisa diuji.

### Yang bisa dilakukan dengan VulnerableApp:

- 🔬 Mem-benchmark scanner seperti Burp Suite, OWASP ZAP, dan DAST engine buatan sendiri
- 🧩 Menambahkan skenario baru tanpa mengubah core service, berkat desain kerentanan yang modular
- 📊 Menjalankan security regression testing di berbagai rilis dan environment
- 🎯 Menyimulasikan attack surface yang realistis untuk pola aplikasi web modern
- 🧪 Mendapatkan hasil scan yang konsisten, karena perilaku kerentanannya deterministik
- 🧠 Dibuat untuk security engineer, peneliti, dan pengajar

![Seluruh arsitektur VulnerableApp](../../logos/Sasanlabs/indonesian.png)


### VulnerableApp membantu Anda:

- Memeriksa perilaku security tool terhadap pola kerentanan yang sudah dikenal
- Membangun environment terkendali untuk eksperimen keamanan
- Memperluas cakupan kerentanan saat teknik serangan baru muncul
- Menjalankan pipeline uji keamanan yang konsisten dan bisa diulang

### ⚙️ Mengapa ini penting

Kebanyakan aplikasi rentan:
- Statis
- Sulit dikembangkan
- Hanya dirancang untuk belajar secara manual

### VulnerableApp dibuat untuk:
otomatisasi, hasil yang bisa direproduksi, dan pengembangan berkelanjutan

## User Interface
#### Mode Challenge
![Mode Challenge](../../gifs/challenge-mode.gif)

#### Berpindah mode (Challenge & Scanner)
![Berpindah mode](../../gifs/scanner-mode.gif)

#### Endpoint mode Scanner (DAST & SAST)
![Mode Scanner](../../gifs/scanner-mode1.gif)

#### Benchmark comparator di mode Scanner
![Scanner Benchmark](../../gifs/scanner-benchmark.gif)

### Menjalankan proyek
Ada 2 cara menjalankan proyek ini:
1. Cara termudah adalah memakai container Docker, yang menjalankan VulnerableApp lengkap dengan semua komponennya. Ikuti langkah berikut:
    1. Download dan install [Docker Compose](https://docs.docker.com/compose/install/)
    2. Clone repository GitHub ini
    3. Buka terminal dan masuk ke direktori root proyek
    4. Jalankan perintah ```docker-compose pull && docker-compose up```
    5. Buka `http://localhost` di browser untuk melihat UI VulnerableApp.
    6. Mailpit juga tersedia di `http://localhost/mailpit/` untuk melihat email yang ditangkap oleh server SMTP lokal.

    **Catatan**: Langkah di atas menjalankan versi terbaru VulnerableApp yang belum dirilis. Jika ingin menjalankan versi rilis terbaru, gunakan tag Docker **latest**.
2. Cara lainnya adalah menjalankan VulnerableApp sebagai aplikasi mandiri:
    1. Buka [halaman Releases](https://github.com/SasanLabs/VulnerableApp/releases) di GitHub dan download file JAR versi rilis terbaru
    2. Pindahkan file JAR tersebut ke direktori root proyek, lalu buka terminal di direktori itu
    3. Jalankan perintah ```java -jar VulnerableApp-*```
    4. Buka `http://localhost:9090/VulnerableApp` di browser untuk melihat Legacy UI VulnerableApp.

## Mem-build proyek
Ada 2 cara mem-build dan memakai proyek ini:
1. Sebagai aplikasi Docker, yang menjalankan VulnerableApp bersama Modern UI-nya. Ikuti langkah berikut:
    1. Build image Docker dengan menjalankan `./gradlew jibDockerBuild` (tag `sasanlabs/owasp-vulnerableapp:unreleased`)
    2. Jalankan `docker-compose -f docker-compose.local.yml up` di direktori root proyek
    3. Buka `http://localhost` di browser untuk melihat UI VulnerableApp.

    **Catatan**: `docker-compose.local.yml` tidak menjalankan layanan JSP dan PHP, jadi keduanya tidak bisa diuji dengan cara ini.
2. Sebagai aplikasi Spring Boot, yang berjalan dengan Legacy UI atau REST API. Cara ini sederhana dan memudahkan Anda melakukan debug serta memperbaiki masalah:
    1. Import proyek ke IDE pilihan Anda, lalu jalankan
    2. Buka `http://localhost:9090/VulnerableApp` di browser untuk memakai Legacy UI saat melakukan debug dan pengujian.

## Berkontribusi ke proyek

Ada beberapa cara untuk berkontribusi ke proyek ini:
1. Jika Anda developer yang baru mulai di proyek ini, lihat daftar [issue](https://github.com/SasanLabs/VulnerableApp/issues) berlabel `good first issue`. Daftar itu cocok sebagai titik awal.
2. Jika Anda developer atau praktisi keamanan yang ingin menambahkan jenis kerentanan baru, jalankan `./gradlew GenerateSampleVulnerability`. Perintah ini membuat template contoh kerentanan yang berisi placeholder dan komentar. File yang berubah bisa dilihat di log perintah atau di riwayat GitHub. Buka file tersebut, isi placeholder-nya, lalu build proyek untuk melihat hasilnya.
3. Jika Anda ingin membantu dengan memperkenalkan proyek ini atau ikut mengembangkannya, silakan sampaikan ide Anda di bagian Discussions atau Issues supaya bisa kita bahas bersama.

## Menguji dengan Modern UI
VulnerableApp-facade menyediakan Modern UI untuk VulnerableApp. Untuk menguji perubahan lokal Anda dengan Modern UI:

1. **Prasyarat**: Pastikan Docker dan Docker-Compose sudah ter-install.
2. **Jalankan script pengujian**:
   - Di Windows: `.\scripts\testWithModernUI.bat`
   - Di Linux/Mac: `./scripts/testWithModernUI.sh`

Script ini mem-build perubahan lokal Anda menjadi image Docker (`sasanlabs/owasp-vulnerableapp:unreleased`), lalu menjalankan aplikasi utama, facade, dan Mailpit memakai `docker-compose.local.yml`. Layanan JSP dan PHP tidak ikut dijalankan.

3. **Buka UI**: Kunjungi `http://localhost` untuk melihat Modern UI dengan perubahan Anda.

4. **Buka Mailpit**: Kunjungi `http://localhost/mailpit/` untuk melihat email yang ditangkap oleh server SMTP lokal.

## Teknologi yang digunakan
- Java17
- Spring Boot
- ReactJS
- Javascript/TypeScript

### Menghubungkan ke database H2 bawaan
Untuk mengakses database dari browser, kunjungi: `http://localhost:9090/VulnerableApp/h2`

Properti koneksi database:
```properties
JDBC Url: jdbc:h2:mem:testdb
User Name: admin
Password: hacker
```

## Jenis kerentanan yang tersedia saat ini

1. [Kerentanan JWT](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/jwt/)
2. [Command Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/commandInjection)
3. [Cryptographic Failures](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cryptographicFailures)
4. [Kerentanan File Upload](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/fileupload)
5. [Kerentanan Path Traversal](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/pathTraversal)
6. [SQL Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection)
    1. [Error-based SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/ErrorBasedSQLInjectionVulnerability.java)
    2. [Union-based SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/UnionBasedSQLInjectionVulnerability.java)
    3. [Blind SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/BlindSQLInjectionVulnerability.java)
7. [XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss)
    1. [Persistent XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/persistent)
    2. [Reflected XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/reflected)
8. [XXE](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xxe)
9. [Open Redirect](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect)
    1. [Berbasis status code HTTP 3xx](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect/Http3xxStatusCodeBasedInjection.java)
10. [SSRF](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ssrf)
11. [IDOR](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/idor)
12. [Clickjacking](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/clickjacking)
13. [LDAP Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ldapInjection)
14. [Kerentanan Autentikasi](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/authentication)
15. [Kerentanan Password Reset](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/passwordReset)
16. [Insecure Deserialization](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/deserialization)
17. [Session Management](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sessionManagement)
18. [Kerentanan Berbasis OTP](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/otp)
19. [Cache Poisoning](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cachePoisoning)

> **Baru di bidang keamanan?** Untuk mempelajari kerentanan di atas, lihat
> [daftar kerentanan OWASP](https://community.owasp.org/vulnerabilities/)
> dan [daftar CWE Top N](https://cwe.mitre.org/scoring/index.html#top_n_lists).

## Mem-benchmark scanner Anda

VulnerableApp menyediakan comparator yang menilai temuan scanner terhadap ground truth bawaan proyek, lalu menulis laporan coverage / missed / unmatched. Scanner DAST dan SAST didukung lewat endpoint yang sama:

![Scanner Benchmark](../../gifs/scanner-benchmark.gif)

- Endpoint: `POST http://<baseurl>/VulnerableApp/scanner/benchmark`
- Request body, pilih bentuk yang sesuai dengan scanner Anda:
  - DAST: `{ tool, scanType: "DAST", findings: [ { url, method, cwe, wascId } ] }` (`scanType` opsional dan nilai bawaannya `DAST`; finding cocok lewat URL-nya ditambah `cwe` atau `wascId`, dan `method` opsional)
  - SAST: `{ tool, scanType: "SAST", findings: [ { filePath, line, cwe, type } ] }`
- Response body dan file `benchmarks/<tool>-results.json` di disk: laporan coverage
- Ground truth: `GET http://<baseurl>/VulnerableApp/scanner/dast` untuk DAST dan `GET http://<baseurl>/VulnerableApp/scanner/sast` untuk SAST. Path `/scanner` saja sudah deprecated dan tetap tersedia sampai 30 September 2027.

VulnerableApp tidak menjalankan scanner-nya; Anda yang menyediakan JSON-nya. Lihat [`benchmarks/README.md`](https://github.com/SasanLabs/VulnerableApp/blob/master/benchmarks/README.md) untuk skema input/output lengkap, aturan matching, daftar baku vulnerability type, dan contoh `curl`.

## Kontak
Jika Anda mengalami kendala di salah satu langkah, atau ada hal tentang proyek dan tujuannya yang belum jelas, kirim email ke karan.sasan@owasp.org atau buat [issue](https://github.com/SasanLabs/VulnerableApp/issues). Kami akan berusaha membantu Anda.

## Dokumentasi dan referensi

1. [Gambaran umum proyek di seri OWASP Spotlight](https://m.youtube.com/watch?v=hoCxzQQugZc&list=PLUKo5k_oSrfOTl27gUmk2o-NBKvkTGw0T&pp=iAQB)
2. [Video pengenalan untuk seri OWASP Spotlight](https://www.youtube.com/watch?v=HRRTrnRgMjs)
3. [Dokumentasi](https://sasanlabs.github.io/VulnerableApp)
4. [Dokumentasi desain](https://sasanlabs.github.io/VulnerableApp/DesignDocumentation.html)
5. [OWASP VulnerableApp](https://owasp.org/www-project-vulnerableapp/)
6. [Video pengenalan](https://www.youtube.com/watch?v=AjL4B-WwrrA&ab_channel=OwaspVulnerableApp)

### Blog
1. [Overview of Owasp-VulnerableApp - Medium article](https://hussaina-begum.medium.com/an-extensible-vulnerable-application-for-testing-the-vulnerability-scanning-tools-cc98f0d94dbc)
2. [Overview of Owasp-VulnerableApp - Blogspot post](https://hussaina-begum.blogspot.com/2020/10/an-extensible-vulnerable-application.html)
3. [Introduction to Owasp VulnerableApp by Kenji Nakajima](https://jpn.nec.com/cybersecurity/blog/220520/index.html)
4. [Gen AI based platform Shannon exploiting VulnerableApp](https://qiita.com/fiord/items/9351bcff6d646862f181)
5. [I Built the OWASP ZAP File Upload Addon. Here’s Why VulnerableApp-Facade Had to Exist First](https://medium.com/p/52c4f2226ed3)

### Penggunaan OWASP VulnerableApp
1. [Lihat minat akademis global](../../Usage.md)

### Referensi troubleshooting
1. [Reddit: mengeksploitasi kerentanan SQL Injection](https://www.reddit.com/r/hacking/comments/11wtf17/owasp_vulnerableappfacade_sql_injection/)
