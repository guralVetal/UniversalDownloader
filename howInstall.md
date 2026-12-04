❯ як мені локально на ноуті правильно запустити цю програму?

Це Android-застосунок, тож на ноутбуці він працює в емуляторі Android. Інший варіант — поставити його на телефон через USB. У тебе вже є все потрібне: Android SDK у ~/Android/Sdk і емулятор Pixel_7, на якому я тестував.

Варіант 1: емулятор на ноутбуці

cd ~/Documents/projects/UniversalDownloader

# 1. Запустити емулятор (відкриється вікно з телефоном)
~/Android/Sdk/emulator/emulator -avd Pixel_7 &

# 2. Дочекатися, поки він завантажиться
adb wait-for-device && adb shell 'while [ "$(getprop sys.boot_completed)" != "1" ]; do sleep 1; done'

# 3. Зібрати й встановити debug-версію
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-x86_64-debug.apk

# 4. Запустити застосунок
adb shell am start -n app.yoinks.android.debug/app.yoinks.android.MainActivity

Для емулятора бери саме x86_64-APK. Емулятор використовує апаратне прискорення (KVM): якщо він дуже повільний або не стартує, перевір команду ~/Android/Sdk/emulator/emulator -accel-check.

Варіант 2: твій Android-телефон (Android 8+)

1. На телефоні увімкни Параметри розробника: Налаштування → Про телефон → 7 разів натисни «Номер збірки».
2. Там же увімкни Налагодження через USB і підключи телефон кабелем. На телефоні з'явиться запит — дозволь доступ.
3. Перевір, що телефон видно, і встанови застосунок:
adb devices      # телефон має бути зі статусом "device"
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk

Для телефона потрібен arm64-v8a-APK; він підходить майже для всіх сучасних телефонів. Якщо adb devices показує кілька пристроїв, додай -s <серійник> до команди adb install.

Варіант 3: через Android Studio

1. Відкрий у Android Studio папку проєкту: File → Open → UniversalDownloader.
2. Дочекайся синхронізації Gradle.
3. Вгорі вибери пристрій (Pixel_7 або телефон) і натисни ▶ Run.

Що буде при першому запуску

- Кілька секунд застосунок показує «Preparing the download engine…» — це він розпаковує вбудовані Python, yt-dlp і FFmpeg. Так буває лише один раз.
- Потім він сам оновить yt-dlp з GitHub, тож потрібен інтернет.
- Далі встав посилання, натисни Get formats, вибери якість і Download. Файл з'явиться в папці Download на пристрої.
- Щоб переглянути завантажений на емуляторі файл на ноутбуці, скопіюй його так:
adb pull "/sdcard/Download/" ~/Downloads/yoinks/

Для перевірки добре підходить публічне відео NASA на X: https://x.com/NASA/status/2085101081260904717. YouTube іноді показує емулятору перевірку «ви не бот», тому він може не спрацювати.

Worked for 13s · done 1:54 PM

❯ як зібрати апк файл для телефона щоб я сам його пізніше завантажив на телефон

Є два способи: швидкий (debug-версія) і правильний (підписаний release).

Швидкий спосіб: debug-APK

cd ~/Documents/projects/UniversalDownloader
./gradlew :app:assembleDebug -PyoinksAbis=arm64-v8a

Готовий файл: app/build/outputs/apk/debug/app-arm64-v8a-debug.apk (~80 МБ).

Він уже підписаний тестовим ключем, тож встановлюється одразу. Debug-версія більша й трохи повільніша, але для себе цього цілком достатньо.

Правильний спосіб: підписаний release-APK

Без підпису Android такий APK не встановить, тому спершу потрібен ключ.

1. Створи ключ (один раз):
cd ~/Documents/projects/UniversalDownloader
keytool -genkeypair -v -keystore yoinks-release.jks -alias yoinks \
  -keyalg RSA -keysize 4096 -validity 10000
Програма попросить придумати пароль і ввести ім'я. Решту полів можна залишити порожніми.

2. Створи файл keystore.properties у корені проєкту:
storeFile=yoinks-release.jks
storePassword=твій_пароль
keyAlias=yoinks
keyPassword=твій_пароль
Цей файл і .jks вже додані в .gitignore, тож у git вони не потраплять.

3. Збери APK:
./gradlew :app:assembleRelease -PyoinksAbis=arm64-v8a

Готовий файл: app/build/outputs/apk/release/app-arm64-v8a-release.apk (~56 МБ).

Обов'язково збережи копію yoinks-release.jks і пароль у надійному місці. Нові версії застосунку встановлюються поверх старих лише з тим самим ключем. Якщо ключ загубиться, доведеться видаляти застосунок разом з історією завантажень.

Яку архітектуру вибрати

- arm64-v8a підходить майже для всіх телефонів після 2017 року. Бери її.
- armeabi-v7a — лише для дуже старих або найдешевших 32-бітних телефонів. Для такого телефона заміни в команді -PyoinksAbis=arm64-v8a на -PyoinksAbis=armeabi-v7a.

Якщо не впевнений, встанови на телефон із Play Store застосунок «CPU-Z» або «Droid Hardware Info» і подивись рядок «Architecture» або «Instruction set».

Як перенести на телефон

1. Скопіюй APK на телефон будь-яким способом: USB-кабель, Google Drive, Telegram «Збережене» чи пошта.
2. Відкрий файл на телефоні. Android попросить дозволити встановлення з цього джерела (файловий менеджер, Telegram тощо) — дозволь.
3. Може з'явитися попередження Play Protect про невідомого розробника. Натисни «Усе одно встановити»: це твій власний застосунок.

Debug- і release-версії мають різні ідентифікатори, тому можуть стояти на телефоні одночасно як два окремі застосунки.