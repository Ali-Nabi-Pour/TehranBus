# رهرو — TehranBus

مسیریاب اتوبوس تهران برای اندروید، با نقشه آفلاین، مسیریابی و ETA سه‌لایه.

## چهار نسخه

| فایل | applicationId | versionName | حجم | کاشی |
|---|---|---|---|---|
| BitHexTransit-light-release.apk | com.bithextransit.light | 1.0.0-light (z10-12) | ~5.4MB | z10-z12 |
| BitHexTransit-medium-release.apk | com.bithextransit.medium | 1.0.0-medium (z10-13) | ~8.8MB | z10-z13 |
| BitHexTransit-full-release.apk | com.bithextransit.full | 1.0.0-full (z10-14) | ~20MB | z10-z14 |
| BitHexTransit-nomap-release.apk | com.bithextransit.nomap | 1.0.0-nomap (بدون نقشه) | ~3.7MB | بدون کاشی |

هر چهار نسخه با نام «رهرو» و `applicationId` متفاوت — قابل نصب هم‌زمان.

## نصب

فایل APK مورد نظر را از بخش [Releases](../../releases) دانلود و نصب کنید.

## قابلیت‌ها

- نقشه آفلاین تهران (بر اساس نسخه)
- جستجوی ایستگاه با AutoComplete
- کارت ایستگاه: خطوط، ETA، تایم‌تیبل، امکانات، POI
- مسیریابی کامل با پلی‌لاین رنگی
- علاقه‌مندی‌ها
- حالت شب/روز
- GPS + قطب‌نما
- **ETA سه‌لایه:** API زنده (API 16+) → Timetable آفلاین → USSD دستی

## محدودیت Android 2.3 (API 10)

سرور فقط TLS 1.2+ می‌پذیرد و API 10 حداکثر TLS 1.0 دارد. روی API 10:
- ETA زنده: خطا → Timetable → USSD
- بقیه قابلیت‌ها کار می‌کنند

## لایسنس

- کد: **PolyForm Noncommercial 1.0.0** — استفاده تجاری نیاز به مجوز جداگانه دارد
- نقشه: **ODbL** — © OpenStreetMap contributors
- OkHttp: **Apache 2.0**

## منابع داده

- ایستگاه‌ها و خطوط: تهران‌باس
- نقشه: OpenStreetMap