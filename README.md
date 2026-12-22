# Tapless — Gemini jaisa voice assistant, jo phone bhi control karta hai

Tapless se tum sawal pooch sakte ho (chat) aur bolkar phone par kaam karwa sakte ho: app kholna, call, alarm, torch, volume, tap, swipe, scroll, type, back/home, screenshot waghera. "Hey Tapless" bolkar bhi on kar sakte ho.

## Setup (ek baar)

**Tareeka A: Android Studio se**
1. Android Studio install karo (developer.android.com/studio).
2. File → Open → `Tapless` folder. Gradle sync hone do. Update/Upgrade ka bole to dabao.
3. Phone mein Developer options → USB debugging ON. USB se jodo, **Run ▶** dabao.

**Tareeka B: GitHub se APK**
Repo mein code upload karo (folder ke **andar ki** saari files, `.github` folder samet). **Actions** tab mein "Build APK" chalega, aur **Artifacts** se `Tapless-apk` download karo. Release ke liye: `git tag v0.1` aur `git push origin v0.1`.

## Pehli baar app mein

1. Mic, Contacts, Call, Notifications ki permission **Allow** karo.
2. Upar laal button dabao → **Accessibility** mein Tapless chuno → ON. Grey ho to menu (⋮) → **App info** → ⋮ → **Allow restricted settings**, phir dobara.
3. Menu (⋮) → **Settings** mein Gemini key daalo (aistudio.google.com/apikey).

## Use kaise karein

- **Likhkar:** neeche box mein likho aur bhejo.
- **Bolkar:** mic dabao. Jo bol rahe ho wo live dikhta hai.
- **Hey Tapless:** upar "Hey Tapless" pill dabao. Phir kabhi bhi bolo: "Hey Tapless, torch on karo". Notification se band karo.
- **Sawal pooch sakte ho:** "Chai kaise banate hain?", "Is hafte kya karun?" — jawab chat mein aayega.
- **Phone control:** "WhatsApp kholo", "6 baje ka alarm lagao", "mummy ko call lagao", "swipe up", "neeche scroll karo".
- **History:** menu (⋮) → History (kaun sa kaam kab bola). **Naya chat** se chat saaf.

Bina key ke chalte hain: torch, volume, call, app kholna, back/home/recents, notifications, screenshot, swipe/scroll. Baaki sab (lambe kaam, sawal-jawab) ke liye Gemini key chahiye.

## Safety

- Bank/UPI/password screens par ye khud ruk jata hai aur AI ko kuch nahi bhejta. Password, OTP, PIN kabhi type nahi karta.
- Call, message bhejne jaise bade kaam se pehle Haan/Nahi poochta hai. STOP button hamesha dikhta hai.
- Key aur History sirf phone ki private memory mein hain.
- **Free Gemini tier mein Google tumhare data ko apne products sudharne mein use kar sakta hai.** Private screens/chats par AI wala kaam mat karwao.

## Hey Tapless ke baare mein

Ye phone ke asli "Hey Google" jaisa nahi hai (wo special chip par chalta hai). Ye Android ki normal speech recognition baar-baar chalata hai, isliye battery zyada khata hai aur kabhi wake word chhoot sakta hai. Hindi mein "Tapless" alag likha aaye to Settings → Wake words mein wo spelling jod do. Xiaomi/Oppo/Vivo/Realme par Tapless ko Battery: No restrictions aur Autostart do. Phone restart ke baad dobara ON karna padega.

## Jo abhi nahi hai

- Brightness seedha set karna, Wi-Fi/Bluetooth seedha on-off (Android allow nahi karta; settings khul jati hain).
- Devanagari mein bole contact ka naam agar contact English mein save hai to match nahi hoga.
- Phone unlock karna.

## Dikkat aaye to

Error ka text ya screenshot, aur phone ka brand/Android version bhej do.
