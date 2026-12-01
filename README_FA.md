# HABIB GAME DNS

نسخه اولیه پروژه اندرویدی DNS مخصوص بازی‌ها؛ رابط فارسی و تیره با Kotlin و Jetpack Compose.

## امکانات فعلی
- انتخاب DNS عمومی Cloudflare، Google یا Quad9
- ایجاد VPN محلی اندروید با VpnService
- هدایت درخواست‌های DNS روی IPv4/UDP به DNS انتخاب‌شده
- نمایش وضعیت اتصال
- آزمایش زمان پاسخ UDP DNS برای دامنه example.com
- ساخت APK با GitHub Actions

## محدودیت فنی مهم
این پروژه VPN کامل برای عبور ترافیک بازی نیست. فقط درخواست‌های DNS روی IPv4 که به نشانی مجازی داخلی برنامه می‌روند، از تونل محلی عبور می‌کنند. بسته‌های بازی و سایر ترافیک اینترنت از این تونل عبور نمی‌کنند. تغییر DNS تضمین‌کننده کاهش Ping بازی نیست؛ Ping بیشتر به مسیر شبکه، فاصله تا سرور بازی و کیفیت اینترنت بستگی دارد.

نسخه فعلی از DNS روی UDP/IPv4 استفاده می‌کند و هنوز DNS-over-HTTPS، IPv6، انتخاب خودکار بهترین سرور، تست واقعی Ping داخل بازی و فهرست اختصاصی سرورهای بازی را ندارد.

## ساخت APK
پس از Push پروژه به شاخه main، در GitHub بخش Actions اجرای workflow را باز کنید. APK در بخش Artifacts قرار می‌گیرد.

## انتقال از Termux به GitHub
```bash
cd ~/HABIB-GAME-DNS
unzip -o ~/HABIB-GAME-DNS-source.zip -d .
git add .
git commit -m "Initial HABIB GAME DNS Android app"
git branch -M main
git push -u origin main
```
اگر GitHub رمز خواست، از Personal Access Token استفاده کنید؛ رمز حساب را در فایل پروژه ذخیره نکنید.

پس از نصب APK، با زدن اتصال، اندروید اجازه ایجاد VPN را نمایش می‌دهد. فقط یک VPN محلی می‌تواند هم‌زمان فعال باشد. اگر Private DNS اندروید روی ارائه‌دهنده ثابت تنظیم شده، برای جلوگیری از تداخل آن را روی خودکار یا خاموش قرار دهید.
