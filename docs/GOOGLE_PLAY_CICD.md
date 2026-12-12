# دليل إعداد النشر التلقائي إلى Google Play عبر GitHub Actions

يوضح هذا الدليل خطوات تفعيل خط الأنابيب (CI/CD Pipeline) في [.github/workflows/release.yml](../.github/workflows/release.yml) بحيث يتم عند رفع أي إصدار (Tag) إجراء الاختبارات وبناء ملف `.aab` الموقّع وإطلاقه تلقائياً إلى **Google Play** وإنشاء **GitHub Release**.

---

## 1. المتطلبات المسبقة في Google Play Console

> **ملاحظة مهمة من Google Play API:**  
> يجب رفع **أول نسخة** (`.aab`) من التطبيق **يدوياً مرة واحدة فقط** عبر Google Play Console. بعد ذلك، يمكن لـ GitHub Actions رفع وإطلاق جميع الإصدارات التالية تلقائياً.

1. افتح **Google Cloud Console** وأنشئ مشروعاً (أو استخدم مشروعك الحالي) ثم فعّل واجهة البرمجة:
   - **Google Play Android Developer API**
2. أنشئ **Service Account** (حساب خدمة) داخل **IAM & Admin → Service Accounts**:
   - أدخل اسماً مثل `github-play-deployer`.
   - افتح الحساب → **Keys → Add Key → Create new key → JSON** وحمّل ملف الـ JSON.
3. افتح **Google Play Console → Users and permissions → Invite new users**:
   - أضف البريد الإلكتروني الخاص بحساب الخدمة (`...@....iam.gserviceaccount.com`).
   - امنحه الصلاحيات التالية على التطبيق `com.shehabgo.speedinternet`:
     - **View app information and download bulk reports (read-only)**
     - **Create, edit, and delete draft apps**
     - **Release to production, exclude devices, and use Play App Signing**
     - **Release apps to testing tracks**
   - اضغط **Invite user** ثم **Send invite**.

---

## 2. إضافة الأسرار (Secrets) في مستودع GitHub

اذهب إلى:  
**GitHub Repository → Settings → Secrets and variables → Actions → New repository secret**

أضف الأسرار الخمسة التالية:

| اسم السر (Secret Name) | القيمة المطلوبة |
| :--- | :--- |
| `KEYSTORE_BASE64` | محتوى ملف الـ keystore مشفراً بـ Base64 (انظر الأمر أدناه) |
| `KEYSTORE_PASSWORD` | كلمة مرور ملف الـ keystore (`storePassword`) |
| `KEY_ALIAS` | الاسم المستعار للمفتاح (`keyAlias`) |
| `KEY_PASSWORD` | كلمة مرور المفتاح (`keyPassword`) |
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | المحتوى الكامل لملف JSON الخاص بحساب الخدمة (انسخه كما هو) |
| `GOOGLE_SERVICES_JSON_BASE64` | محتوى ملف `google-services.json` من Firebase Console مشفراً بـ Base64 (لتفعيل Crashlytics ورفع رموز NDK) |

### تحويل ملف `key-store` و `google-services.json` إلى Base64 على Windows (PowerShell)

نفّذ الأمر التالي داخل مجلد المشروع لنسخ قيمة `KEYSTORE_BASE64` مباشرة إلى الحافظة (Clipboard):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("key-store")) | Set-Clipboard
```

ولنسخ قيمة `GOOGLE_SERVICES_JSON_BASE64` بعد تحميل `google-services.json` من **Firebase Console → Project Settings → Your apps (Android)** ووضعه في `app/google-services.json`:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("app\google-services.json")) | Set-Clipboard
```

ثم الصق كل قيمة في السر المقابل لها على GitHub.

> **ملاحظة:** ملف `app/google-services.json` مضاف إلى `.gitignore` حتى لا يُرفع بالخطأ للمستودع العام؛ وعند وجوده محلياً أو في GitHub Secrets تتفعّل إضافات Firebase Crashlytics ورفع رموز NDK (`uploadCrashlyticsSymbolFileRelease`) تلقائياً.

### (اختياري) ضبط `VERSION_CODE_OFFSET`

يحسب خط الأنابيب `versionCode` تلقائياً بالمعادلة:
```text
versionCode = VERSION_CODE_OFFSET (افتراضياً 10) + github.run_number
```
إذا كنت قد رفعت بالفعل نسخة برقم `versionCode` أعلى من `10` على Google Play، أضف متغيراً في:  
**Settings → Secrets and variables → Actions → Variables → New repository variable**  
بالاسم `VERSION_CODE_OFFSET` وبقيمة أكبر من آخر `versionCode` مرفوع.

---

## 3. كيفية إطلاق إصدار جديد

### الطريقة الأولى: تلقائياً عبر Git Tag (الموصى بها)

1. حدّث ملاحظات الإصدار (اختياري) في:
   - `distribution/whatsnew/whatsnew-ar`
   - `distribution/whatsnew/whatsnew-en-US`
2. أنشئ Tag وارفعه إلى GitHub:

- **للإطلاق على الاختبار المفتوح (`beta`):**
  ```bash
  git tag v1.0.1
  git push origin v1.0.1
  ```
- **للإطلاق على الاختبار المغلق (`alpha`):**
  ```bash
  git tag v1.0.1-alpha.1
  git push origin v1.0.1-alpha.1
  ```
- **للإطلاق على الاختبار الداخلي (`internal`):**
  ```bash
  git tag v1.0.1-internal.1
  git push origin v1.0.1-internal.1
  ```

### الطريقة الثانية: تشغيل يدوي من GitHub Actions

من تبويب **Actions → Release & Deploy to Google Play → Run workflow** يمكنك اختيار:
- **Track**: `beta` أو `alpha` أو `internal` أو `production`
- **Status**: `completed` أو `draft` أو `inProgress`
- **Version Name / Version Code** (اختياري)

---

## ملاحظة حول حالة `completed` للتطبيقات الجديدة

إذا كان التطبيق لا يزال في حالة **Draft** في Google Play Console (لم يُنشر بعد لأول مرة)، قد يرفض Google Play API الحالة `completed` ويطلب `draft` حتى يتم نشر أول إصدار من Play Console. في هذه الحالة يمكنك تشغيل الـ Workflow يدوياً مع اختيار `status: draft`، وبعد تفعيل التطبيق سيعمل `completed` تلقائياً مع كل Tag.
