# RS Client (Fabric 1.21.1)

## Jar kaise banaye
**GitHub (PC setup nahi chahiye):** ye files ek naye repo me upload karo (`.github` folder bhi) ->
Actions tab -> `build` -> finish hone par `rs-client-jar` download karo.

**PC par:** JDK 21 + Gradle 8.12, folder me `gradle build`. Jar `build/libs/` me.

## Install
`mods` folder me: rs-client jar + Fabric API. FPS ke liye Sodium aur Lithium bhi daalo.

## Keys
- Right Shift: RS Menu
- C (hold): Zoom
- G: Fullbright
- B: Waypoints (3D beam, death spot auto save)
- Left Alt (hold): Freelook (RS Menu me on karo; kai servers pe ban hai)
- Edit HUD: drag = move, scroll = resize

Note: kuch servers Fullbright allow nahi karte, rules check kar lo.

## Discord Rich Presence
1. https://discord.com/developers/applications -> New Application, naam `RS Client`.
2. General Information se **Application ID** copy karo.
3. (Logo) Rich Presence -> Art Assets me `icon.png` ko `logo` naam se upload karo.
4. Game me Right Shift -> Discord -> ID paste karo.
Server IP kabhi nahi bheja jata.
Discord ka Game Time badge Discord khud Minecraft detect karke ginta hai.

## Wallpaper
Home screen pe koi bhi bada PNG (320x180 ya zyada) drag-drop karo. Wapas default ke liye `config/rsclient-wallpaper.png` delete karo.

## Offline skin
Home screen pe 64x64 skin PNG drag-drop karo. Ye `config/rsclient-skin.png` me save hota hai (hatane ke liye delete karo).
Ye skin sirf tumhe dikhta hai.
