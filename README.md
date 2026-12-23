# Tapless — Gemini jaisa voice assistant, jo phone bhi control karta hai

Tapless se tum sawal pooch sakte ho (chat) aur bolkar phone par kaam karwa sakte ho: app kholna, call, alarm, torch, volume, tap, swipe, scroll, type, back/home, screenshot waghera. "Hey Tapless" bolkar bhi on kar sakte ho.

## Setup (ek baar)

**Tareeka A: Android Studio se**
1. Android Studio install karo (developer.android.com/studio).
2. File → Open → `Tapless` folder. Gradle sync hone do. Update/Upgrade ka bole to dabao.
3. Phone mein Developer options → USB debugging ON. USB se jodo, **Run ▶** dabao.

**Tareeka B: GitHub se APK**
Repo mein code upload karo (folder ke **andar ki** saari files, `.github` folder samet). **Actions** tab mein "Build APK" chalega, aur **Artifacts** se `Tapless-apk` download karo. Release ke liye: `git tag v0.1` aur `git push origin v0.1`.

## Install mein "Play Protect blocked" aaye to

Tapless Play Store se nahi aata aur Accessibility use karta hai, isliye Google Play Protect kabhi-kabhi use block kar deta hai. Ye virus nahi hai, code tumhare saamne hai. Install karne ke liye:

1. Play Store kholo → upar profile icon → **Play Protect** → ⚙️ (settings).
2. **Scan apps with Play Protect** ko OFF karo.
3. `Tapless.apk` install karo ("Install unknown apps" allow karna padega).
4. Install ke baad Play Protect wapas ON kar do. Baad mein warning aaye to **Keep app / Don't uninstall** chuno.

Naye version ko purane ke upar seedha install kar sakte ho (ab har build ek hi key se sign hoti hai). Purana version agar alag key se bana tha, to ek baar uninstall karna padega.

Phone ki settings mein Android 13+ par Accessibility grey ho to: App info → ⋮ → **Allow restricted settings**.

## Pehli baar app mein

App kholte hi upar **Setup** card dikhta hai. Usme har step ke saath button hai aur kaam hote hi ✅ lag jata hai:
1. **Permissions** (mic, contacts, call, notifications): Allow dabao.
2. **Accessibility ON**: button dabao → Tapless chuno → ON. Grey ho to App info → ⋮ → **Allow restricted settings**.
3. **Gemini key**: aistudio.google.com/apikey se lo, Settings mein paste karo aur **Key test karo** dabao. Ye key check karke apne aap sahi model chun leta hai.
4. **Battery**: Allow, taaki Hey Tapless background mein chale.

## Use kaise karein

- **Likhkar:** neeche box mein likho aur bhejo.
- **Bolkar:** mic dabao. Jo bol rahe ho wo live dikhta hai.
- **Hey Tapless:** upar "Hey Tapless" pill dabao. Phir kabhi bhi bolo: "Hey Tapless, torch on karo". Notification se band karo.
- **Sawal pooch sakte ho:** "Chai kaise banate hain?", "Is hafte kya karun?" — jawab chat mein aayega.
- **Phone control:** "WhatsApp kholo", "6 baje ka alarm lagao", "mummy ko call lagao", "swipe up", "neeche scroll karo".
- **Theme:** menu (⋮) → Theme se System / Light / Dark badlo (default: phone ki setting ke hisaab se, Gemini ki tarah).
- **Brightness:** "brightness kam karo" (pehli baar Android "Modify system settings" allow karne ko kehta hai).
- **History:** menu (⋮) → History (kaun sa kaam kab bola). **Naya chat** se chat saaf.

Bina key ke chalte hain: torch, volume, call, app kholna, back/home/recents, notifications, screenshot, swipe/scroll. Baaki sab (lambe kaam, sawal-jawab) ke liye Gemini key chahiye.

## Permissions

App jo bhi permission maangta hai wo popup se aati hai: mic, contacts, call, notifications. Koi kaam shuru karte waqt permission na ho (jaise naam se call ke liye Contacts) to Tapless khud khul jata hai aur popup dikhata hai. Brightness ke liye "Modify system settings" ka page khulta hai. Sirf **Accessibility** Android khud ON karne nahi deta, wo tumhe settings mein ek baar ON karni hoti hai.

## Safety

- Bank/UPI/password screens par ye khud ruk jata hai aur AI ko kuch nahi bhejta. Password, OTP, PIN kabhi type nahi karta.
- Call, message bhejne jaise bade kaam se pehle Haan/Nahi poochta hai. STOP button hamesha dikhta hai.
- Key aur History sirf phone ki private memory mein hain.
- **Free Gemini tier mein Google tumhare data ko apne products sudharne mein use kar sakta hai.** Private screens/chats par AI wala kaam mat karwao.

## Hey Tapless ke baare mein

Ye phone ke asli "Hey Google" jaisa nahi hai (wo special chip par chalta hai). Ye Android ki normal speech recognition baar-baar chalata hai, isliye battery zyada khata hai aur kabhi wake word chhoot sakta hai. Hindi mein "Tapless" alag likha aaye to Settings → Wake words mein wo spelling jod do. Xiaomi/Oppo/Vivo/Realme par Tapless ko Battery: No restrictions aur Autostart do. Phone restart ke baad dobara ON karna padega.

## Jo abhi nahi hai

- Wi-Fi/Bluetooth ka seedha on-off Android allow nahi karta; Tapless Quick Settings kholkar tile tap karta hai (AI key chahiye).
- Devanagari mein bole contact ka naam agar contact English mein save hai to match nahi hoga.
- Phone unlock karna.

## Dikkat aaye to

Error ka text ya screenshot, aur phone ka brand/Android version bhej do.
