# Amrit + Radhe chat

Login, user, google-services.json, server: kuch nahi chahiye.

## Setup
0. Supabase: bucket `relay` (Public OFF, ban chuka hai) > SQL Editor me `supabase/policies.sql` paste karke Run. Iske bina photo/video nahi jayegi.
1. Firebase > Realtime Database > Rules: `firebase/database.rules.json` ka poora text paste karke **Publish**. (Iske bina message nahi jayega.)
2. GitHub ke **private** repo me is folder ka sab upload karo, `.github` folder bhi.
3. Actions > Build APK > `chat-apk` download > dono phone me install > ek me Amrit, doosre me Radhe.

Purana repo hai to `app/google-services.json` aur `worker` folder ki ab zaroorat nahi.

## Phone me
- Notification, mic, camera, location "Allow" karo.
- Settings > Apps > Chat > Battery > **Unrestricted**, warna phone app band kar dega aur message/call late aayenge.

## Jaanne wali baat
- Database ka secret folder naam hi taala hai. APK, repo ya `gradle.properties` kisi ko mila to woh chat padh sakta hai.
- Photo/video/file/voice Supabase `relay` se jaati hai: 1 GB tak, 5 MB ke tukdo me, save hote hi delete. Free plan me 5 GB/month download aur 1 hafta use na ho to project pause.
- Call seedha phone se phone (STUN, bina TURN). Kuch mobile networks pe connect nahi hogi.
- MEGA: profile me "Backup to MEGA" > MEGA app choose karo. "Restore" se wapas.
- Telegram (optional): `gradle.properties` me `TG_TOKEN=` bharo, build karo, bot ko pehla message bhejo. Bot ke messages Amrit ka phone laata hai.
- Alag P2P chat fallback nahi hai; P2P sirf call me hai.

## Build fail ho to
Actions run ke summary page pe error lines dikhengi, unka screenshot bhejo.
