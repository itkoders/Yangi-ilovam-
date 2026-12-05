# TA'LIM NAZORATI (Android + Render Veb Portal)

O‘quv markazlari va repetitorlar uchun test (onlayn + to‘liq ekranli EvalBee uslubidagi OMR skaner va 2 betli PDF blanka), Rasch tahlili, Excel uslubidagi elektron jurnal, davomat, uy vazifalari, oylik to‘lovlar, Admin / O‘qituvchi / Ota-ona / **Asosiy Super Admin** kabinetlari, **Neon PostgreSQL** bulut bazasi va avto-yangilanish tizimiga ega platforma.

## 1. Neon PostgreSQL bazasini ulash (Bir martalik sozlash)

Ilova va veb portal Google/Firebase hisobisiz, **faqat kod va login** orqali ishlaydi va barcha ma’lumotlarni Neon PostgreSQL bazasida saqlaydi (jadvallar birinchi kirishda avtomatik yaratiladi).

1. [neon.tech](https://neon.tech) saytida bepul loyiha yarating va **Connection string** manzilini nusxalang (`postgresql://user:password@ep-....neon.tech/neondb?sslmode=require`).
2. **AI Studio**da: **Secrets** paneliga `NEON_DATABASE_URL` (shuningdek xohlasangiz `SUPER_ADMIN_CODE` va `RENDER_PORTAL_URL`) nomlari bilan qiymatlarni kiriting.
3. **GitHub**da APK yig‘ish uchun: GitHub omboringizda **Settings -> Secrets and variables -> Actions -> New repository secret** bo‘limiga kiring va `NEON_DATABASE_URL`, `SUPER_ADMIN_CODE`, `RENDER_PORTAL_URL` kalitlarini saqlang.

## 2. Kompyuter va brauzer uchun Render Veb Portal & Asosiy Super Admin Kabineti

`web-portal/` papkasi to‘g‘ridan-to‘g‘ri **Render** xizmatida ishlashga tayyor (Android ilovasi bilan bitta Neon PostgreSQL bazasiga ulanadi).

1. [render.com](https://render.com) da **New -> Blueprint** (yoki **Web Service**) tanlab GitHub omboringizni ulang (`rootDir: web-portal` yoki `web-portal/render.yaml` orqali).
2. **Environment Variables** bo‘limiga quyidagilarni kiriting:
   - `NEON_DATABASE_URL` — Neon PostgreSQL ulanish manzili;
   - `SUPER_ADMIN_CODE` — Asosiy Super Admin maxfiy kaliti (kamida 6 ta belgi; kiritilmasa, birinchi kirishda veb saytdan yoki ilovadan bir marta yaratiladi).
3. Deploy tugagach berilgan `https://....onrender.com` manzilini `RENDER_PORTAL_URL` sifatida saqlang. Sayt orqali:
   - **Asosiy Super Admin Kabineti** (barcha markazlar, bloklash/faollashtirish, tarif va limitlar, OTA yangilanish, global e’lonlar);
   - **Markaz Admini / O‘qituvchi** (kompyuter uchun keng jurnal, test yaratish, 2 betli A4 OMR blankani chop etish, to‘lovlar);
   - **Ota-ona / O‘quvchi** (natijalar va onlayn test ishlash) bo‘limlaridan foydalanishingiz mumkin.

## 3. GitHub orqali tayyor APK yig‘ish va Avto-yangilanish

1. Loyihani GitHub omboriga yuklang (**Push to GitHub**).
2. **Actions -> Build Android APK** bo‘limidan tayyor APK faylini yuklab oling.
3. Keyingi versiya chiqarish uchun `v1.1` kabi teg bilan **Run workflow** bajaring — GitHub Releases’dan avtomatik yangilanish ishlaydi.
